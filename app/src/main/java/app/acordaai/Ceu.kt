package app.acordaai

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import kotlin.math.sin

/** Como o céu está agora: cores do fundo, estrelas, sol e chuva. */
data class Ceu(
    val topo: Color,
    val base: Color,
    val estrelas: Float,   // 0 = dia, 1 = noite cheia
    val sol: Float?,       // posição do sol no arco (0 = nascendo, 1 = se pondo), null à noite
    val chuva: Boolean,
    val fase: String,
    val efeito: String? = null
)

val LocalCeu = compositionLocalOf { calcularCeu(22f, false) }

object CeuBus {
    /** true = chovendo, false = sem chuva, null = não sei */
    val chovendo = MutableStateFlow<Boolean?>(null)
    val versao = MutableStateFlow(0)
    @Volatile private var ultimaBusca = 0L

    @SuppressLint("MissingPermission")
    fun atualizarClima(ctx: Context, forcar: Boolean = false) {
        val prefs = Prefs(ctx)
        if (!prefs.mostrarChuva) { chovendo.value = null; return }
        val agora = System.currentTimeMillis()
        if (!forcar && agora - ultimaBusca < 30 * 60_000L) return
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val loc = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .mapNotNull { try { lm.getLastKnownLocation(it) } catch (_: Exception) { null } }
            .maxByOrNull { it.time } ?: return
        ultimaBusca = agora
        Thread {
            try {
                val url = URL(
                    "https://api.open-meteo.com/v1/forecast?latitude=%.1f&longitude=%.1f&current=precipitation,weather_code"
                        .format(java.util.Locale.US, loc.latitude, loc.longitude)
                )
                val c = url.openConnection() as HttpURLConnection
                c.connectTimeout = 8000; c.readTimeout = 8000
                val corpo = c.inputStream.bufferedReader().use { it.readText() }
                c.disconnect()
                val atual = JSONObject(corpo).getJSONObject("current")
                val codigo = atual.optInt("weather_code", 0)
                val mm = atual.optDouble("precipitation", 0.0)
                // códigos WMO: 51-67 garoa/chuva, 80-82 pancadas, 95-99 trovoada
                val chove = mm > 0.05 || codigo in 51..67 || codigo in 80..82 || codigo in 95..99
                val mudou = chovendo.value != chove
                chovendo.value = chove
                CeuWidget.guardarChuva(ctx, chove)
                if (mudou) Widget.atualizar(ctx)
            } catch (_: Exception) {
                ultimaBusca = 0L // tenta de novo na próxima vez
            }
        }.start()
    }
}

// cores-chave ao longo do dia (hora, topo, base)
private val QUADROS = listOf(
    Triple(0f, Color(0xFF151F55), Color(0xFF070A1E)),    // madrugada estrelada
    Triple(4.5f, Color(0xFF1A2560), Color(0xFF0A0F2A)),
    Triple(6f, Color(0xFF3A3F8F), Color(0xFF9A5A8E)),    // amanhecer
    Triple(7.5f, Color(0xFF1F4FA3), Color(0xFF12306E)),  // azul escuro da manhã
    Triple(12f, Color(0xFF2A72C4), Color(0xFF15417F)),   // meio-dia
    Triple(15.5f, Color(0xFF2D6CB5), Color(0xFF1B3D78)),
    Triple(17.3f, Color(0xFFF2894A), Color(0xFF7A3A6E)), // laranja do entardecer
    Triple(18.6f, Color(0xFF8A3E6E), Color(0xFF2A1F55)), // crepúsculo
    Triple(20f, Color(0xFF1B2A6B), Color(0xFF0B1026)),   // noite
    Triple(24f, Color(0xFF151F55), Color(0xFF070A1E))
)

