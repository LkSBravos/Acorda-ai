package app.acordaai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.io.File

private fun prefsMapa(ctx: Context) = ctx.applicationContext.getSharedPreferences("acorda_ai", Context.MODE_PRIVATE)

/** Deixa o OpenStreetMap com cara de noite: inverte as cores e devolve os tons (água azul, parques verdes). */
private val FILTRO_NOITE = ColorMatrixColorFilter(ColorMatrix().apply {
    val inverte = ColorMatrix(floatArrayOf(-1f, 0f, 0f, 0f, 255f, 0f, -1f, 0f, 0f, 255f, 0f, 0f, -1f, 0f, 255f, 0f, 0f, 0f, 1f, 0f))
    val gira180 = ColorMatrix(floatArrayOf(
        -0.574f, 1.43f, 0.144f, 0f, 0f,
        0.426f, 0.43f, 0.144f, 0f, 0f,
        0.426f, 1.43f, -0.856f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    ))
    val azulado = ColorMatrix(floatArrayOf(0.78f, 0f, 0f, 0f, 4f, 0f, 0.82f, 0f, 0f, 8f, 0f, 0f, 0.95f, 0f, 22f, 0f, 0f, 0f, 1f, 0f))
    set(inverte); postConcat(gira180); postConcat(azulado)
})

private fun bolinhaEu(ctx: Context): BitmapDrawable {
    val d = ctx.resources.displayMetrics.density; val t = (44 * d).toInt(); val c = t / 2f
    val b = Bitmap.createBitmap(t, t, Bitmap.Config.ARGB_8888); val cv = android.graphics.Canvas(b)
    cv.drawCircle(c, c, c, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = RadialGradient(c, c, c, 0x66FFB547, 0x00FFB547, Shader.TileMode.CLAMP) })
    cv.drawCircle(c, c, 10 * d, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; setShadowLayer(4 * d, 0f, 1 * d, 0x66000000) })
    cv.drawCircle(c, c, 7 * d, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFB547.toInt() })
    return BitmapDrawable(ctx.resources, b)
}

private fun pinoDestino(ctx: Context): BitmapDrawable {
    val d = ctx.resources.displayMetrics.density; val w = (30 * d).toInt(); val h = (40 * d).toInt()
    val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val cv = android.graphics.Canvas(b)
    val p = android.graphics.Path().apply {
        moveTo(w / 2f, h.toFloat()); cubicTo(w * 0.1f, h * 0.55f, 0f, h * 0.45f, 0f, w / 2f)
        arcTo(0f, 0f, w.toFloat(), w.toFloat(), 180f, 180f, false); cubicTo(w.toFloat(), h * 0.45f, w * 0.9f, h * 0.55f, w / 2f, h.toFloat()); close()
    }
    cv.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF7A59.toInt(); setShadowLayer(3 * d, 0f, 2 * d, 0x66000000) })
    cv.drawCircle(w / 2f, w / 2f, 5.5f * d, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
    return BitmapDrawable(ctx.resources, b)
}

