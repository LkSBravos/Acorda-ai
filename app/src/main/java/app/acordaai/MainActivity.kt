package app.acordaai

import kotlinx.coroutines.launch
import android.Manifest
import androidx.compose.material3.Scaffold
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.border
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
        Plus.carregar(this)
        Skins.carregar(this)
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
            encerrar = { TrackingService.encerrar(this) },
            adicionarLivro = {
                if (!Biblioteca.podeAdicionar(this)) {
                    ErroBus.msg.value = "Sem o Plus, a estante guarda até ${Plus.LIMITE_ESTANTE} livros em andamento"
                    Plus.pedir()
                } else try {
                    escolherLivro.launch(arrayOf("application/pdf", "application/epub+zip", "text/plain", "application/octet-stream"))
                } catch (_: Exception) {}
            }
        )
        abrirLink(intent)
        setContent {
            val ceu = lembrarCeu(this)
            androidx.compose.runtime.CompositionLocalProvider(LocalCeu provides ceu) {
            AcordaTheme {
                FundoNoite {
                    TelaPrincipal(prefs, versao, acoes)
                }
            }
            }
        }
    }

    private val escolherLivro =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
                ErroBus.msg.value = "Adicionando livro…"
                Biblioteca.adicionar(this, uri)
            }
        }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        abrirLink(intent)
    }

    /** Link de grupo de leitura vindo de um amigo (acordaai://grupo?d=...). */
    private fun abrirLink(i: Intent?) {
        i?.getStringExtra("tela")?.let { NavBus.tela.value = it; i.removeExtra("tela") }
        // atalho / widget / favorito: já começa a viagem
        Favoritos.destinoDe(i ?: return)?.let { c ->
            i.action = null
            prefs.salvarDestino(c); prefs.adicionarRecente(c)
            NavBus.aba.value = Aba.VIAGEM
            val perm = lerPermissoes(this)
            if (TripBus.state.value.ativa) ErroBus.msg.value = "Já tem uma viagem em andamento"
            else if (perm.local && perm.notif) { TrackingService.iniciar(this); Partida.mostrar(this, c.rotulo) }
            else ErroBus.msg.value = "Libere a localização e as notificações pra começar"
            versao++
            return
        }
        val u = i.data ?: return
        if (u.scheme != "acordaai") return
        if (u.host == "convite") { u.getQueryParameter("r")?.let { tratarLinkConvite(this, it) }; i.data = null; return }
        val d = u.getQueryParameter("d") ?: return
        ErroBus.msg.value = Grupos.importar(this, d)
        NavBus.aba.value = Aba.LEITURA
        i.data = null
    }

    override fun onResume() {
        super.onResume()
        CeuBus.atualizarClima(this)
        PixPendente.conferir(this)
        kotlinx.coroutines.MainScope().launch { Convite.atualizarDeVezEmQuando(this@MainActivity) }
        Thread { Backup.autoSeHora(applicationContext) }.start()
        if (!TripBus.state.value.ativa) Widget.atualizar(applicationContext)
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
    val encerrar: () -> Unit,
    val adicionarLivro: () -> Unit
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

enum class Aba(val titulo: String, val icone: ImageVector) {
    VIAGEM("Viagem", Icons.Filled.LocationOn),
    LEITURA("Leitura", Icones.Livro),
    JOGOS("Jogos", Icones.Controle),
    ALARME("Alarme", Icons.Filled.Notifications),
    AJUSTES("Ajustes", Icons.Filled.Settings)
}

object NavBus {
    val aba = kotlinx.coroutines.flow.MutableStateFlow<Aba?>(null)
    val tela = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
}

@Composable
fun TelaPrincipal(prefs: Prefs, versao: Int, acoes: Acoes) {
    val trip by TripBus.state.collectAsState()
    var aba by rememberSaveable { mutableStateOf(Aba.VIAGEM) }
    var aberto by rememberSaveable { mutableStateOf<String?>(null) } // "livro:ID" ou "jogo:NOME"
    LaunchedEffect(trip.ativa) { if (trip.ativa) { aba = Aba.VIAGEM; aberto = null } }
    val pedido by NavBus.aba.collectAsState()
    LaunchedEffect(pedido) { pedido?.let { aba = it; aberto = null; NavBus.aba.value = null } }
    val ctxInicio = LocalContext.current
    var checouInicio by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!checouInicio) { checouInicio = true; BoasVindas.telaInicial(ctxInicio, trip.ativa)?.let { aberto = it } }
    }
    val pedidoTela by NavBus.tela.collectAsState()
    LaunchedEffect(pedidoTela) { pedidoTela?.let { aberto = it; NavBus.tela.value = null } }
    val msg by ErroBus.msg.collectAsState()
    LaunchedEffect(msg) { if (msg != null) { kotlinx.coroutines.delay(3500); ErroBus.msg.value = null } }

    Box(Modifier.fillMaxSize()) {
        val a = aberto
        if (a != null) {
            Box(Modifier.fillMaxSize().systemBarsPadding()) {
                when {
                    a.startsWith("livro:") -> {
                        val id = a.removePrefix("livro:")
                        val ctx = LocalContext.current
                        val tipo = remember(id) { Biblioteca.livro(ctx, id)?.tipo }
                        if (tipo == "fisico") TelaFoco(id) { aberto = null } else TelaLeitor(id) { aberto = null }
                    }
                    a.startsWith("jogo:") -> TelaJogo(Jogo.valueOf(a.removePrefix("jogo:"))) { aberto = null }
                    a == "tela:plus" -> TelaPlus { aberto = null }
                    a == "tela:tutorial" -> TelaTutorial { aberto = null }
                    a == "tela:promo" -> TelaPromoPlus { aberto = null }
                    a == "tela:passaporte" -> TelaPassaporte { aberto = null }
                    a == "tela:estante" -> TelaEstante { aberto = null }
                    a == "tela:estatisticas" -> TelaEstatisticas { aberto = null }
                    a == "tela:conquistas" -> TelaConquistas { aberto = null }
                    a == "tela:convite" -> TelaConvite { aberto = null }
                }
            }
        } else {
            AvisoAtualizacao()
            Scaffold(
                containerColor = Color.Transparent,
                bottomBar = {
                    NavigationBar(containerColor = Color(0xFF10163A), tonalElevation = 0.dp) {
                        Aba.entries.forEach { t ->
                            NavigationBarItem(
                                selected = aba == t,
                                onClick = { aba = t },
                                icon = { Icon(t.icone, null) },
                                label = { Text(t.titulo, fontSize = 11.sp, maxLines = 1, fontWeight = if (aba == t) FontWeight.Bold else FontWeight.Normal) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Noite, indicatorColor = Sol,
                                    selectedTextColor = Color.White, unselectedIconColor = TextoSuave, unselectedTextColor = TextoSuave
                                )
                            )
                        }
                    }
                }
            ) { pad ->
                key(aba) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(pad)
                            .imePadding()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        when (aba) {
                            Aba.VIAGEM -> if (trip.ativa) TelaViagem(trip, acoes) else AbaViagem(prefs, versao, acoes) { aba = it }
                            Aba.LEITURA -> AbaLeitura({ aberto = "livro:$it" }, acoes.adicionarLivro)
                            Aba.JOGOS -> AbaJogos { aberto = "jogo:${it.name}" }
                            Aba.ALARME -> AbaAlarme(prefs, versao, acoes)
                            Aba.AJUSTES -> AbaAjustes(prefs, versao, acoes)
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                }
            }
        }
        val partida by Partida.destino.collectAsState()
        partida?.let { TremPartindo(it) { Partida.destino.value = null } }
        val m = msg
        if (m != null) {
            Text(
                m, color = Noite, fontWeight = FontWeight.Bold, fontSize = 14.sp, textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 96.dp, start = 24.dp, end = 24.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Sol)
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            )
        }
    }
}

