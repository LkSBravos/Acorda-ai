package app.acordaai

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import kotlin.math.sin

/** O trem saindo da estação, em loop (tutorial). */
@Composable
fun AnimTremMini(modifier: Modifier) {
    val u = tempoLoop(5200)
    Canvas(modifier) {
        val esc = size.width / 270f; val h = size.height / esc
        clipRect { withTransform({ scale(esc, esc, Offset.Zero) }) { cenaTrem(270f, h, u * 4.4f) } }
    }
}

/** Mapa estilizado: a rota vai sendo percorrida até o pino do destino. */
@Composable
fun AnimMapa(modifier: Modifier) {
    val u = tempoLoop(5000)
    Canvas(modifier) {
        val d = density; val w = size.width; val h = size.height
        drawRect(Color(0xFF141B3F))
        // quarteirões e ruas
        var y = 0f; var k = 0
        while (y < h) { drawLine(Color(0xFF243063), Offset(0f, y), Offset(w, y + 30 * d), (if (k % 3 == 0) 5f else 2f) * d); y += 38 * d; k++ }
        var x = 0f; k = 0
        while (x < w) { drawLine(Color(0xFF243063), Offset(x, 0f), Offset(x - 20 * d, h), (if (k % 4 == 0) 5f else 2f) * d); x += 44 * d; k++ }
        drawOval(Color(0xFF1E3A6E), Offset(w * 0.62f, h * 0.08f), Size(w * 0.5f, h * 0.3f)) // lago
        drawRoundRect(Color(0xFF1D3B33), Offset(w * 0.05f, h * 0.6f), Size(w * 0.3f, h * 0.22f), androidx.compose.ui.geometry.CornerRadius(14 * d)) // parque
        // rota
        val rota = Path().apply {
            moveTo(w * 0.12f, h * 0.88f); cubicTo(w * 0.3f, h * 0.7f, w * 0.2f, h * 0.45f, w * 0.48f, h * 0.48f)
            cubicTo(w * 0.75f, h * 0.5f, w * 0.6f, h * 0.22f, w * 0.82f, h * 0.18f)
        }
        val pm = PathMeasure().apply { setPath(rota, false) }
        val p = (u * 1.15f).coerceAtMost(1f)
        val feito = Path(); pm.getSegment(0f, pm.length * p, feito, true)
        drawPath(rota, Color(0x88FF7A59), style = Stroke(3 * d, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))))
        drawPath(feito, Sol, style = Stroke(5 * d, cap = StrokeCap.Round))
        val eu = pm.getPosition(pm.length * p)
        // destino
        val dx = w * 0.82f; val dy = h * 0.18f
        drawPath(Path().apply { moveTo(dx, dy); cubicTo(dx - 12 * d, dy - 14 * d, dx - 12 * d, dy - 30 * d, dx, dy - 30 * d); cubicTo(dx + 12 * d, dy - 30 * d, dx + 12 * d, dy - 14 * d, dx, dy); close() }, Color(0xFFFF7A59))
        drawCircle(Color.White, 4.5f * d, Offset(dx, dy - 21 * d))
        // eu
        val pulso = 0.5f + 0.5f * sin(u * 40f)
        drawCircle(Brush.radialGradient(listOf(Sol.copy(alpha = 0.5f * pulso + 0.2f), Color.Transparent), center = eu, radius = 26 * d), 26 * d, eu)
        drawCircle(Color.White, 10 * d, eu); drawCircle(Sol, 7 * d, eu)
    }
}

/** Estante com gatinho trocando de roupinha e plantas coloridas (tutorial e promo). */
@Composable
fun AnimGatoEstante(modifier: Modifier) {
    val u = tempoLoop(9000)
    val tt = tempoLoop(600_000) * 600f
    Canvas(modifier) {
        val d = density; val w = size.width; val h = size.height
        val e = ESTILOS_ESTANTE[0]
        drawRect(lerp(e.sombra, Color.Black, 0.45f)); fundoEstante("tijolo", 0f, 0f, w, h, d)
        val base = h * 0.82f
        tabua(0f, base, w, e.madeira, e.sombra, d, 2)
        val roupas = listOf("natal", "lacinho", "coroa", "bruxa", "cachecol", "oculos")
        val pelos = listOf("laranja", "cinza", "frajola", "siames", "tricolor", "preto")
        val i = (u * roupas.size).toInt().coerceIn(0, roupas.size - 1)
        val cx = w / 2
        lombadaDe("Dom Casmurro", cx - 118 * d, base, 34 * d, d); lombadaDe("Iracema", cx - 86 * d, base, 34 * d, d)
        enfeite("violeta", cx - 52 * d, base, 38 * d, d, tt, 1)
        withTransform({ scale(1.35f, 1.35f, Offset(cx + 30 * d, base)) }) { gatoReal(cx - 8 * d, base, 76 * d, d, tt, pelos[i], roupas[i]) }
        enfeite("tulipas", cx + 82 * d, base, 38 * d, d, tt, 0)
        samambaia(w * 0.16f, 0f, d, tt); cordaoDeLuz(w * 0.35f, w * 0.62f, 4 * d, d, tt)
    }
}
