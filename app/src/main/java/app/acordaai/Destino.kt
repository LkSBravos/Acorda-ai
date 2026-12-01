package app.acordaai

import android.content.Context
import android.content.Intent
import android.location.Geocoder
import android.location.LocationManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import java.io.File
import java.util.Locale

// ======================= favoritos =======================

data class Favorito(val icone: String, val nome: String, val destino: Cidade)

val ICONES_FAVORITO = listOf("🏠" to "Casa", "💼" to "Trabalho", "🎓" to "Faculdade", "❤️" to "Amor", "👪" to "Família", "🏖️" to "Praia", "⭐" to "Outro")

object Favoritos {
    const val ACAO_IR = "app.acordaai.IR"
    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("acorda_ai", Context.MODE_PRIVATE)

    fun lista(ctx: Context): List<Favorito> = try {
        val a = JSONArray(sp(ctx).getString("favoritos", "[]"))
        (0 until a.length()).map { i -> a.getJSONObject(i).let { o ->
            Favorito(o.getString("i"), o.getString("n"), Cidade(o.getString("dn"), o.getString("uf"), o.getDouble("la"), o.getDouble("lo")))
        } }
    } catch (_: Exception) { emptyList() }

    private fun salvar(ctx: Context, l: List<Favorito>) {
        val a = JSONArray()
        l.forEach { f -> a.put(JSONObject().put("i", f.icone).put("n", f.nome).put("dn", f.destino.nome).put("uf", f.destino.uf).put("la", f.destino.lat).put("lo", f.destino.lon)) }
        sp(ctx).edit().putString("favoritos", a.toString()).apply()
        atualizarAtalhos(ctx); Widget.atualizar(ctx)
    }
    fun adicionar(ctx: Context, f: Favorito) = salvar(ctx, (lista(ctx).filter { it.nome != f.nome } + f).take(6))
    fun remover(ctx: Context, nome: String) = salvar(ctx, lista(ctx).filter { it.nome != nome })

    /** Intent que abre o app e já começa a viagem pra esse destino. */
    fun intentIr(ctx: Context, c: Cidade): Intent = Intent(ctx, MainActivity::class.java).setAction(ACAO_IR)
        .putExtra("nome", c.nome).putExtra("uf", c.uf).putExtra("lat", c.lat).putExtra("lon", c.lon)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    fun destinoDe(i: Intent): Cidade? {
        if (i.action != ACAO_IR) return null
        val n = i.getStringExtra("nome") ?: return null
        return Cidade(n, i.getStringExtra("uf") ?: "", i.getDoubleExtra("lat", 0.0), i.getDoubleExtra("lon", 0.0))
    }