@Composable
fun TituloAba(titulo: String, subtitulo: String) {
    Column(Modifier.padding(top = 6.dp)) {
        Text(titulo, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
        Text(subtitulo, fontSize = 14.sp, color = TextoSuave)
    }
}

@Composable
fun Bloco(titulo: String?, icone: ImageVector? = null, conteudo: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Cartao.copy(alpha = 0.94f)),
        border = BorderStroke(1.dp, CartaoBorda),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (titulo != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (icone != null) {
                        Box(
                            Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(Sol.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) { Icon(icone, null, tint = Sol, modifier = Modifier.size(18.dp)) }
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(titulo, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White)
                }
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
fun Chips(opcoes: List<Pair<String, Boolean>>, aoEscolher: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
        opcoes.forEachIndexed { i, (rotulo, sel) ->
            FilterChip(
                selected = sel,
                onClick = { aoEscolher(i) },
                label = { Text(rotulo, fontSize = 13.5.sp) },
                shape = RoundedCornerShape(12.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Sol, selectedLabelColor = Noite, labelColor = Color.White
                )
            )
        }
    }
}

fun resumoAlarme(prefs: Prefs): String {
    val quando = buildList {
        if (prefs.porTempo) add("${prefs.minutos} min antes")
        if (prefs.porDistancia) add("a ${prefs.km} km")
    }.ifEmpty { listOf("ao chegar (1 km)") }.joinToString(" ou ")
    val onde = if (prefs.soFone) "só no fone" else "no celular"
    return "Toca $quando, $onde"
}

// ---------------- Aba Viagem ----------------

@Composable
fun AbaViagem(prefs: Prefs, versao: Int, acoes: Acoes, irPara: (Aba) -> Unit) {
    val ctx = LocalContext.current
    val perm = remember(versao) { lerPermissoes(ctx) }
    var destino by remember { mutableStateOf(prefs.destino()) }
    var busca by remember { mutableStateOf("") }
    val recentes = remember(versao, destino) { prefs.recentes() }
    val hora = remember { java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }
    val ceu = LocalCeu.current
    val saudacao = when (hora) { in 5..11 -> "Bom dia"; in 12..17 -> "Boa tarde"; else -> "Boa noite" }

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
        Column(Modifier.weight(1f)) {
            Text(saudacao + if (ceu.chuva) " · chovendo por aí 🌧" else "", fontSize = 14.sp, color = Color.White.copy(alpha = 0.75f))
            Text("Acorda Aí", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
        }
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Sol, SolForte))),
            contentAlignment = Alignment.Center
        ) { Text(if (ceu.sol != null) "☀" else "☾", color = Noite, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
    }

    Box(Modifier.fillMaxWidth().height(165.dp)) {
        IlustracaoNoite(Modifier.fillMaxSize())
        if (ceu.chuva) Chuva(Modifier.matchParentSize().clip(RoundedCornerShape(28.dp)), 45)
        Text(
            "Durma na viagem.\nA gente te acorda.",
            color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, lineHeight = 23.sp,
            modifier = Modifier.padding(18.dp)
        )
    }

    var escolherMapa by remember { mutableStateOf(false) }
    var salvarFav by remember { mutableStateOf<Cidade?>(null) }
    if (escolherMapa) EscolherNoMapa(destino, { escolherMapa = false }) { c -> destino = c; prefs.salvarDestino(c); escolherMapa = false }
    salvarFav?.let { c -> DialogoFavorito(c) { salvarFav = null } }
    Bloco("Pra onde você vai?", Icons.Filled.Search) {
        val d = destino
        if (d != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.horizontalGradient(listOf(Sol.copy(alpha = 0.22f), SolForte.copy(alpha = 0.10f))))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Icon(Icons.Filled.LocationOn, null, tint = Sol, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    val ponto = d.nome.contains(" · ")
                    Text(d.nome.substringBefore(" · "), color = Color.White, fontSize = if (ponto) 17.sp else 20.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                    Text(if (ponto) d.nome.substringAfter(" · ") + " - " + d.uf else (Cidades.nomesUf[d.uf] ?: d.uf), color = TextoSuave, fontSize = 13.sp)
                }
                Text("⭐", fontSize = 20.sp, modifier = Modifier.clip(CircleShape).clickable { salvarFav = d }.padding(6.dp))
                Icon(
                    Icons.Filled.Close, "Trocar destino", tint = Color.White,
                    modifier = Modifier.clip(CircleShape).clickable { destino = null; prefs.salvarDestino(null) }.padding(6.dp)
                )
            }
        } else {
            LinhaFavoritos { c -> destino = c; prefs.salvarDestino(c) }
            OutlinedTextField(
                value = busca,
                onValueChange = { busca = it },
                placeholder = { Text("Digite a cidade de destino") },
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.05f))
                    .clickable { escolherMapa = true }.padding(horizontal = 12.dp, vertical = 11.dp)
            ) {
                Text("🗺️", fontSize = 18.sp); Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Escolher um ponto no mapa", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text("Bairro, rua, rodoviária, a casa de alguém…", color = TextoSuave, fontSize = 12.sp)
                }
                Text("›", color = Sol, fontSize = 22.sp)
            }
            if (busca.isEmpty() && recentes.isNotEmpty()) {
                Text("Recentes", color = TextoSuave, fontSize = 13.sp)
                Chips(recentes.map { it.rotulo to false }) { i ->
                    val c = recentes[i]; destino = c; prefs.salvarDestino(c)
                }
            }
        }
    }

    // resumo do alarme -> leva pra aba Alarme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Cartao.copy(alpha = 0.7f))
            .clickable { irPara(Aba.ALARME) }
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Icon(Icons.Filled.Notifications, null, tint = Sol, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(remember(versao) { resumoAlarme(prefs) }, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text("Alterar", color = Sol, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }

    FaixaAtualizacao()
    CartaoPassaporte { NavBus.tela.value = "tela:passaporte" }

    val faltando = !perm.local || !perm.notif || !perm.telaCheia || !perm.bateria || !perm.gpsLigado
    if (faltando) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Sol.copy(alpha = 0.12f))
                .clickable { irPara(Aba.AJUSTES) }
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Icon(Icons.Filled.Warning, null, tint = Sol, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text("Faltam permissões pro alarme funcionar com a tela bloqueada", color = Color.White, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
            Text("Ver", color = Sol, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }

    var avisoBateria by remember { mutableStateOf(false) }
    val iniciarJa = { destino?.let { prefs.adicionarRecente(it); acoes.iniciar(); Partida.mostrar(ctx, it.rotulo) }; Unit }
    if (avisoBateria) DialogoBateria(perm.bateria, acoes.abrirBateria, { avisoBateria = false; iniciarJa() }) { avisoBateria = false }
    Button(
        onClick = {
            val d = destino
            if (!perm.local || !perm.notif) acoes.pedirLocalENotif()
            else if (d != null) {
                if (!perm.bateria || (Marca.passos() != null && !Marca.conferido(ctx))) avisoBateria = true
                else iniciarJa()
            }
        },
        enabled = destino != null,
        shape = RoundedCornerShape(22.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Sol, contentColor = Noite),
        modifier = Modifier.fillMaxWidth().height(62.dp)
    ) {
        Text(
            when {
                destino == null -> "Escolha o destino"
                !perm.local -> "Permitir localização"
                else -> "Iniciar viagem  ➜"
            },
            fontSize = 18.sp, fontWeight = FontWeight.ExtraBold
        )
    }
}

// ---------------- Viagem em andamento ----------------

@Composable
fun TelaViagem(t: TripState, acoes: Acoes) {
    TituloAba(if (t.alarmeTocando) "Hora de acordar!" else "Viagem em andamento", "Indo para ${t.destino}")
    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = Cartao),
        border = BorderStroke(1.dp, if (t.alarmeTocando) Sol else CartaoBorda),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val ini = t.distanciaInicialKm
            val dist = t.distanciaKm
            val prog = if (ini != null && dist != null && ini > 0) (1 - dist / ini).toFloat() else 0f
            IlustracaoRota(prog, Modifier.fillMaxWidth().height(130.dp), t.alarmeTocando)
            Spacer(Modifier.height(6.dp))
            if (t.esperandoGps) {
                Text("Procurando sinal de GPS…", color = Sol, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text("Deixe o celular perto da janela se demorar.", color = TextoSuave, fontSize = 13.sp)
            } else {
                Text(dist?.let { formatarKm(it) } ?: "--", color = Sol, fontSize = 52.sp, fontWeight = FontWeight.ExtraBold)
                Text(t.etaMin?.let { "chegada em ~${formatarMin(it)}" } ?: "calculando o tempo…", color = Color.White, fontSize = 16.sp)
            }
        }
    }

    if (t.desvio) Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Vermelho.copy(alpha = 0.16f))
            .border(1.dp, Vermelho.copy(alpha = 0.5f), RoundedCornerShape(16.dp)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("⚠️", fontSize = 22.sp, modifier = Modifier.padding(end = 10.dp))
        Column {
            Text("Rota diferente do esperado", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text("Você está se afastando do destino. Confira no mapa se está no caminho certo.", color = TextoSuave, fontSize = 13.sp, lineHeight = 17.sp)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Bloquinho("Cidade atual", t.cidadeAtual ?: "…", Modifier.weight(1.4f))
        Bloquinho("Média", t.velocidadeKmh?.let { "${it.roundToInt()} km/h" } ?: "--", Modifier.weight(1f))
        Bloquinho("GPS", if (t.semSinal) "sem sinal" else if (t.esperandoGps) "buscando" else "ok", Modifier.weight(1f),
            cor = if (t.semSinal) Vermelho else if (t.esperandoGps) Sol else Verde)
    }
    CartaoMapa(t)
    BotaoAvisarChegada(t.destino, t.etaMin)

    if (t.alarmeTocando) {
        Text(t.motivo ?: "Você está chegando!", color = Sol, fontSize = 16.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = acoes.encerrar,
            shape = RoundedCornerShape(22.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Sol, contentColor = Noite),
            modifier = Modifier.fillMaxWidth().height(70.dp)
        ) { Text("ACORDEI!", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold) }
    } else {
        Text(
            "Pode bloquear a tela e descansar.\nO alarme toca sozinho na hora certa.",
            color = TextoSuave, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
        )
        OutlinedButton(
            onClick = acoes.encerrar,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, Vermelho.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth().height(54.dp)
        ) { Text("Encerrar viagem", color = Vermelho, fontSize = 16.sp) }
    }
}

@Composable
fun Bloquinho(rotulo: String, valor: String, modifier: Modifier, cor: Color = Color.White) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Cartao)
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Text(rotulo, color = TextoSuave, fontSize = 12.sp)
        Spacer(Modifier.height(2.dp))
        Text(valor, color = cor, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2, lineHeight = 18.sp)
    }
}