fun calcularCeu(hora: Float, chuva: Boolean): Ceu {
    val i = QUADROS.indexOfLast { it.first <= hora }.coerceIn(0, QUADROS.size - 2)
    val a = QUADROS[i]; val b = QUADROS[i + 1]
    val t = ((hora - a.first) / (b.first - a.first)).coerceIn(0f, 1f)
    var topo = lerp(a.second, b.second, t)
    var base = lerp(a.third, b.third, t)
    val estrelas = when {
        hora < 5f || hora >= 19.5f -> 1f
        hora < 6.5f -> 1f - (hora - 5f) / 1.5f
        hora > 18.3f -> (hora - 18.3f) / 1.2f
        else -> 0f
    }.coerceIn(0f, 1f)
    val sol = if (hora in 5.8f..18.6f) (hora - 5.8f) / 12.8f else null
    if (chuva) {
        topo = lerp(topo, Color(0xFF3B4560), 0.45f)
        base = lerp(base, Color(0xFF1A2030), 0.35f)
    }
    val fase = when {
        hora < 5f -> "Madrugada"; hora < 7f -> "Amanhecer"; hora < 12f -> "Manhã"
        hora < 17f -> "Tarde"; hora < 19f -> "Entardecer"; else -> "Noite"
    }
    return Ceu(topo, base, if (chuva) estrelas * 0.3f else estrelas, sol, chuva, fase)
}

fun horaAgora(): Float {
    val c = Calendar.getInstance()
    return c.get(Calendar.HOUR_OF_DAY) + c.get(Calendar.MINUTE) / 60f
}

@Composable
fun lembrarCeu(ctx: Context): Ceu {
    val v by CeuBus.versao.collectAsState()
    val chove by CeuBus.chovendo.collectAsState()
    var hora by remember { mutableFloatStateOf(horaAgora()) }
    LaunchedEffect(Unit) {
        while (true) {
            hora = horaAgora()
            CeuBus.atualizarClima(ctx)
            delay(60_000L)
        }
    }
    val prefs = remember(v) { Prefs(ctx) }
    val plus by Plus.ativo.collectAsState()
    val tema = if (plus) prefs.ceuTema else "auto"
    TEMAS_CEU[tema]?.let { return it }
    val horaUsada = if (prefs.temaHorario) hora else 22f
    return calcularCeu(horaUsada, prefs.mostrarChuva && chove == true)
}

/** Estrelas piscando no fundo (só aparecem à noite). */
@Composable
fun FundoEstrelas(intensidade: Float, modifier: Modifier) {
    if (intensidade <= 0.01f) return
    val t = rememberInfiniteTransition(label = "estrelas")
    val brilho by t.animateFloat(0f, 1f, infiniteRepeatable(tween(3000, easing = LinearEasing), RepeatMode.Reverse), label = "b")
    Canvas(modifier) {
        var s = 11L
        fun r(): Float { s = s * 16807 % 2147483647; return (s / 2147483647.0).toFloat() }
        repeat(70) { k ->
            val x = r() * size.width; val y = r() * size.height * 0.75f
            val raio = (0.6f + r() * 1.6f) * density
            val fase = r()
            val a = (0.25f + 0.55f * (if (k % 3 == 0) brilho else 1f - brilho * fase)) * intensidade
            drawCircle(Color.White.copy(alpha = a.coerceIn(0f, 1f)), raio, Offset(x, y))
        }
    }
}

/** Gotas de chuva caindo em diagonal. */
@Composable
fun Chuva(modifier: Modifier, densidade: Int = 90) {
    val t = rememberInfiniteTransition(label = "chuva")
    val queda by t.animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "q")
    Canvas(modifier) {
        var s = 29L
        fun r(): Float { s = s * 16807 % 2147483647; return (s / 2147483647.0).toFloat() }
        val comp = 14f * density
        repeat(densidade) {
            val x0 = r() * (size.width + 80f)
            val fase = r()
            val vel = 0.8f + r() * 0.5f
            val y = ((fase + queda * vel) % 1f) * (size.height + comp * 2) - comp
            val x = x0 - y * 0.15f
            drawLine(
                Color(0xFFBFD4FF).copy(alpha = 0.18f + r() * 0.22f),
                Offset(x, y), Offset(x - comp * 0.15f, y + comp),
                strokeWidth = 1.4f * density, cap = StrokeCap.Round
            )
        }
    }
}

/** Céus exclusivos do Plus. */
val TEMAS_CEU = mapOf(
    "aurora" to Ceu(Color(0xFF0E2A4A), Color(0xFF050B1C), 1f, null, false, "Aurora", "aurora"),
    "meteoros" to Ceu(Color(0xFF1A1450), Color(0xFF05060F), 1f, null, false, "Meteoros", "meteoros"),
    "praia" to Ceu(Color(0xFFFF8E6E), Color(0xFF24407A), 0f, 0.93f, false, "Praia", "praia"),
    "cerrado" to Ceu(Color(0xFF15123A), Color(0xFF5A2C1E), 0.9f, null, false, "Cerrado", "cerrado")
)
val NOMES_TEMAS = listOf("auto" to "Automático", "aurora" to "Aurora", "meteoros" to "Meteoros", "praia" to "Praia ao pôr do sol", "cerrado" to "Noite no cerrado")

