package app.acordaai

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class EstiloEstante(val nome: String, val madeira: Color, val sombra: Color, val fundo: Color)

val ESTILOS_ESTANTE = listOf(
    EstiloEstante("Carvalho", Color(0xFFB07A45), Color(0xFF7A5230), Color(0xFF1A1530)),
    EstiloEstante("Nogueira", Color(0xFF6B4A33), Color(0xFF3E2A1C), Color(0xFF15122A)),
    EstiloEstante("Branca", Color(0xFFE9E6F2), Color(0xFFB8B3CC), Color(0xFF1C2246)),
    EstiloEstante("Noturna", Color(0xFF2C3870), Color(0xFF1A2250), Color(0xFF0C1030))
)

private fun spE(ctx: Context) = ctx.applicationContext.getSharedPreferences("estante", Context.MODE_PRIVATE)

private val CORES_LOMBADA = listOf(
    Color(0xFFFF8566), Color(0xFF7C8CFF), Color(0xFF5EE6A8), Color(0xFFFFB547), Color(0xFFB57CFF),
    Color(0xFF4FC3F7), Color(0xFFE9E6FF), Color(0xFFEF5D7A), Color(0xFF8BC34A)
)

private fun DrawScope.lombada(l: Livro, x: Float, base: Float, lw: Float, d: Float) = lombadaDe(l.titulo, x, base, lw, d)

private val OURO = listOf(Color(0xFF9C6F22), Color(0xFFFFE3A0), Color(0xFFC8922E), Color(0xFF8A5E1A))

/** Lombada de livro com volume (luz e sombra), faixas douradas, textura de tecido e título. */
fun DrawScope.lombadaDe(titulo: String, x: Float, base: Float, lw: Float, d: Float, alpha: Float = 1f, marcador: Boolean = false) {
    val h = titulo.hashCode() and 0x7fffffff
    val cor = CORES_LOMBADA[h % CORES_LOMBADA.size]
    val alt = (88 + (h / 7) % 34) * d
    val larg = lw * (0.72f + ((h / 3) % 20) / 100f)
    val inclinado = (h / 11) % 9 == 0
    val estilo = (h / 13) % 4
    val escuro = androidx.compose.ui.graphics.lerp(cor, Color.Black, 0.42f)
    val claro = androidx.compose.ui.graphics.lerp(cor, Color.White, 0.28f)
    val claroTexto = (cor.red * 0.3f + cor.green * 0.59f + cor.blue * 0.11f) < 0.55f
    val desenhar: DrawScope.() -> Unit = {
        // sombra no chão da prateleira
        drawOval(Color.Black.copy(alpha = 0.32f * alpha), Offset(x - 2 * d, base - 2.5f * d), Size(larg + 7 * d, 5 * d))
        // corpo com volume (como um cilindro achatado)
        drawRoundRect(
            Brush.horizontalGradient(0f to escuro, 0.16f to cor, 0.42f to claro, 0.7f to cor, 1f to escuro, startX = x, endX = x + larg),
            Offset(x, base - alt), Size(larg, alt), CornerRadius(2.5f * d), alpha = alpha
        )
        // duas cores em alguns livros (capa dura com cantoneira)
        if (estilo == 1) drawRect(Color.Black.copy(alpha = 0.22f * alpha), Offset(x, base - alt), Size(larg, alt * 0.2f))
        if (estilo == 2) drawRect(Color.Black.copy(alpha = 0.18f * alpha), Offset(x, base - alt * 0.24f), Size(larg, alt * 0.24f))
        // textura de tecido: fios finos
        var k = 0
        while (k < 7) {
            val fx = x + larg * (0.1f + k * 0.13f)
            drawLine(Color.White.copy(alpha = 0.045f * alpha), Offset(fx, base - alt + 2 * d), Offset(fx, base - 2 * d), 0.6f * d)
            k++
        }
        var y = base - alt + 3 * d
        while (y < base - 3 * d) { drawLine(Color.Black.copy(alpha = 0.04f * alpha), Offset(x + 1 * d, y), Offset(x + larg - 1 * d, y), 0.5f * d); y += 3 * d }
        // faixas douradas com brilho
        val ouro = Brush.horizontalGradient(OURO, startX = x, endX = x + larg)
        listOf(base - alt + 8 * d, base - alt + 12 * d, base - 13 * d, base - 9 * d).forEach {
            drawRect(ouro, Offset(x + larg * 0.1f, it), Size(larg * 0.8f, 1.5f * d), alpha = 0.9f * alpha)
        }
        // etiqueta de papel em alguns
        if (estilo == 3) drawRoundRect(Color(0xFFF3EAD3).copy(alpha = 0.92f * alpha), Offset(x + larg * 0.18f, base - alt * 0.72f), Size(larg * 0.64f, alt * 0.44f), CornerRadius(2 * d))
        // reflexo de luz na borda
        drawLine(Color.White.copy(alpha = 0.22f * alpha), Offset(x + larg * 0.38f, base - alt + 3 * d), Offset(x + larg * 0.38f, base - 3 * d), 1.2f * d)
        // contorno sutil
        drawRoundRect(Color.Black.copy(alpha = 0.3f * alpha), Offset(x, base - alt), Size(larg, alt), CornerRadius(2.5f * d), style = androidx.compose.ui.graphics.drawscope.Stroke(0.8f * d))
        // título na vertical
        val p = android.graphics.Paint().apply {
            color = if (estilo == 3) android.graphics.Color.argb((230 * alpha).toInt(), 40, 30, 20)
                else if (claroTexto) android.graphics.Color.argb((235 * alpha).toInt(), 255, 236, 190)
                else android.graphics.Color.argb((220 * alpha).toInt(), 28, 22, 48)
            textSize = 9.5f * d; isAntiAlias = true
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
        }
        val texto = titulo.take(16)
        drawContext.canvas.nativeCanvas.apply {
            save(); translate(x + larg / 2 + 3.5f * d, base - 20 * d); rotate(-90f)
            drawText(texto, 0f, 0f, p); restore()
        }
        // marcador de página (fitinha) nos livros que ainda estão sendo lidos
        if (marcador) {
            val fx = x + larg * 0.7f; val fw = 5f * d; val topo = base - alt - 7 * d; val fim = base - alt + 17 * d
            val fita = androidx.compose.ui.graphics.Path().apply {
                moveTo(fx, topo); lineTo(fx + fw, topo); lineTo(fx + fw, fim); lineTo(fx + fw / 2, fim - 3.5f * d); lineTo(fx, fim); close()
            }
            drawPath(fita, Color.Black.copy(alpha = 0.3f * alpha), style = androidx.compose.ui.graphics.drawscope.Stroke(1.6f * d))
            drawPath(fita, Brush.horizontalGradient(listOf(Color(0xFFA81E2E), Color(0xFFE0455A), Color(0xFFA81E2E)), startX = fx, endX = fx + fw), alpha = alpha)
            drawRect(Color.White.copy(alpha = 0.25f * alpha), Offset(fx + fw * 0.3f, topo), Size(0.8f * d, fim - topo - 4 * d))
        }
    }
    if (inclinado) rotate(-8f, Offset(x, base)) { desenhar() } else desenhar()
}

