package br.lucas.acordaai

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private lateinit var prefs: Prefs
    private var versao by mutableIntStateOf(0) // força recomposição ao voltar das configurações

    private val pedirPermissoes =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { versao++ }

    private val escolherToque =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            val data = res.data
            if (res.resultCode == RESULT_OK && data != null) {
                val uri = IntentCompat.getParcelableExtra(data, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
                if (uri != null) {
                    prefs.somUri = uri.toString()
                    prefs.somNome = try {
                        RingtoneManager.getRingtone(this, uri)?.getTitle(this) ?: "Som do celular"
                    } catch (_: Exception) { "Som do celular" }
                    versao++
                }
            }
        }

    private val escolherMusica =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                try {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: Exception) {}
                prefs.somUri = uri.toString()
                prefs.somNome = nomeDoArquivo(uri)
                versao++
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        enableEdgeToEdge()
        val acoes = Acoes(
            pedirLocalENotif = {
                val lista = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                if (Build.VERSION.SDK_INT >= 33) lista += Manifest.permission.POST_NOTIFICATIONS
                pedirPermissoes.launch(lista.toTypedArray())
            },
            abrirTelaCheia = {
                if (Build.VERSION.SDK_INT >= 34) abrir(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$packageName")))
            },
            abrirBateria = {
                abrir(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
            },
            abrirGps = { abrir(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) },
            escolherToque = {
                val i = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                    putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
                    putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Som do alarme")
                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                    putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
                    if (prefs.somUri.isNotEmpty()) putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(prefs.somUri))
                }
                try { escolherToque.launch(i) } catch (_: Exception) {}
            },
            escolherMusica = { try { escolherMusica.launch(arrayOf("audio/*")) } catch (_: Exception) {} },
            iniciar = { TrackingService.iniciar(this) },
            encerrar = { TrackingService.encerrar(this) }
        )
        setContent {
            AcordaTheme {
                FundoNoite {
                    TelaPrincipal(prefs, versao, acoes)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        versao++
    }

    private fun abrir(i: Intent) {
        try { startActivity(i) } catch (_: Exception) {
            try { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) } catch (_: Exception) {}
        }
    }

    private fun nomeDoArquivo(uri: Uri): String {
        try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) return c.getString(0).substringBeforeLast('.')
            }
        } catch (_: Exception) {}
        return "Música escolhida"
    }
}

class Acoes(
    val pedirLocalENotif: () -> Unit,
    val abrirTelaCheia: () -> Unit,
    val abrirBateria: () -> Unit,
    val abrirGps: () -> Unit,
    val escolherToque: () -> Unit,
    val escolherMusica: () -> Unit,
    val iniciar: () -> Unit,
    val encerrar: () -> Unit
)

data class Permissoes(
    val local: Boolean,
    val notif: Boolean,
    val telaCheia: Boolean,
    val bateria: Boolean,
    val gpsLigado: Boolean
)

fun lerPermissoes(ctx: Context): Permissoes {
    fun tem(p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED
    val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
    val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    return Permissoes(
        local = tem(Manifest.permission.ACCESS_FINE_LOCATION),
        notif = Build.VERSION.SDK_INT < 33 || tem(Manifest.permission.POST_NOTIFICATIONS),
        telaCheia = Build.VERSION.SDK_INT < 34 || nm.canUseFullScreenIntent(),
        bateria = pm.isIgnoringBatteryOptimizations(ctx.packageName),
        gpsLigado = try { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) } catch (_: Exception) { true }
    )
}

// ======================== TELAS ========================

@Composable
fun TelaPrincipal(prefs: Prefs, versao: Int, acoes: Acoes) {
    val trip by TripBus.state.collectAsState()
    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Cabecalho()
        if (trip.ativa) TelaViagem(trip, acoes) else TelaConfig(prefs, versao, acoes)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun Cabecalho() {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)) {
        Box(
            Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Sol, SolForte))),
            contentAlignment = Alignment.Center
        ) { Text("☾", color = Noite, fontSize = 26.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.width(12.dp))
        Column {
            Text("Acorda Aí", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text("Durma na viagem. A gente te acorda.", fontSize = 13.sp, color = TextoSuave)
        }
    }
}