@Composable
fun EfeitoCeu(efeito: String?, modifier: Modifier) {
    if (efeito == null) return
    val t = rememberInfiniteTransition(label = "efeito")
    val f by t.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart), label = "f")
    Canvas(modifier) {
        val w = size.width; val h = size.height; val d = density
        when (efeito) {
            "aurora" -> {
                listOf(Color(0xFF5EE6A8), Color(0xFF7C8CFF), Color(0xFF3FD0B0)).forEachIndexed { k, cor ->
                    val path = androidx.compose.ui.graphics.Path()
                    val y0 = h * (0.12f + k * 0.07f)
                    path.moveTo(0f, y0)
                    var x = 0f
                    while (x <= w) {
                        val y = y0 + sin((x / w * 6.28f) * (1.3f + k * 0.4f) + f * 6.28f + k) * 30 * d
                        path.lineTo(x, y); x += 12 * d
                    }
                    path.lineTo(w, y0 + 160 * d); path.lineTo(0f, y0 + 160 * d); path.close()
                    drawPath(path, androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(cor.copy(alpha = 0.32f), Color.Transparent), startY = y0 - 30 * d, endY = y0 + 160 * d))
                }
            }
            "meteoros" -> {
                repeat(3) { k ->
                    val fase = (f * 3 + k * 0.37f) % 1f
                    if (fase < 0.25f) {
                        val p = fase / 0.25f
                        val sx = w * (0.2f + 0.3f * k) ; val sy = h * (0.05f + 0.08f * k)
                        val cx = sx + p * w * 0.35f; val cy = sy + p * h * 0.2f
                        drawLine(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.9f * (1 - p))),
                            start = Offset(cx - 70 * d, cy - 40 * d), end = Offset(cx, cy)),
                            Offset(cx - 70 * d, cy - 40 * d), Offset(cx, cy), 2f * d, StrokeCap.Round)
                    }
                }
            }
            "praia" -> {
                val mar = h * 0.62f
                drawCircle(Color(0xFFFFD27A).copy(alpha = 0.9f), 46 * d, Offset(w * 0.5f, mar))
                drawRect(Color(0xFF1E3A70), Offset(0f, mar), androidx.compose.ui.geometry.Size(w, h - mar))
                for (i in 0 until 14) {
                    val y = mar + 8 * d + i * 14 * d
                    val lw = (60 - i * 3) * d
                    val x = w * 0.5f + sin(f * 6.28f * 2 + i) * 18 * d
                    drawLine(Color(0xFFFFC48A).copy(alpha = 0.5f - i * 0.03f), Offset(x - lw, y), Offset(x + lw, y), 2 * d)
                }
            }
            "cerrado" -> {
                val chao = h * 0.86f
                drawRect(Color(0xFF120C1E), Offset(0f, chao), androidx.compose.ui.geometry.Size(w, h - chao))
                listOf(0.12f to 1f, 0.42f to 0.7f, 0.78f to 1.2f).forEach { (px, e) ->
                    val x = w * px
                    val cor = Color(0xFF120C1E)
                    drawLine(cor, Offset(x, chao), Offset(x + 8 * d * e, chao - 60 * d * e), 7 * d * e, StrokeCap.Round)
                    drawLine(cor, Offset(x + 8 * d * e, chao - 60 * d * e), Offset(x - 14 * d * e, chao - 84 * d * e), 5 * d * e, StrokeCap.Round)
                    drawLine(cor, Offset(x + 8 * d * e, chao - 60 * d * e), Offset(x + 26 * d * e, chao - 90 * d * e), 5 * d * e, StrokeCap.Round)
                    drawCircle(cor, 20 * d * e, Offset(x - 14 * d * e, chao - 92 * d * e))
                    drawCircle(cor, 24 * d * e, Offset(x + 26 * d * e, chao - 100 * d * e))
                }
            }
        }
    }
}