/** Veios de madeira (linhas onduladas bem sutis). */
fun DrawScope.veios(x: Float, y: Float, w: Float, h: Float, horizontal: Boolean, semente: Int, d: Float) {
    var s = semente.toLong() * 31 + 7
    fun r(): Float { s = s * 16807 % 2147483647; return (s / 2147483647.0).toFloat() }
    val n = if (horizontal) (h / (3.2f * d)).toInt().coerceAtLeast(2) else (w / (7 * d)).toInt().coerceAtLeast(3)
    repeat(n) { i ->
        val path = androidx.compose.ui.graphics.Path()
        val amp = (0.6f + r() * 1.6f) * d; val freq = 0.004f + r() * 0.01f; val fase = r() * 6.28f
        if (horizontal) {
            val yy = y + (i + 0.5f) * h / n
            path.moveTo(x, yy); var xx = x
            while (xx <= x + w) { path.lineTo(xx, yy + kotlin.math.sin(xx * freq / d + fase) * amp); xx += 6 * d }
        } else {
            val xx0 = x + (i + 0.5f) * w / n
            path.moveTo(xx0, y); var yy = y
            while (yy <= y + h) { path.lineTo(xx0 + kotlin.math.sin(yy * freq / d + fase) * amp * 1.6f, yy); yy += 6 * d }
        }
        drawPath(path, Color.Black.copy(alpha = 0.06f + r() * 0.06f), style = androidx.compose.ui.graphics.drawscope.Stroke(0.7f * d))
    }
}