    /** Atalhos ao segurar o ícone do app: "Ir pra Casa" etc. */
    fun atualizarAtalhos(ctx: Context) {
        try {
            val atalhos = lista(ctx).take(4).mapIndexed { i, f ->
                ShortcutInfoCompat.Builder(ctx, "fav$i")
                    .setShortLabel("${f.icone} ${f.nome}").setLongLabel("Ir pra ${f.nome}")
                    .setIcon(IconCompat.createWithResource(ctx, R.mipmap.ic_launcher))
                    .setIntent(intentIr(ctx, f.destino)).build()
            }
            ShortcutManagerCompat.setDynamicShortcuts(ctx, atalhos)
        } catch (_: Exception) {}
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LinhaFavoritos(aoEscolher: (Cidade) -> Unit) {
    val ctx = LocalContext.current
    var lista by remember { mutableStateOf(Favoritos.lista(ctx)) }
    var apagar by remember { mutableStateOf<Favorito?>(null) }
    if (lista.isEmpty()) return
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        lista.forEach { f ->
            Column(
                Modifier.clip(RoundedCornerShape(16.dp)).background(Sol.copy(alpha = 0.14f))
                    .combinedClickable(onClick = { aoEscolher(f.destino) }, onLongClick = { apagar = f })
                    .padding(horizontal = 14.dp, vertical = 9.dp)
            ) {
                Text("${f.icone} ${f.nome}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(f.destino.nome.substringBefore(" · ").take(22), color = TextoSuave, fontSize = 11.sp, maxLines = 1)
            }
        }
    }
    apagar?.let { f ->
        AlertDialog(onDismissRequest = { apagar = null }, title = { Text("Tirar ${f.nome} dos favoritos?") },
            confirmButton = { TextButton(onClick = { Favoritos.remover(ctx, f.nome); lista = Favoritos.lista(ctx); apagar = null }) { Text("Tirar", color = Sol) } },
            dismissButton = { TextButton(onClick = { apagar = null }) { Text("Cancelar", color = TextoSuave) } },
            containerColor = Cartao, titleContentColor = Color.White)
    }
}

/** Diálogo "Salvar como favorito". */
@Composable
fun DialogoFavorito(c: Cidade, fechar: () -> Unit) {
    val ctx = LocalContext.current
    var icone by remember { mutableStateOf(ICONES_FAVORITO[0]) }
    var nome by remember { mutableStateOf(ICONES_FAVORITO[0].second) }
    AlertDialog(
        onDismissRequest = fechar,
        title = { Text("Salvar nos favoritos") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(c.rotulo, color = TextoSuave, fontSize = 13.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ICONES_FAVORITO.forEach { p ->
                        Text("${p.first} ${p.second}", color = if (icone == p) Noite else Color.White, fontSize = 13.sp,
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (icone == p) Sol else Cartao)
                                .clickable { if (nome == icone.second || nome.isBlank()) nome = p.second; icone = p }.padding(horizontal = 10.dp, vertical = 7.dp))
                    }
                }
                OutlinedTextField(nome, { nome = it.take(16) }, label = { Text("Nome") }, singleLine = true)
                Text("Depois é só tocar nele, ou segurar o ícone do app, pra começar a viagem.", color = TextoSuave, fontSize = 12.sp)
            }
        },
        confirmButton = { TextButton(onClick = { if (nome.isNotBlank()) { Favoritos.adicionar(ctx, Favorito(icone.first, nome.trim(), c)); ErroBus.msg.value = "${icone.first} ${nome.trim()} salvo nos favoritos" }; fechar() }) { Text("Salvar", color = Sol, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = fechar) { Text("Cancelar", color = TextoSuave) } },
        containerColor = Cartao, titleContentColor = Color.White, textContentColor = Color.White
    )
}

// ======================= escolher um ponto no mapa =======================

private suspend fun nomeDoPonto(ctx: Context, lat: Double, lon: Double): Cidade = withContext(Dispatchers.IO) {
    val perto = Cidades.maisProxima(ctx, lat, lon)
    val uf = perto?.uf ?: ""
    try {
        if (Geocoder.isPresent()) {
            @Suppress("DEPRECATION")
            val a = Geocoder(ctx, Locale("pt", "BR")).getFromLocation(lat, lon, 1)?.firstOrNull()
            if (a != null) {
                val lugar = listOfNotNull(a.featureName?.takeIf { f -> f.any { it.isLetter() } && f != a.thoroughfare && f != a.subLocality }, a.thoroughfare, a.subLocality)
                    .distinct().take(2).joinToString(", ")
                val cidade = a.subAdminArea ?: a.locality ?: perto?.nome
                val nome = when {
                    lugar.isNotBlank() && cidade != null -> "$lugar · $cidade"
                    lugar.isNotBlank() -> lugar
                    else -> cidade ?: "Ponto no mapa"
                }
                return@withContext Cidade(nome.take(48), uf, lat, lon)
            }
        }
    } catch (_: Exception) {}
    Cidade("Ponto no mapa · ${perto?.nome ?: ""}".trimEnd(' ', '·'), uf, lat, lon)
}

private suspend fun buscarEndereco(ctx: Context, texto: String, perto: GeoPoint?): GeoPoint? = withContext(Dispatchers.IO) {
    try {
        @Suppress("DEPRECATION")
        val g = Geocoder(ctx, Locale("pt", "BR"))
        @Suppress("DEPRECATION")
        val r = if (perto != null) g.getFromLocationName(texto, 1, perto.latitude - 1.5, perto.longitude - 1.5, perto.latitude + 1.5, perto.longitude + 1.5)?.firstOrNull()
            ?: g.getFromLocationName(texto, 1)?.firstOrNull() else g.getFromLocationName(texto, 1)?.firstOrNull()
        r?.let { GeoPoint(it.latitude, it.longitude) }
    } catch (_: Exception) { null }
}

private fun ultimaPosicao(ctx: Context): GeoPoint? = try {
    val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
        .mapNotNull { try { @Suppress("MissingPermission") lm.getLastKnownLocation(it) } catch (_: Exception) { null } }
        .maxByOrNull { it.time }?.let { GeoPoint(it.latitude, it.longitude) }
} catch (_: Exception) { null }

/** Tela cheia: arraste o mapa até a mira ficar no lugar certo. */
@Composable
fun EscolherNoMapa(inicio: Cidade?, fechar: () -> Unit, escolher: (Cidade) -> Unit) {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    var mapa by remember { mutableStateOf<MapView?>(null) }
    var busca by remember { mutableStateOf("") }
    var ocupado by remember { mutableStateOf(false) }
    val partida = remember { inicio?.let { GeoPoint(it.lat, it.lon) } ?: ultimaPosicao(ctx) ?: GeoPoint(-15.79, -47.88) }
    Dialog(onDismissRequest = fechar, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color(0xFF10163A))) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { c ->
                    Configuration.getInstance().apply { userAgentValue = c.packageName; osmdroidBasePath = File(c.cacheDir, "osm"); osmdroidTileCache = File(c.cacheDir, "osm/tiles") }
                    MapView(c).apply {
                        setTileSource(TileSourceFactory.MAPNIK); setMultiTouchControls(true)
                        zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER); isTilesScaledToDpi = true
                        minZoomLevel = 4.0; maxZoomLevel = 19.0
                        controller.setZoom(if (inicio != null || ultimaPosicao(c) != null) 15.0 else 5.0); controller.setCenter(partida)
                        overlays.add(CopyrightOverlay(c))
                        mapa = this
                    }
                },
                onRelease = { it.onDetach() }
            )
            // mira no centro
            Box(Modifier.align(Alignment.Center).offset(y = (-20).dp)) {
                Text("📍", fontSize = 40.sp)
            }
            Box(Modifier.align(Alignment.Center).size(8.dp).clip(CircleShape).background(Color(0xFF10163A)))
            // topo: busca
            Column(Modifier.fillMaxWidth().align(Alignment.TopCenter).statusBarsPadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("✕", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.shadow(6.dp, CircleShape).clip(CircleShape).background(Color(0xF010163A)).clickable { fechar() }.padding(horizontal = 14.dp, vertical = 8.dp))
                    OutlinedTextField(
                        busca, { busca = it }, placeholder = { Text("Buscar endereço ou lugar") }, singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            escopo.launch {
                                ocupado = true
                                val p = buscarEndereco(ctx, busca, mapa?.mapCenter?.let { GeoPoint(it.latitude, it.longitude) })
                                ocupado = false
                                if (p != null) { mapa?.controller?.setZoom(16.5); mapa?.controller?.animateTo(p) } else ErroBus.msg.value = "Não achei esse endereço. Tente com o nome da cidade junto."
                            }
                        }),
                        colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color(0xF010163A), unfocusedContainerColor = Color(0xF010163A),
                            focusedBorderColor = Sol, unfocusedBorderColor = CartaoBorda, focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Sol),
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Arraste o mapa até o 📍 ficar onde você vai descer", color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xCC10163A)).padding(8.dp))
            }
            // baixo: confirmar
            Column(Modifier.fillMaxWidth().align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("📍 Onde estou", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.shadow(6.dp, RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp)).background(Color(0xF010163A))
                            .clickable { ultimaPosicao(ctx)?.let { mapa?.controller?.setZoom(16.0); mapa?.controller?.animateTo(it) } ?: run { ErroBus.msg.value = "Ainda não sei onde você está" } }
                            .padding(horizontal = 14.dp, vertical = 10.dp))
                }
                Button(
                    onClick = {
                        val c = mapa?.mapCenter ?: return@Button
                        escopo.launch { ocupado = true; val dest = nomeDoPonto(ctx, c.latitude, c.longitude); ocupado = false; escolher(dest) }
                    },
                    enabled = !ocupado,
                    shape = RoundedCornerShape(20.dp), colors = ButtonDefaults.buttonColors(containerColor = Sol, contentColor = Noite),
                    modifier = Modifier.fillMaxWidth().height(58.dp)
                ) { Text(if (ocupado) "Um segundo…" else "Usar este ponto", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold) }
            }
        }
    }
}