@Composable
fun Bloco(titulo: String, icone: ImageVector? = null, conteudo: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Cartao.copy(alpha = 0.92f)),
        border = BorderStroke(1.dp, CartaoBorda),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icone != null) {
                    Icon(icone, null, tint = Sol, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(titulo, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White)
            }
            conteudo()
        }
    }
}

@Composable
fun LinhaSwitch(titulo: String, descricao: String?, valor: Boolean, aoMudar: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { aoMudar(!valor) }
            .padding(vertical = 4.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(titulo, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (descricao != null) Text(descricao, color = TextoSuave, fontSize = 12.5.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = valor, onCheckedChange = aoMudar,
            colors = SwitchDefaults.colors(checkedThumbColor = Noite, checkedTrackColor = Sol)
        )
    }
}

@Composable
fun TelaConfig(prefs: Prefs, versao: Int, acoes: Acoes) {
    val ctx = LocalContext.current
    // "versao" muda quando o usuário volta das configurações / escolhe som
    val perm = remember(versao) { lerPermissoes(ctx) }
    var destino by remember { mutableStateOf(prefs.destino()) }
    var busca by remember { mutableStateOf("") }
    var porTempo by remember { mutableStateOf(prefs.porTempo) }
    var minutos by remember { mutableIntStateOf(prefs.minutos) }
    var porDist by remember { mutableStateOf(prefs.porDistancia) }
    var km by remember { mutableIntStateOf(prefs.km) }
    var vibrar by remember { mutableStateOf(prefs.vibrar) }
    var volumeAlto by remember { mutableStateOf(prefs.volumeAlto) }
    var avisoCidade by remember { mutableStateOf(prefs.avisoCidade) }
    var falarCidade by remember { mutableStateOf(prefs.falarCidade) }
    var alertaSinal by remember { mutableStateOf(prefs.alertaSinal) }
    var testando by remember { mutableStateOf(false) }
    var soFone by remember { mutableStateOf(prefs.soFone) }
    var semFoneCel by remember { mutableStateOf(prefs.semFoneTocaNoCelular) }
    var avisoTeste by remember { mutableStateOf<String?>(null) }
    val foneAgora = remember(versao, soFone, testando) { AlarmPlayer.foneConectado(ctx) }
    val somNome = remember(versao) { prefs.somNome }

    // ---------- Destino ----------
    Bloco("Pra onde você vai?", Icons.Filled.LocationOn) {
        val d = destino
        if (d != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.horizontalGradient(listOf(Sol.copy(alpha = 0.22f), SolForte.copy(alpha = 0.12f))))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text(d.nome, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(Cidades.nomesUf[d.uf] ?: d.uf, color = TextoSuave, fontSize = 13.sp)
                }
                Icon(
                    Icons.Filled.Close, "Trocar destino", tint = Color.White,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { destino = null; prefs.salvarDestino(null) }
                        .padding(6.dp)
                )
            }
        } else {
            OutlinedTextField(
                value = busca,
                onValueChange = { busca = it },
                placeholder = { Text("Digite a cidade (ex: Cascavel)") },
                leadingIcon = { Icon(Icons.Filled.Search, null, tint = TextoSuave) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Sol, unfocusedBorderColor = CartaoBorda,
                    cursorColor = Sol, focusedTextColor = Color.White, unfocusedTextColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth()
            )
            val resultados = remember(busca) { Cidades.buscar(ctx, busca) }
            resultados.forEach { c ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { destino = c; prefs.salvarDestino(c); busca = "" }
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Filled.LocationOn, null, tint = TextoSuave, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(c.nome, color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text(c.uf, color = Sol, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
            if (busca.length >= 2 && resultados.isEmpty()) {
                Text("Nenhuma cidade encontrada.", color = TextoSuave, fontSize = 13.sp)
            }
        }
    }

    // ---------- Quando acordar ----------
    Bloco("Quando te acordar", Icons.Filled.Notifications) {
        LinhaSwitch("Pelo tempo que falta", "Calculado pela velocidade real do ônibus", porTempo) {
            porTempo = it; prefs.porTempo = it
        }
        AnimatedVisibility(porTempo) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(5, 10, 15, 20, 30).forEach { m ->
                    FilterChip(
                        selected = minutos == m,
                        onClick = { minutos = m; prefs.minutos = m },
                        label = { Text("$m min", fontSize = 13.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Sol, selectedLabelColor = Noite, labelColor = Color.White
                        )
                    )
                }
            }
        }
        HorizontalDivider(color = CartaoBorda)
        LinhaSwitch("Pela distância", "Quando estiver a $km km do destino", porDist) {
            porDist = it; prefs.porDistancia = it
        }
        AnimatedVisibility(porDist) {
            Slider(
                value = km.toFloat(),
                onValueChange = { km = it.roundToInt() },
                onValueChangeFinished = { prefs.km = km },
                valueRange = 1f..40f
            )
        }
        Text(
            "Segurança extra: o alarme sempre toca quando faltar 1 km, mesmo com tudo desligado.",
            color = TextoSuave, fontSize = 12.sp
        )
    }

    // ---------- Som ----------
    Bloco("Som do alarme", Icons.Filled.PlayArrow) {
        Text("Onde tocar", color = TextoSuave, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false to "No celular", true to "Só no fone").forEach { (valor, rotulo) ->
                FilterChip(
                    selected = soFone == valor,
                    onClick = { soFone = valor; prefs.soFone = valor; avisoTeste = null },
                    label = { Text(rotulo, fontSize = 14.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Sol, selectedLabelColor = Noite, labelColor = Color.White
                    )
                )
            }
        }
        if (soFone) {
            Text(
                "O alarme sai só no fone (com fio ou Bluetooth) e pausa a música que estiver tocando. " +
                    "Ninguém em volta escuta. " +
                    if (foneAgora != null) "Fone conectado agora: ${foneAgora.productName}." else "Nenhum fone conectado agora.",
                color = if (foneAgora != null) Verde else TextoSuave, fontSize = 12.5.sp, lineHeight = 16.sp
            )
            LinhaSwitch(
                "Sem fone na hora, tocar no celular",
                if (semFoneCel) "Se o fone desconectar ou acabar a bateria, toca no alto-falante"
                else "Se não tiver fone conectado, o celular só vibra",
                semFoneCel
            ) { semFoneCel = it; prefs.semFoneTocaNoCelular = it }
        }
        HorizontalDivider(color = CartaoBorda)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("♪", color = Sol, fontSize = 22.sp)
            Spacer(Modifier.width(10.dp))
            Text(somNome, color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = {
                if (testando) { AlarmPlayer.parar(ctx); testando = false }
                else {
                    val ok = AlarmPlayer.testar(ctx, prefs.somUri, soFone)
                    testando = ok
                    avisoTeste = if (ok) null else "Conecte o fone pra testar."
                }
            }) { Text(if (testando) "Parar" else "Testar", color = Sol) }
        }
        avisoTeste?.let { Text(it, color = Sol, fontSize = 13.sp) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = acoes.escolherToque, modifier = Modifier.weight(1f), border = BorderStroke(1.dp, CartaoBorda)) {
                Text("Sons do celular", color = Color.White, fontSize = 13.sp)
            }
            OutlinedButton(onClick = acoes.escolherMusica, modifier = Modifier.weight(1f), border = BorderStroke(1.dp, CartaoBorda)) {
                Text("Minhas músicas", color = Color.White, fontSize = 13.sp)
            }
        }
        LinhaSwitch("Vibrar junto", null, vibrar) { vibrar = it; prefs.vibrar = it }
        LinhaSwitch("Volume alto automático", "Sobe o volume do alarme na hora de tocar", volumeAlto) {
            volumeAlto = it; prefs.volumeAlto = it
        }
    }

    // ---------- Durante a viagem ----------
    Bloco("Durante a viagem", Icons.Filled.LocationOn) {
        LinhaSwitch("Avisar a cidade atual", "Notificação a cada cidade que o ônibus passa", avisoCidade) {
            avisoCidade = it; prefs.avisoCidade = it
        }
        LinhaSwitch("Falar o nome da cidade", "Voz do celular anuncia: \"Passando por Toledo, Paraná\"", falarCidade) {
            falarCidade = it; prefs.falarCidade = it
        }
        LinhaSwitch("Alarme se o GPS perder sinal", "Se ficar sem sinal perto do destino, estima a chegada e toca", alertaSinal) {
            alertaSinal = it; prefs.alertaSinal = it
        }
    }

    // ---------- Permissões ----------
    val faltando = !perm.local || !perm.notif || !perm.telaCheia || !perm.bateria || !perm.gpsLigado
    if (faltando) {
        Bloco("Deixe tudo pronto", Icons.Filled.Warning) {
            Text("Pra o alarme funcionar com a tela bloqueada:", color = TextoSuave, fontSize = 13.sp)
            ItemPermissao("Localização e notificações", perm.local && perm.notif, acoes.pedirLocalENotif)
            ItemPermissao("GPS ligado", perm.gpsLigado, acoes.abrirGps)
            ItemPermissao("Alarme em tela cheia", perm.telaCheia, acoes.abrirTelaCheia)
            ItemPermissao("Não economizar bateria no app", perm.bateria, acoes.abrirBateria)
        }
    }

    // ---------- Botão ----------
    val pronto = destino != null && perm.local
    Button(
        onClick = {
            if (!perm.local || !perm.notif) acoes.pedirLocalENotif() else acoes.iniciar()
        },
        enabled = destino != null,
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Sol, contentColor = Noite),
        modifier = Modifier
            .fillMaxWidth()
            .height(62.dp)
    ) {
        Text(
            when {
                destino == null -> "Escolha o destino"
                !pronto -> "Permitir localização"
                else -> "Iniciar viagem  ➜"
            },
            fontSize = 18.sp, fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
fun ItemPermissao(nome: String, ok: Boolean, acao: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = !ok, onClick = acao)
            .padding(vertical = 6.dp)
    ) {
        Icon(
            if (ok) Icons.Filled.CheckCircle else Icons.Filled.Warning, null,
            tint = if (ok) Verde else Sol, modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(nome, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
        if (!ok) Text("Ativar", color = Sol, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
fun TelaViagem(t: TripState, acoes: Acoes) {
    Card(
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = Cartao),
        border = BorderStroke(1.dp, if (t.alarmeTocando) Sol else CartaoBorda),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("INDO PARA", color = TextoSuave, fontSize = 12.sp, letterSpacing = 2.sp)
            Text(t.destino, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            if (t.esperandoGps) {
                Text("Procurando sinal de GPS…", color = Sol, fontSize = 16.sp)
                Text("Deixe o celular perto da janela se demorar.", color = TextoSuave, fontSize = 13.sp)
            } else {
                Text(
                    t.distanciaKm?.let { formatarKm(it) } ?: "--",
                    color = Sol, fontSize = 54.sp, fontWeight = FontWeight.ExtraBold
                )
                Text(
                    t.etaMin?.let { "chegada em ~${formatarMin(it)}" } ?: "calculando o tempo…",
                    color = Color.White, fontSize = 16.sp
                )
                val ini = t.distanciaInicialKm
                val dist = t.distanciaKm
                if (ini != null && dist != null && ini > 0) {
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (1 - dist / ini).toFloat().coerceIn(0f, 1f) },
                        color = Sol, trackColor = CartaoBorda,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }
        }
    }

    Bloco("Agora", Icons.Filled.LocationOn) {
        InfoLinha("Cidade atual", t.cidadeAtual ?: "descobrindo…")
        InfoLinha("Velocidade média", t.velocidadeKmh?.let { "${it.roundToInt()} km/h" } ?: "--")
        InfoLinha("Sinal de GPS", if (t.semSinal) "perdido — estimando" else if (t.esperandoGps) "procurando" else "ok")
    }

    if (t.alarmeTocando) {
        Text(t.motivo ?: "Você está chegando!", color = Sol, fontSize = 16.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = acoes.encerrar,
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Sol, contentColor = Noite),
            modifier = Modifier.fillMaxWidth().height(70.dp)
        ) { Text("ACORDEI!", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold) }
    } else {
        Text(
            "Pode bloquear a tela e dormir. 😴\nO alarme toca sozinho na hora certa.",
            color = TextoSuave, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
        )
        OutlinedButton(
            onClick = acoes.encerrar,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, Vermelho.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth().height(54.dp)
        ) { Text("Encerrar viagem", color = Vermelho, fontSize = 16.sp) }
    }
}

@Composable
fun InfoLinha(rotulo: String, valor: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(rotulo, color = TextoSuave, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(valor, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}
