package app.acordaai

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioAttributes
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.roundToInt

data class TripState(
    val ativa: Boolean = false,
    val destino: String = "",
    val distanciaKm: Double? = null,
    val distanciaInicialKm: Double? = null,
    val etaMin: Double? = null,
    val velocidadeKmh: Double? = null,
    val cidadeAtual: String? = null,
    val semSinal: Boolean = false,
    val esperandoGps: Boolean = true,
    val alarmeTocando: Boolean = false,
    val motivo: String? = null,
    val lat: Double? = null,
    val lon: Double? = null,
    val destLat: Double? = null,
    val destLon: Double? = null,
    /** Caminho já percorrido (lat, lon), um ponto a cada ~80 m. */
    val rota: List<Pair<Double, Double>> = emptyList(),
    /** Está se afastando do destino há algum tempo (possível rota errada). */
    val desvio: Boolean = false
)

object TripBus {
    val state = MutableStateFlow(TripState())
}

class TrackingService : Service(), LocationListener {

    companion object {
        const val ACTION_START = "app.acordaai.START"
        const val ACTION_STOP = "app.acordaai.STOP"

        const val CH_VIAGEM = "viagem"
        const val CH_CIDADE = "cidade"
        const val CH_ALARME = "alarme_chegada"

        const val N_VIAGEM = 1
        const val N_CIDADE = 2
        const val N_CONTATO = 7
        const val CH_CONTATO = "contato"
        const val N_ALARME = 3
        const val N_DESVIO = 8
        const val CH_DESVIO = "desvio"

        /** Estradas não são retas: multiplica a distância em linha reta por esse fator. */
        const val FATOR_ESTRADA = 1.25
        /** Sempre dispara quando chegar a esta distância, mesmo com os outros modos desligados. */
        const val KM_SEGURANCA = 1.0

        fun iniciar(ctx: Context) {
            ContextCompat.startForegroundService(
                ctx, Intent(ctx, TrackingService::class.java).setAction(ACTION_START)
            )
        }

        fun encerrar(ctx: Context) {
            AlarmPlayer.parar(ctx)
            ctx.startService(Intent(ctx, TrackingService::class.java).setAction(ACTION_STOP))
        }
    }

    private lateinit var prefs: Prefs
    private lateinit var nm: NotificationManager
    private lateinit var lm: LocationManager
    private val handler = Handler(Looper.getMainLooper())
    private val trabalho = Executors.newSingleThreadExecutor()
    private var wakeLock: PowerManager.WakeLock? = null
    private var tts: TextToSpeech? = null
    private var ttsPronto = false

    private var destino: Cidade? = null
    private var rodando = false
    private var alarmeDisparado = false
    private var intervaloAtual = 0L

    private var ultimoFix: Location? = null
    private var ultimoFixEm = 0L
    private var distInicial: Double? = null
    // Detecção de desvio: menor distância já vista até o destino e quantas leituras seguidas se afastando
    private var distMin: Double? = null
    private var leiturasLonge = 0
    private var desvioAvisadoEm = 0L
    private var emDesvio = false
    private var distAlerta = 0.0
    private var ultimaVelKmh: Double? = null
    private var ultimaEstradaKm: Double? = null
    private val historico = ArrayDeque<Triple<Long, Double, Double>>() // tempo, lat, lon