/** Prateleira com tampo iluminado, frente com veios e sombra embaixo. */
fun DrawScope.tabua(x: Float, y: Float, w: Float, madeira: Color, sombra: Color, d: Float, semente: Int) {
    // sombra dos livros encostando na prateleira (oclusão)
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.28f)), startY = y - 12 * d, endY = y), Offset(x, y - 12 * d), Size(w, 12 * d))
    // tampo (luz de cima)
    drawRect(androidx.compose.ui.graphics.lerp(madeira, Color.White, 0.22f), Offset(x, y), Size(w, 3 * d))
    // frente
    drawRect(Brush.verticalGradient(listOf(madeira, androidx.compose.ui.graphics.lerp(madeira, Color.Black, 0.25f)), startY = y + 3 * d, endY = y + 13 * d), Offset(x, y + 3 * d), Size(w, 10 * d))
    veios(x, y + 3 * d, w, 10 * d, true, semente, d)
    drawLine(Color.White.copy(alpha = 0.25f), Offset(x, y + 3 * d), Offset(x + w, y + 3 * d), 0.8f * d)
    // sombra projetada no fundo
    drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent), startY = y + 13 * d, endY = y + 30 * d), Offset(x + 2 * d, y + 13 * d), Size(w - 4 * d, 17 * d))
    drawRect(sombra.copy(alpha = 0.5f), Offset(x + 6 * d, y + 13 * d), Size(w - 12 * d, 2 * d))
}

private fun DrawScope.planta(x: Float, base: Float, d: Float, semente: Int) {
    // vaso de barro com volume
    val vaso = androidx.compose.ui.graphics.Path().apply {
        moveTo(x + 2 * d, base - 22 * d); lineTo(x + 24 * d, base - 22 * d); lineTo(x + 21 * d, base); lineTo(x + 5 * d, base); close()
    }
    drawOval(Color.Black.copy(alpha = 0.3f), Offset(x, base - 2.5f * d), Size(26 * d, 5 * d))
    drawPath(vaso, Brush.horizontalGradient(listOf(Color(0xFFA8503A), Color(0xFFE07A5F), Color(0xFFF09A80), Color(0xFFB85C44)), startX = x, endX = x + 26 * d))
    drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFFB85C44), Color(0xFFF2A088), Color(0xFFB85C44)), startX = x, endX = x + 28 * d),
        Offset(x - 1 * d, base - 25 * d), Size(28 * d, 5 * d), CornerRadius(1.5f * d))
    drawOval(Color(0xFF3E2A1C), Offset(x + 1 * d, base - 25 * d), Size(24 * d, 3 * d))
    val cx = x + 13 * d
    fun folha(ang: Float, comp: Float, larg: Float, c1: Color, c2: Color) = rotate(ang, Offset(cx, base - 24 * d)) {
        drawOval(Brush.horizontalGradient(listOf(c1, c2), startX = cx - larg / 2, endX = cx + larg / 2), Offset(cx - larg / 2, base - 24 * d - comp), Size(larg, comp))
        drawLine(Color.Black.copy(alpha = 0.18f), Offset(cx, base - 24 * d - comp * 0.95f), Offset(cx, base - 25 * d), 0.8f * d)
    }
    val v1 = Color(0xFF7EF0BE); val v2 = Color(0xFF2F9E67); val v3 = Color(0xFF1F7A50)
    if (semente % 2 == 0) {
        listOf(-38f to 36f, -14f to 44f, 12f to 42f, 36f to 34f).forEachIndexed { i, (a, c) -> folha(a, c * d, 11 * d, if (i % 2 == 0) v1 else v2, v3) }
    } else {
        folha(0f, 40 * d, 10 * d, v1, v3); folha(-30f, 26 * d, 8 * d, v2, v3); folha(28f, 30 * d, 8 * d, v1, v2)
    }
}

/** Acabamento de capa: dobradiça, fios de tecido, brilho e moldura dourada. */
@Composable
fun TexturaCapa(modifier: Modifier, moldura: Boolean = true) {
    Canvas(modifier) {
        val d = density; val w = size.width; val h = size.height
        var y = 0f
        while (y < h) { drawLine(Color.White.copy(alpha = 0.05f), Offset(0f, y), Offset(w, y), 0.5f * d); y += 2.5f * d }
        var x = 0f
        while (x < w) { drawLine(Color.Black.copy(alpha = 0.04f), Offset(x, 0f), Offset(x, h), 0.5f * d); x += 2.5f * d }
        // dobradiça da capa (lado esquerdo)
        drawRect(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent), startX = 0f, endX = w * 0.12f), Offset.Zero, Size(w * 0.12f, h))
        drawLine(Color.White.copy(alpha = 0.18f), Offset(w * 0.09f, 0f), Offset(w * 0.09f, h), 0.8f * d)
        // brilho
        drawRect(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent), start = Offset.Zero, end = Offset(w * 0.7f, h * 0.6f)), Offset.Zero, size)
        if (moldura) drawRoundRect(Brush.linearGradient(listOf(Color(0xFFFFE3A0), Color(0xFFB8862E))), Offset(w * 0.17f, h * 0.06f), Size(w * 0.76f, h * 0.88f), CornerRadius(2 * d),
            alpha = 0.55f, style = androidx.compose.ui.graphics.drawscope.Stroke(0.9f * d))
    }
}