// ---------------- Aba Alarme ----------------

@Composable
fun AbaAlarme(prefs: Prefs, versao: Int, acoes: Acoes) {
    val ctx = LocalContext.current
    var porTempo by remember { mutableStateOf(prefs.porTempo) }
    var minutos by remember { mutableIntStateOf(prefs.minutos) }
    var porDist by remember { mutableStateOf(prefs.porDistancia) }
    var km by remember { mutableIntStateOf(prefs.km) }
    var vibrar by remember { mutableStateOf(prefs.vibrar) }
    var volumeAlto by remember { mutableStateOf(prefs.volumeAlto) }
    var soFone by remember { mutableStateOf(prefs.soFone) }
    var semFoneCel by remember { mutableStateOf(prefs.semFoneTocaNoCelular) }
    var testando by remember { mutableStateOf(false) }
    var avisoTeste by remember { mutableStateOf<String?>(null) }
    var somEscolhido by remember(versao) { mutableStateOf(prefs.somNome) }
    val somNome = somEscolhido
    val plusAtivo = plusAtivo()
    var suave by remember { mutableStateOf(prefs.despertarSuave) }
    val foneAgora = remember(versao, soFone, testando) { AlarmPlayer.foneConectado(ctx) }

    TituloAba("Alarme", "Quando e como te acordar")
    IlustracaoDespertador(Modifier.fillMaxWidth().height(130.dp), soFone)

    Bloco("Quando tocar", Icons.Filled.Notifications) {
        LinhaSwitch("Pelo tempo que falta", "Calculado pela velocidade média real da viagem", porTempo) {
            porTempo = it; prefs.porTempo = it
        }
        AnimatedVisibility(porTempo) {
            Chips(listOf(5, 10, 15, 20, 30).map { "$it min" to (minutos == it) }) { i ->
                minutos = listOf(5, 10, 15, 20, 30)[i]; prefs.minutos = minutos
            }
        }
        HorizontalDivider(color = CartaoBorda)
        LinhaSwitch("Pela distância", "Quando faltar $km km", porDist) { porDist = it; prefs.porDistancia = it }
        AnimatedVisibility(porDist) {
            Slider(
                value = km.toFloat(), onValueChange = { km = it.roundToInt() },
                onValueChangeFinished = { prefs.km = km }, valueRange = 1f..40f
            )
        }
        Text("Segurança extra: sempre toca quando faltar 1 km.", color = TextoSuave, fontSize = 12.sp)
    }

    Bloco("Onde tocar", Icons.Filled.PlayArrow) {
        Chips(listOf("No celular" to !soFone, "Só no fone" to soFone)) { i ->
            soFone = i == 1; prefs.soFone = soFone; avisoTeste = null
        }
        if (soFone) {
            Text(
                "O som sai só no fone (com fio ou Bluetooth) e pausa sua música. Ninguém em volta escuta. " +
                    if (foneAgora != null) "Conectado agora: ${foneAgora.productName}." else "Nenhum fone conectado agora.",
                color = if (foneAgora != null) Verde else TextoSuave, fontSize = 12.5.sp, lineHeight = 16.sp
            )
            LinhaSwitch(
                "Sem fone na hora, tocar no celular",
                if (semFoneCel) "Se o fone desconectar, toca no alto-falante" else "Se não tiver fone, o celular só vibra",
                semFoneCel
            ) { semFoneCel = it; prefs.semFoneTocaNoCelular = it }
        }
    }

    Bloco("Som", Icons.Filled.PlayArrow) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Sol.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) { Text("♪", color = Sol, fontSize = 20.sp) }
            Spacer(Modifier.width(12.dp))
            Text(somNome, color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = {
                if (testando) { AlarmPlayer.parar(ctx); testando = false }
                else {
                    val ok = AlarmPlayer.testar(ctx, prefs.somUri, soFone)
                    testando = ok
                    avisoTeste = if (ok) null else "Conecte o fone pra testar."
                }
            }) { Text(if (testando) "Parar" else "Testar", color = Sol, fontWeight = FontWeight.Bold) }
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Toques exclusivos", color = TextoSuave, fontSize = 13.sp)
            Spacer(Modifier.width(6.dp)); SeloPlus()
        }
        Chips(Toques.lista.map { (id, nome) -> nome to (prefs.somUri.endsWith("$id.wav")) }) { i ->
            if (!plusAtivo) Plus.pedir() else {
                val (id, nome) = Toques.lista[i]
                prefs.somUri = android.net.Uri.fromFile(Toques.arquivo(ctx, id)).toString()
                prefs.somNome = nome
                somEscolhido = nome
                AlarmPlayer.testar(ctx, prefs.somUri, soFone); testando = true
            }
        }
        LinhaSwitch("Despertar suave ✦", "O som começa baixinho e vai subindo; a vibração vai ficando mais forte", suave && plusAtivo) {
            if (!plusAtivo) Plus.pedir() else { suave = it; prefs.despertarSuave = it }
        }
        LinhaSwitch("Vibrar junto", null, vibrar) { vibrar = it; prefs.vibrar = it }
        LinhaSwitch("Volume alto automático", "Sobe o volume na hora de tocar", volumeAlto) {
            volumeAlto = it; prefs.volumeAlto = it
        }
    }
    BlocoAvisarAlguem()
}