/** Mapa da viagem: você, o destino, o caminho já feito e uma linha tracejada até o destino. */
@Composable
fun MapaViagem(t: TripState, modifier: Modifier = Modifier, cheio: Boolean = false, abrirCheio: (() -> Unit)? = null, fechar: (() -> Unit)? = null) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    val destLat = t.destLat ?: prefs.destLat; val destLon = t.destLon ?: prefs.destLon
    var seguir by remember { mutableStateOf(true) }
    var noite by remember { mutableStateOf(prefsMapa(ctx).getBoolean("mapaNoite", true)) }
    var enquadrar by remember { mutableIntStateOf(1) } // >0 = mostrar trajeto inteiro no próximo quadro
    val gpsEu = remember { bolinhaEu(ctx) }; val gpsDest = remember { pinoDestino(ctx) }

    Box(modifier.clip(RoundedCornerShape(if (cheio) 0.dp else 24.dp)).background(Color(0xFF10163A))) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { c ->
                Configuration.getInstance().apply {
                    userAgentValue = c.packageName
                    osmdroidBasePath = File(c.cacheDir, "osm"); osmdroidTileCache = File(c.cacheDir, "osm/tiles")
                }
                MapView(c).apply {
                    setTileSource(TileSourceFactory.MAPNIK)
                    setMultiTouchControls(true)
                    zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                    isTilesScaledToDpi = true
                    minZoomLevel = 4.0; maxZoomLevel = 19.0
                    controller.setZoom(13.0)
                    overlays.add(CopyrightOverlay(c).apply { setTextColor(android.graphics.Color.argb(150, 255, 255, 255)) })
                    overlays.add(Polyline(this).apply { id = "reta"; outlinePaint.apply { color = 0x99FF7A59.toInt(); strokeWidth = 3 * resources.displayMetrics.density; pathEffect = android.graphics.DashPathEffect(floatArrayOf(18f, 14f), 0f) } })
                    overlays.add(Polyline(this).apply { id = "feito"; outlinePaint.apply { color = 0xFFFFB547.toInt(); strokeWidth = 5 * resources.displayMetrics.density; strokeCap = Paint.Cap.ROUND } })
                    overlays.add(Marker(this).apply { id = "dest"; icon = gpsDest; setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM); setInfoWindow(null); title = null })
                    overlays.add(Marker(this).apply { id = "eu"; icon = gpsEu; setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER); setInfoWindow(null); title = null })
                    // mexeu no mapa com o dedo: para de seguir; e não deixa a tela rolar junto
                    setOnTouchListener { v, e ->
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                        if (e.actionMasked == MotionEvent.ACTION_MOVE) seguir = false
                        false
                    }
                }
            },
            onRelease = { it.onDetach() },
            update = { m ->
                m.overlayManager.tilesOverlay.setColorFilter(if (noite) FILTRO_NOITE else null)
                val eu = if (t.lat != null && t.lon != null) GeoPoint(t.lat, t.lon) else null
                val dest = GeoPoint(destLat, destLon)
                m.overlays.filterIsInstance<Marker>().forEach { mk ->
                    when (mk.id) {
                        "dest" -> mk.position = dest
                        "eu" -> { mk.isEnabled = eu != null; if (eu != null) mk.position = eu }
                    }
                }
                m.overlays.filterIsInstance<Polyline>().forEach { pl ->
                    when (pl.id) {
                        "feito" -> pl.setPoints(t.rota.map { GeoPoint(it.first, it.second) })
                        "reta" -> pl.setPoints(if (eu != null) listOf(eu, dest) else emptyList())
                    }
                }
                if (enquadrar > 0 && m.width > 0) {
                    val pts = listOfNotNull(eu, dest) + t.rota.takeLast(1).map { GeoPoint(it.first, it.second) }
                    if (pts.size >= 2) {
                        val box = BoundingBox.fromGeoPointsSafe(pts)
                        m.post { m.zoomToBoundingBox(box.increaseByScale(1.35f), enquadrar > 1, (40 * m.resources.displayMetrics.density).toInt()) }
                    } else m.controller.setCenter(eu ?: dest)
                    enquadrar = 0
                } else if (seguir && eu != null) m.controller.animateTo(eu)
                m.invalidate()
            }
        )

        // botões
        Column(Modifier.align(Alignment.TopEnd).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (cheio && fechar != null) BotaoMapa("✕") { fechar() }
            if (!cheio && abrirCheio != null) BotaoMapa("⤢") { abrirCheio() }
            BotaoMapa(if (noite) "☀" else "☾") { noite = !noite; prefsMapa(ctx).edit().putBoolean("mapaNoite", noite).apply() }
        }
        Row(Modifier.align(Alignment.BottomStart).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotaoMapa(if (seguir) "📍 Seguindo você" else "📍 Onde estou", largo = true, ativo = seguir) { seguir = true }
            BotaoMapa("🗺 Trajeto", largo = true) { seguir = false; enquadrar = 2 }
        }
    }
}

@Composable
private fun BotaoMapa(texto: String, largo: Boolean = false, ativo: Boolean = false, onClick: () -> Unit) {
    Text(
        texto, color = if (ativo) Noite else Color.White, fontSize = if (largo) 12.5.sp else 17.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (ativo) Sol else Color(0xE610163A))
            .clickable(onClick = onClick).padding(horizontal = if (largo) 12.dp else 12.dp, vertical = if (largo) 8.dp else 6.dp)
    )
}

/** Cartão do mapa na tela da viagem, com opção de abrir em tela cheia. */
@Composable
fun CartaoMapa(t: TripState) {
    var cheio by remember { mutableStateOf(false) }
    MapaViagem(t, Modifier.fillMaxWidth().height(300.dp), abrirCheio = { cheio = true })
    if (cheio) Dialog(onDismissRequest = { cheio = false }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        MapaViagem(t, Modifier.fillMaxSize(), cheio = true, fechar = { cheio = false })
    }
}