    private var cidadeAtual: String? = null
    private var cidadeCandidata: String? = null
    private var contagemCandidata = 0
    private var ultimaChecagemCidade = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        Plus.carregar(this)
        nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        lm = getSystemService(LOCATION_SERVICE) as LocationManager
        criarCanais()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { finalizar(); return START_NOT_STICKY }
            else -> iniciarViagem()
        }
        return START_NOT_STICKY
    }

    private fun iniciarViagem() {
        val d = prefs.destino()
        if (d == null) { stopSelf(); return }
        destino = d
        alarmeDisparado = false; avisoEnviado = false
        distMin = null; leiturasLonge = 0; desvioAvisadoEm = 0L; emDesvio = false
        distInicial = null
        historico.clear()
        cidadeAtual = null
        ultimoFix = null
        ultimoFixEm = SystemClock.elapsedRealtime()

        TripBus.state.value = TripState(ativa = true, destino = d.rotulo)

        try {
            ServiceCompat.startForeground(
                this, N_VIAGEM, notifViagem(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } catch (_: Exception) {
            // sem permissão de localização: não dá pra seguir
            TripBus.state.value = TripState()
            stopSelf()
            return
        }

        if (wakeLock == null) {
            wakeLock = (getSystemService(POWER_SERVICE) as PowerManager)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AcordaAi:viagem")
                .apply { acquire(14 * 60 * 60 * 1000L) }
        }
        if (prefs.falarCidade && tts == null) {
            tts = TextToSpeech(applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale("pt", "BR")
                    tts?.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    ttsPronto = true
                }
            }
        }
        rodando = true
        Passaporte.novaViagem(this)
        pedirLocalizacao(5_000L)
        handler.removeCallbacks(relogio)
        handler.postDelayed(relogio, 20_000L)
    }

    // ---------- GPS ----------

    @SuppressLint("MissingPermission")
    private fun pedirLocalizacao(intervalo: Long) {
        if (intervalo == intervaloAtual) return
        intervaloAtual = intervalo
        try { lm.removeUpdates(this) } catch (_: Exception) {}
        try {
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER))
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, intervalo, 0f, this, Looper.getMainLooper())
        } catch (_: Exception) {}
        try {
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER))
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, max(intervalo, 15_000L), 0f, this, Looper.getMainLooper())
        } catch (_: Exception) {}
    }

    override fun onLocationChanged(loc: Location) {
        if (!rodando) return
        val d = destino ?: return
        val agora = SystemClock.elapsedRealtime()
        // Ignora leitura da rede muito imprecisa se o GPS está funcionando
        val anterior = ultimoFix
        if (loc.provider == LocationManager.NETWORK_PROVIDER && anterior != null &&
            anterior.provider == LocationManager.GPS_PROVIDER && agora - ultimoFixEm < 60_000L
        ) return
        if (loc.hasAccuracy() && loc.accuracy > 3000f) return

        ultimoFix = loc
        ultimoFixEm = agora

        if ((!loc.hasAccuracy() || loc.accuracy < 60f) && anterior != null && (!anterior.hasAccuracy() || anterior.accuracy < 60f)) {
            Passaporte.somarKm(this, Geo.km(anterior.latitude, anterior.longitude, loc.latitude, loc.longitude))
        }
        if (!loc.hasAccuracy() || loc.accuracy < 150f) {
            historico.addLast(Triple(agora, loc.latitude, loc.longitude))
            while (historico.size > 2 && agora - historico.first().first > 15 * 60_000L) historico.removeFirst()
        }

        val dist = Geo.km(loc.latitude, loc.longitude, d.lat, d.lon)
        if (distInicial == null) distInicial = dist
        val estrada = if (dist < 2) dist else dist * FATOR_ESTRADA
        val vel = velocidadeKmh(loc)
        val eta = vel?.let { estrada / max(it, 15.0) * 60.0 }
        ultimaVelKmh = vel
        ultimaEstradaKm = estrada

        // Economia de bateria: longe do destino, lê o GPS com menos frequência
        pedirLocalizacao(
            when {
                dist > 80 -> 30_000L
                dist > 25 -> 15_000L
                else -> 5_000L
            }
        )

        checarCidade(loc)
        if (!loc.hasAccuracy() || loc.accuracy < 150f) checarDesvio(dist, d.rotulo, agora)

        if (!alarmeDisparado) {
            val m = prefs.minutos
            when {
                prefs.porTempo && eta != null && eta <= m ->
                    disparar("Faltam cerca de ${eta.roundToInt().coerceAtLeast(1)} min para ${d.rotulo}")
                prefs.porDistancia && dist <= prefs.km ->
                    disparar("Você está a ${formatarKm(dist)} de ${d.rotulo}")
                dist <= KM_SEGURANCA ->
                    disparar("Você chegou em ${d.rotulo}!")
            }
        }

        if (!avisoEnviado && Plus.ativo.value && AvisoContato.auto(this) && AvisoContato.fone(this).isNotBlank()) {
            val m = AvisoContato.minutos(this)
            if ((eta != null && eta <= m) || (eta == null && dist <= m * 0.8)) { avisoEnviado = true; avisarContato(d.rotulo, eta) }
        }

        val rotaAtual = TripBus.state.value.rota
        val ultimoPonto = rotaAtual.lastOrNull()
        val novaRota = if (ultimoPonto == null || Geo.km(ultimoPonto.first, ultimoPonto.second, loc.latitude, loc.longitude) > 0.08)
            (rotaAtual + (loc.latitude to loc.longitude)).let { if (it.size > 3000) it.filterIndexed { i, _ -> i % 2 == 0 } else it } else rotaAtual

        TripBus.state.value = TripBus.state.value.copy(
            ativa = true,
            destino = d.rotulo,
            distanciaKm = dist,
            distanciaInicialKm = distInicial,
            etaMin = eta,
            velocidadeKmh = vel,
            semSinal = false,
            esperandoGps = false,
            cidadeAtual = cidadeAtual,
            lat = loc.latitude, lon = loc.longitude, destLat = d.lat, destLon = d.lon,
            rota = novaRota,
            desvio = emDesvio
        )
        atualizarNotifViagem()
    }

    /** Velocidade média dos últimos ~15 min (cobre paradas em rodoviária e trânsito). */
    private fun velocidadeKmh(loc: Location): Double? {
        if (historico.size >= 3) {
            var km = 0.0
            val l = historico.toList()
            for (i in 1 until l.size) km += Geo.km(l[i - 1].second, l[i - 1].third, l[i].second, l[i].third)
            val horas = (l.last().first - l.first().first) / 3_600_000.0
            if (horas > 2.0 / 60) return km / horas
        }
        if (loc.hasSpeed() && loc.speed > 2f) return loc.speed * 3.6
        return null
    }

    override fun onProviderEnabled(provider: String) {
        val i = intervaloAtual
        intervaloAtual = 0L
        pedirLocalizacao(if (i == 0L) 5_000L else i)
    }

    override fun onProviderDisabled(provider: String) {}

    @Deprecated("Necessário em Android antigo")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}

    // ---------- Sinal perdido ----------

    private val relogio = object : Runnable {
        override fun run() {
            if (!rodando) return
            val semSinalHa = SystemClock.elapsedRealtime() - ultimoFixEm
            val semSinal = semSinalHa > 120_000L
            if (semSinal != TripBus.state.value.semSinal) {
                TripBus.state.value = TripBus.state.value.copy(semSinal = semSinal)
                atualizarNotifViagem()
            }
            val vel = ultimaVelKmh
            val estrada = ultimaEstradaKm
            if (semSinal && prefs.alertaSinal && !alarmeDisparado && vel != null && estrada != null && vel > 15) {
                val restante = estrada - vel * semSinalHa / 3_600_000.0
                val etaEstimada = restante / vel * 60.0
                if (etaEstimada <= max(prefs.minutos, 10)) {
                    disparar("O GPS perdeu o sinal, mas pela estimativa você está chegando em ${destino?.rotulo}")
                }
            }
            handler.postDelayed(this, 20_000L)
        }
    }

    // ---------- Cidade atual ----------

    private fun checarCidade(loc: Location) {
        if (!prefs.avisoCidade && !prefs.falarCidade) return
        val agora = SystemClock.elapsedRealtime()
        if (agora - ultimaChecagemCidade < 30_000L) return
        ultimaChecagemCidade = agora
        val lat = loc.latitude
        val lon = loc.longitude
        trabalho.execute {
            val nome = descobrirCidade(lat, lon)
            if (nome != null) handler.post { novaLeituraCidade(nome) }
        }
    }

    /** Usa o Geocoder do celular (precisa de internet); sem internet, usa a cidade mais próxima do banco offline. */
    private fun descobrirCidade(lat: Double, lon: Double): String? {
        try {
            if (Geocoder.isPresent()) {
                @Suppress("DEPRECATION")
                val r = Geocoder(this, Locale("pt", "BR")).getFromLocation(lat, lon, 1)
                val a = r?.firstOrNull()
                val nome = a?.subAdminArea ?: a?.locality
                if (!nome.isNullOrBlank()) {
                    val uf = Cidades.porNome(this, nome, lat, lon)?.uf
                        ?: Cidades.maisProxima(this, lat, lon)?.uf
                    return if (uf != null) "$nome - $uf" else nome
                }
            }
        } catch (_: Exception) {
            // sem internet: cai no modo offline
        }
        return Cidades.maisProxima(this, lat, lon)?.rotulo
    }

    private fun novaLeituraCidade(nome: String) {
        if (!rodando) return
        if (nome == cidadeAtual) { cidadeCandidata = null; return }
        if (nome == cidadeCandidata) contagemCandidata++ else { cidadeCandidata = nome; contagemCandidata = 1 }
        // Confirma em 2 leituras seguidas pra não ficar trocando na divisa
        if (cidadeAtual == null || contagemCandidata >= 2) {
            val primeira = cidadeAtual == null
            cidadeAtual = nome
            cidadeCandidata = null
            TripBus.state.value = TripBus.state.value.copy(cidadeAtual = nome)
            atualizarNotifViagem()
            trabalho.execute { try { Passaporte.carimbar(this, nome) } catch (_: Exception) {} }
            anunciarCidade(nome, primeira)
        }
    }

    /**
     * Sem rota planejada (o app funciona offline), o sinal de rota errada é se afastar do destino:
     * se a distância em linha reta ficar bem maior que a menor já vista, por várias leituras seguidas,
     * avisa com notificação e vibração. Curvas e contornos normais não passam do limite.
     */
    private fun checarDesvio(dist: Double, rotulo: String, agora: Long) {
        val min = distMin
        if (emDesvio && dist < distAlerta - 2.0) emDesvio = false   // voltou a se aproximar de verdade
        if (min == null || dist < min) { distMin = dist; leiturasLonge = 0; return }
        val limite = (min * 0.12).coerceIn(3.0, 15.0)
        val excesso = dist - min
        if (excesso > limite) leiturasLonge++ else leiturasLonge = 0
        if (leiturasLonge >= 3 && !alarmeDisparado && prefs.avisoDesvio && agora - desvioAvisadoEm > 20 * 60_000L) {
            desvioAvisadoEm = agora; emDesvio = true; distAlerta = dist
            avisarDesvio(rotulo, excesso)
            distMin = dist; leiturasLonge = 0   // mede de novo a partir daqui
        }
    }

    private fun avisarDesvio(rotulo: String, excessoKm: Double) {
        val texto = "Você está se afastando de $rotulo (${formatarKm(excessoKm)} a mais que antes). Confira se está no caminho certo."
        val n = NotificationCompat.Builder(this, CH_DESVIO)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("⚠️ Rota diferente do esperado")
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setContentIntent(abrirApp())
            .setAutoCancel(true)
            .setVibrate(longArrayOf(0, 400, 200, 400, 200, 700))
            .build()
        try { nm.notify(N_DESVIO, n) } catch (_: SecurityException) {}
        vibrarDesvio()
    }

    private fun vibrarDesvio() {
        try {
            val v = if (android.os.Build.VERSION.SDK_INT >= 31)
                (getSystemService(android.os.VibratorManager::class.java)).defaultVibrator
            else getSystemService(android.os.Vibrator::class.java)
            v.vibrate(android.os.VibrationEffect.createWaveform(longArrayOf(0, 400, 200, 400, 200, 700), -1))
        } catch (_: Exception) {}
    }

    private fun anunciarCidade(rotulo: String, primeira: Boolean) {
        val d = destino ?: return
        val dist = TripBus.state.value.distanciaKm
        if (prefs.avisoCidade && !alarmeDisparado) {
            val n = NotificationCompat.Builder(this, CH_CIDADE)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle((if (primeira) "Você está em " else "Passando por ") + rotulo)
                .setContentText(if (dist != null) "Faltam ${formatarKm(dist)} até ${d.rotulo}" else "Indo para ${d.rotulo}")
                .setContentIntent(abrirApp())
                .setAutoCancel(true)
                .setOnlyAlertOnce(false)
                .build()
            try { nm.notify(N_CIDADE, n) } catch (_: SecurityException) {}
        }
        if (prefs.falarCidade && ttsPronto && !alarmeDisparado) {
            val partes = rotulo.split(" - ")
            val falado = if (partes.size == 2) "${partes[0]}, ${Cidades.nomesUf[partes[1]] ?: partes[1]}" else rotulo
            tts?.speak((if (primeira) "Você está em " else "Passando por ") + falado, TextToSpeech.QUEUE_FLUSH, null, "cidade")
        }
    }

    private var avisoEnviado = false

    /** Notificação: um toque abre o WhatsApp com a mensagem pronta pro contato. */
    private fun avisarContato(destino: String, eta: Double?) {
        val nome = AvisoContato.nome(this)
        val link = AvisoContato.linkWhats(AvisoContato.fone(this), AvisoContato.mensagem(destino, eta, nome))
        val abrir = PendingIntent.getActivity(this, 20, Intent(Intent.ACTION_VIEW, link), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val quem = nome.ifBlank { "seu contato" }
        val n = NotificationCompat.Builder(this, CH_CONTATO)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("Avisar $quem que você está chegando?")
            .setContentText("Toque pra mandar no WhatsApp")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(abrir)
            .addAction(0, "MANDAR NO WHATSAPP", abrir)
            .setAutoCancel(true)
            .build()
        try { nm.notify(N_CONTATO, n) } catch (_: SecurityException) {}
    }

    // ---------- Alarme ----------

    private fun disparar(motivo: String) {
        if (alarmeDisparado) return
        alarmeDisparado = true
        tts?.stop()
        AlarmPlayer.tocar(
            this, prefs.somUri, prefs.vibrar, prefs.volumeAlto,
            prefs.soFone, prefs.semFoneTocaNoCelular, prefs.despertarSuave && Plus.ativo.value
        )
        TripBus.state.value = TripBus.state.value.copy(alarmeTocando = true, motivo = motivo)

        val telaCheia = PendingIntent.getActivity(
            this, 10, Intent(this, AlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val parar = PendingIntent.getService(
            this, 11, Intent(this, TrackingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(this, CH_ALARME)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("⏰ Acorda! Você está chegando")
            .setContentText(motivo)
            .setStyle(NotificationCompat.BigTextStyle().bigText(motivo))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setFullScreenIntent(telaCheia, true)
            .setContentIntent(telaCheia)
            .setOngoing(true)
            .addAction(0, "ACORDEI", parar)
            .build()
        try { nm.notify(N_ALARME, n) } catch (_: SecurityException) {}
        nm.cancel(N_CIDADE)
        atualizarNotifViagem()
    }

    // ---------- Notificações ----------

    private fun criarCanais() {
        nm.createNotificationChannel(
            NotificationChannel(CH_DESVIO, "Aviso de rota diferente", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Avisa e vibra se você estiver se afastando do destino"
                enableVibration(true); vibrationPattern = longArrayOf(0, 400, 200, 400, 200, 700)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_CONTATO, "Avisar quem vai te buscar", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Lembrete pra mandar no WhatsApp que você está chegando"
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_VIAGEM, "Viagem em andamento", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Mostra distância e tempo até o destino"
                setShowBadge(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_CIDADE, "Cidade atual", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Avisa por qual cidade você está passando"
                enableVibration(false)
                setSound(null, null)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_ALARME, "Alarme de chegada", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "O alarme que te acorda antes do destino"
                setSound(null, null) // o som é tocado pelo próprio app
                enableVibration(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                setBypassDnd(true)
            }
        )
    }

    private fun abrirApp(): PendingIntent = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun notifViagem(): android.app.Notification {
        val s = TripBus.state.value
        val titulo = "Indo para ${s.destino}"
        val texto = when {
            s.alarmeTocando -> "Alarme tocando — você está chegando!"
            s.esperandoGps -> "Procurando sinal de GPS…"
            else -> buildString {
                s.distanciaKm?.let { append(formatarKm(it)) }
                s.etaMin?.let { append(" · ~${formatarMin(it)}") }
                if (s.semSinal) append(" · sem sinal de GPS")
                s.cidadeAtual?.let { append("\nAgora em: $it") }
            }
        }
        val encerrar = PendingIntent.getService(
            this, 12, Intent(this, TrackingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CH_VIAGEM)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(titulo)
            .setContentText(texto.lineSequence().first())
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(abrirApp())
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, "Encerrar viagem", encerrar)
            .build()
    }

    private fun atualizarNotifViagem() {
        if (!rodando) return
        try { nm.notify(N_VIAGEM, notifViagem()) } catch (_: SecurityException) {}
        Widget.atualizar(this, forcar = false)
    }

    // ---------- Fim ----------

    private fun finalizar() {
        rodando = false
        AlarmPlayer.parar(this)
        handler.removeCallbacksAndMessages(null)
        try { lm.removeUpdates(this) } catch (_: Exception) {}
        intervaloAtual = 0L
        nm.cancel(N_ALARME)
        nm.cancel(N_CIDADE)
        tts?.stop(); tts?.shutdown(); tts = null; ttsPronto = false
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        TripBus.state.value = TripState()
        Widget.atualizar(this)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (rodando) finalizar()
        trabalho.shutdownNow()
        super.onDestroy()
    }
}

fun formatarKm(km: Double): String =
    if (km < 1) "${(km * 1000).roundToInt()} m" else if (km < 10) String.format(Locale("pt", "BR"), "%.1f km", km) else "${km.roundToInt()} km"

fun formatarMin(min: Double): String {
    val m = min.roundToInt().coerceAtLeast(1)
    return if (m < 60) "$m min" else "${m / 60}h${(m % 60).toString().padStart(2, '0')}"
}