// ---------------- Aba Ajustes ----------------

@Composable
fun AbaAjustes(prefs: Prefs, versao: Int, acoes: Acoes) {
    val ctx = LocalContext.current
    val perm = remember(versao) { lerPermissoes(ctx) }
    var avisoCidade by remember { mutableStateOf(prefs.avisoCidade) }
    var avisoDesvio by remember { mutableStateOf(prefs.avisoDesvio) }
    var falarCidade by remember { mutableStateOf(prefs.falarCidade) }
    var alertaSinal by remember { mutableStateOf(prefs.alertaSinal) }
    val versaoApp = remember {
        try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "" } catch (_: Exception) { "" }
    }

    TituloAba("Ajustes", "Avisos, permissões e sobre o app")
    FaixaAtualizacao()

    val plus = plusAtivo()
    if (plus) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(Brush.horizontalGradient(listOf(Sol.copy(alpha = 0.25f), SolForte.copy(alpha = 0.15f))))
                .clickable { NavBus.tela.value = "tela:plus" }.padding(16.dp)
        ) {
            Text("✦", color = Sol, fontSize = 22.sp); Spacer(Modifier.width(10.dp))
            Text("Acorda Aí Plus ativo", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        }
    } else ChamadaPlus("Conheça o Acorda Aí Plus: passaporte, estante decorada, sons pra ler e muito mais")
    CartaoConvite()

    Bloco("Durante a viagem", Icons.Filled.LocationOn) {
        LinhaSwitch("Avisar a cidade atual", "Notificação a cada cidade que você passa", avisoCidade) {
            avisoCidade = it; prefs.avisoCidade = it
        }
        LinhaSwitch("Avisar se a rota desviar", "Vibra e avisa se você estiver se afastando do destino", avisoDesvio) {
            avisoDesvio = it; prefs.avisoDesvio = it
        }
        LinhaSwitch("Falar o nome da cidade", "Voz anuncia: \"Passando por Campinas, São Paulo\"", falarCidade) {
            falarCidade = it; prefs.falarCidade = it
        }
        LinhaSwitch("Alarme se o GPS perder sinal", "Estima a chegada e toca se estiver perto", alertaSinal) {
            alertaSinal = it; prefs.alertaSinal = it
        }
        var partidaTrem by remember { mutableStateOf(Partida.ligada(ctx)) }
        LinhaSwitch("Trem partindo ao iniciar", "Animação de \"Boa viagem\" com apito suave", partidaTrem) {
            partidaTrem = it; Partida.setLigada(ctx, it)
        }
    }

    var temaHorario by remember { mutableStateOf(prefs.temaHorario) }
    var mostrarChuva by remember { mutableStateOf(prefs.mostrarChuva) }
    Bloco("Aparência", Icons.Filled.Settings) {
        LinhaSwitch("Cores conforme o horário", "Madrugada estrelada, manhã azul, laranja do entardecer", temaHorario) {
            temaHorario = it; prefs.temaHorario = it
        }
        LinhaSwitch("Mostrar quando está chovendo", "Consulta o tempo da sua região (usa internet)", mostrarChuva) {
            mostrarChuva = it; prefs.mostrarChuva = it
            if (it) CeuBus.atualizarClima(ctx, forcar = true)
        }
    }

    var temaCeu by remember { mutableStateOf(prefs.ceuTema) }
    var icone by remember { mutableStateOf(IconeApp.atual(ctx)) }
    Bloco("Céus e ícones", Icons.Filled.Settings) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Céu do app", color = TextoSuave, fontSize = 13.sp); Spacer(Modifier.width(6.dp)); SeloPlus()
        }
        Chips(NOMES_TEMAS.map { (id, nome) -> nome to ((if (plus) temaCeu else "auto") == id) }) { i ->
            val id = NOMES_TEMAS[i].first
            if (id != "auto" && !plus) Plus.pedir() else { temaCeu = id; prefs.ceuTema = id }
        }
        var ceuW by remember { mutableStateOf(CeuWidget.tipoNoite(ctx)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Céu do widget no entardecer e à noite", color = TextoSuave, fontSize = 13.sp); Spacer(Modifier.width(6.dp)); SeloPlus()
        }
        Chips(CEUS_WIDGET.map { (id, nome) -> nome to ((if (plus) ceuW else "meteoros") == id) }) { i ->
            val id = CEUS_WIDGET[i].first
            if (id != "meteoros" && !plus) Plus.pedir() else { ceuW = id; CeuWidget.setTipoNoite(ctx, id); Widget.atualizar(ctx) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Ícone do app", color = TextoSuave, fontSize = 13.sp); Spacer(Modifier.width(6.dp)); SeloPlus()
        }
        Chips(IconeApp.opcoes.map { (id, nome) -> nome to (icone == id) }) { i ->
            val id = IconeApp.opcoes[i].first
            if (id != "IconePadrao" && !plus) Plus.pedir()
            else { IconeApp.trocar(ctx, id); icone = id; ErroBus.msg.value = "Ícone trocado! Pode levar alguns segundos pra aparecer." }
        }
    }

    Bloco("Permissões", Icons.Filled.CheckCircle) {
        Text("Pra o alarme tocar com a tela bloqueada:", color = TextoSuave, fontSize = 13.sp)
        ItemPermissao("Localização e notificações", perm.local && perm.notif, acoes.pedirLocalENotif)
        ItemPermissao("GPS ligado", perm.gpsLigado, acoes.abrirGps)
        ItemPermissao("Alarme em tela cheia", perm.telaCheia, acoes.abrirTelaCheia)
        ItemPermissao("Não economizar bateria no app", perm.bateria, acoes.abrirBateria)
    }
    BlocoMarca()
    BlocoBackup()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Cartao.copy(alpha = 0.9f))
            .clickable { NavBus.tela.value = "tela:tutorial" }.padding(16.dp)
    ) {
        Text("🎬", fontSize = 20.sp); Spacer(Modifier.width(10.dp))
        Text("Ver o tutorial de novo", color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text("›", color = Sol, fontSize = 22.sp)
    }

    Bloco("Sobre", Icons.Filled.Settings) {
        Text(
            "Funciona em qualquer viagem: ônibus, carona, carro de aplicativo, trem ou van. " +
                "Usa só o GPS do celular, sem internet, e sua localização não sai do aparelho.",
            color = TextoSuave, fontSize = 13.5.sp, lineHeight = 19.sp
        )
        Text("Acorda Aí · versão $versaoApp", color = Color.White, fontSize = 13.sp)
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
