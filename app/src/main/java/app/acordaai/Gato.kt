package app.acordaai

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.PI
import kotlin.math.sin

data class Pelagem(
    val id: String, val nome: String, val b: Color, val e: Color, val c: Color,
    val listras: Boolean = false, val peito: Color? = null, val pontas: Color? = null, val manchas: List<Color>? = null
)

val PELAGENS = listOf(
    Pelagem("laranja", "Laranjinha", Color(0xFFF2A057), Color(0xFFC46A2A), Color(0xFFFFD7A6), listras = true),
    Pelagem("cinza", "Cinza rajado", Color(0xFF9AA3AE), Color(0xFF5B636E), Color(0xFFD3D9E0), listras = true),
    Pelagem("preto", "Pretinho", Color(0xFF33323B), Color(0xFF18171D), Color(0xFF55545F)),
    Pelagem("branco", "Branquinho", Color(0xFFF3EFE8), Color(0xFFCDC4B8), Color(0xFFFFFFFF)),
    Pelagem("frajola", "Frajola", Color(0xFF2E2D35), Color(0xFF16151A), Color(0xFF4D4C56), peito = Color(0xFFF6F3EE)),
    Pelagem("siames", "Siamês", Color(0xFFEADBC4), Color(0xFFC9B394), Color(0xFFFBF3E6), pontas = Color(0xFF5A4033)),
    Pelagem("tricolor", "Tricolor", Color(0xFFF6F2EA), Color(0xFFD3C9BB), Color(0xFFFFFFFF), manchas = listOf(Color(0xFFE08A3C), Color(0xFF2F2B30)))
)
val ROUPAS_GATO = listOf(
    "nada" to "Sem roupa", "lacinho" to "Lacinho", "gravata" to "Gravatinha", "cachecol" to "Cachecol", "bandana" to "Bandana",
    "natal" to "Gorro de Natal", "festa" to "Chapéu de festa", "coroa" to "Coroa", "bruxa" to "Chapéu de bruxa",
    "oculos" to "Óculos escuros", "torcedor" to "Camisa canarinho"
)
val GATO_GRATIS = setOf("laranja", "nada")

private fun oval(cx: Float, cy: Float, rx: Float, ry: Float) = Offset(cx - rx, cy - ry) to Size(rx * 2, ry * 2)
private fun DrawScope.ovalCheio(cx: Float, cy: Float, rx: Float, ry: Float, cor: Color, graus: Float = 0f) =
    rotate(graus, Offset(cx, cy)) { val (o, s) = oval(cx, cy, rx, ry); drawOval(cor, o, s) }
private fun DrawScope.ovalBrush(cx: Float, cy: Float, rx: Float, ry: Float, b: Brush) { val (o, s) = oval(cx, cy, rx, ry); drawOval(b, o, s) }
private fun graus(rad: Double) = (rad * 180 / PI).toFloat()

private fun corpoGato(bx: Float, bw: Float, topo: Float, base: Float, d: Float) = Path().apply {
    moveTo(bx, base - 4 * d)
    cubicTo(bx - 3 * d, topo + 8 * d, bx + bw * 0.18f, topo - 2 * d, bx + bw * 0.5f, topo)
    cubicTo(bx + bw * 0.85f, topo + 1 * d, bx + bw + 4 * d, topo + 10 * d, bx + bw + 2 * d, base - 4 * d)
    close()
}

/** Gato dormindo enroladinho. [x]/[base] = canto esquerdo e chão; [w] ≈ 76dp. */
fun DrawScope.gatoReal(x: Float, base: Float, w: Float, d: Float, t: Float, pelId: String, roupa: String) {
    val P = PELAGENS.firstOrNull { it.id == pelId } ?: PELAGENS[0]
    val resp = 1f + 0.035f * sin(t * 2.6f)
    val bx = x + 6 * d; val bw = w - 24 * d; val topo = base - 27 * d * resp
    val hx = x + w - 17 * d; val hy = base - 13 * d
    val corPonta = P.pontas ?: P.e
    // sombra
    ovalCheio(x + w / 2, base - 1 * d, w / 2 - 2 * d, 4 * d, Color.Black.copy(alpha = 0.32f))
    // cauda
    val cauda = Path().apply {
        moveTo(bx + 4 * d, base - 8 * d)
        cubicTo(bx - 6 * d, base - 4 * d, bx - 2 * d, base + 1 * d, bx + 14 * d, base - 1.5f * d)
        cubicTo(bx + 30 * d, base - 3 * d, bx + 40 * d, base - 2 * d, hx - 12 * d, base - 3 * d)
    }
    drawPath(cauda, P.e, style = Stroke(7.5f * d, cap = StrokeCap.Round))
    drawPath(cauda, P.b, style = Stroke(5.5f * d, cap = StrokeCap.Round))
    if (P.listras) for (k in 0 until 4) {
        val u = 0.25f + k * 0.17f; val r = 3 * d; val cx = bx + 6 * d + u * 44 * d
        drawArc(P.e, graus(0.6), graus(1.9), false, Offset(cx - r, base - 2.5f * d - r), Size(2 * r, 2 * r), style = Stroke(1.3f * d))
    }
    drawCircle(corPonta, 2.8f * d, Offset(hx - 12 * d, base - 3 * d))
    // corpo
    val corpo = corpoGato(bx, bw, topo, base, d)
    drawPath(corpo, Brush.verticalGradient(0f to P.c, 0.35f to P.b, 1f to P.e, startY = topo, endY = base))
    clipPath(corpo) {
        P.manchas?.let { m ->
            ovalCheio(bx + bw * 0.3f, topo + 7 * d, 11 * d, 8 * d, m[0], graus(-0.3))
            ovalCheio(bx + bw * 0.68f, topo + 5 * d, 9 * d, 7 * d, m[1], graus(0.4))
        }
        if (P.listras) for (k in 0 until 6) {
            val xx = bx + 6 * d + k * (bw - 8 * d) / 6
            val l = Path().apply { moveTo(xx - 2 * d, topo - 1 * d); quadraticBezierTo(xx + 3 * d, topo + 9 * d, xx - 1 * d, topo + 16 * d) }
            drawPath(l, P.e.copy(alpha = 0.55f), style = Stroke(2.2f * d, cap = StrokeCap.Round))
        }
        for (k in 0 until 26) {
            val xx = bx + 2 * d + ((k * 37) % 100) / 100f * bw; val yy = topo + 3 * d + ((k * 53) % 100) / 100f * 20 * d
            drawLine(if (k % 2 == 1) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.1f), Offset(xx, yy), Offset(xx + 1.5f * d, yy + 2.5f * d), 0.6f * d)
        }
        ovalCheio(bx + 9 * d, base - 9 * d, 9 * d, 8 * d, Color.Black.copy(alpha = 0.08f), graus(-0.2))
        rotate(graus(-0.2), Offset(bx + 8 * d, base - 10 * d)) {
            drawArc(Color.Black.copy(alpha = 0.18f), 198f, 144f, false, Offset(bx, base - 17 * d), Size(16 * d, 14 * d), style = Stroke(1 * d))
        }
    }
    P.peito?.let { ovalCheio(hx - 9 * d, base - 6 * d, 7 * d, 6 * d, it) }
    // patinhas
    val pata = P.pontas ?: P.peito ?: P.c
    listOf(hx - 15 * d to base - 3.2f * d, hx - 8 * d to base - 2.8f * d).forEach { (px, py) ->
        ovalCheio(px, py, 4.4f * d, 2.9f * d, pata)
        val (o, s) = oval(px, py, 4.4f * d, 2.9f * d); drawOval(Color.Black.copy(alpha = 0.2f), o, s, style = Stroke(0.6f * d))
    }
    roupaCorpo(roupa, bx, bw, topo, base, d)
    // orelhas
    listOf(-1f, 1f).forEach { sx ->
        val o = Path().apply {
            moveTo(hx + sx * 3 * d, hy - 8 * d); quadraticBezierTo(hx + sx * 8 * d, hy - 19 * d, hx + sx * 10.5f * d, hy - 17 * d)
            quadraticBezierTo(hx + sx * 12 * d, hy - 9 * d, hx + sx * 11 * d, hy - 4 * d); close()
        }
        drawPath(o, P.pontas ?: P.b); drawPath(o, Color.Black.copy(alpha = 0.18f), style = Stroke(0.6f * d))
        val dentro = Path().apply {
            moveTo(hx + sx * 5 * d, hy - 8 * d); quadraticBezierTo(hx + sx * 8.5f * d, hy - 15.5f * d, hx + sx * 9.8f * d, hy - 14 * d)
            lineTo(hx + sx * 9.8f * d, hy - 7 * d); close()
        }
        drawPath(dentro, Color(0xFFF2A7B0))
    }
    // cabeça
    ovalBrush(hx, hy, 12.5f * d, 10.5f * d, Brush.radialGradient(0f to P.c, 0.55f to P.b, 1f to P.e, center = Offset(hx - 3 * d, hy - 5 * d), radius = 14 * d))
    listOf(-1f, 1f).forEach { sx ->
        drawPath(Path().apply { moveTo(hx + sx * 9 * d, hy + 1 * d); lineTo(hx + sx * 13.5f * d, hy + 4 * d); lineTo(hx + sx * 9.5f * d, hy + 5.5f * d); close() }, P.b)
    }
    val cabeca = Path().apply { val (o, s) = oval(hx, hy, 12.5f * d, 10.5f * d); addOval(androidx.compose.ui.geometry.Rect(o, s)) }
    P.manchas?.let { m -> clipPath(cabeca) { ovalCheio(hx - 7 * d, hy - 6 * d, 7 * d, 6 * d, m[0]); ovalCheio(hx + 8 * d, hy - 7 * d, 6 * d, 5 * d, m[1]) } }
    P.pontas?.let { ovalCheio(hx, hy + 2.5f * d, 7.5f * d, 6.5f * d, it.copy(alpha = 0.75f)) }
    P.peito?.let { ovalCheio(hx, hy + 4 * d, 6 * d, 4.8f * d, it) }
    if (P.listras) listOf(floatArrayOf(-3f, -9.5f, -2f, -5f), floatArrayOf(0f, -10.3f, 0f, -5.5f), floatArrayOf(3f, -9.5f, 2f, -5f)).forEach { a ->
        drawLine(P.e, Offset(hx + a[0] * d, hy + a[1] * d), Offset(hx + a[2] * d, hy + a[3] * d), 1.2f * d, StrokeCap.Round)
    }
    // olhos fechados
    val escuro = P.id == "preto" || P.id == "frajola"
    val traco = if (escuro) Color(0xFFC9C2D8) else Color(0xFF3A2A22)
    listOf(-5f, 5f).forEach { ex ->
        val r = 2.6f * d
        drawArc(traco, graus(0.25), graus(PI - 0.5), false, Offset(hx + ex * d - r, hy - 0.5f * d - r), Size(2 * r, 2 * r), style = Stroke(1.2f * d, cap = StrokeCap.Round))
        val s = if (ex > 0) 1 else -1
        drawLine(traco, Offset(hx + ex * d + s * 2.4f * d, hy + 0.6f * d), Offset(hx + ex * d + s * 3.6f * d, hy + 0.2f * d), 1.2f * d, StrokeCap.Round)
    }
    // nariz e boca
    drawPath(Path().apply { moveTo(hx - 1.6f * d, hy + 3 * d); lineTo(hx + 1.6f * d, hy + 3 * d); lineTo(hx, hy + 4.6f * d); close() }, Color(0xFFE9849A))
    listOf(-1.2f, 1.2f).forEach { mx ->
        val r = 1.2f * d
        drawArc(traco, 0f, 180f, false, Offset(hx + mx * d - r, hy + 5 * d - r), Size(2 * r, 2 * r), style = Stroke(0.7f * d))
    }
    // bigodes
    listOf(-1f, 1f).forEach { sx ->
        listOf(-0.6f to 0f, 0f to 1.6f, 0.6f to 3f).forEach { (inc, dy) ->
            val b = Path().apply {
                moveTo(hx + sx * 4.5f * d, hy + (4 + dy * 0.5f) * d)
                quadraticBezierTo(hx + sx * 11 * d, hy + (3 + dy + inc) * d, hx + sx * 16 * d, hy + (3 + dy * 1.4f + inc * 2) * d)
            }
            drawPath(b, Color.White.copy(alpha = 0.75f), style = Stroke(0.55f * d))
        }
    }
    roupaPescoco(roupa, hx, hy, d)
    roupaCabeca(roupa, hx, hy, d)
    // zzz
    val z = (t * 0.5f) % 1f
    val pz = android.graphics.Paint().apply { color = android.graphics.Color.argb((190 * (1 - z)).toInt(), 255, 255, 255); textSize = (7 + z * 4) * d; isFakeBoldText = true; isAntiAlias = true }
    drawContext.canvas.nativeCanvas.drawText("z", hx + (10 + z * 6) * d, hy - (14 + z * 10) * d, pz)
}

private fun DrawScope.roupaCorpo(r: String, bx: Float, bw: Float, topo: Float, base: Float, d: Float) {
    if (r != "torcedor") return
    clipPath(corpoGato(bx, bw, topo, base, d)) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFFFFE066), Color(0xFFE8B400)), startY = topo, endY = base), Offset(bx + bw * 0.12f, topo - 5 * d), Size(bw, 40 * d))
        drawRect(Color(0xFF1F9E55), Offset(bx + bw * 0.12f, topo - 5 * d), Size(3.5f * d, 40 * d))
        drawRect(Color(0xFF1F9E55), Offset(bx + bw - 4 * d, topo - 5 * d), Size(6 * d, 40 * d))
    }
    val p = android.graphics.Paint().apply { color = android.graphics.Color.rgb(31, 95, 191); textSize = 9 * d; isFakeBoldText = true; isAntiAlias = true }
    drawContext.canvas.nativeCanvas.drawText("10", bx + bw * 0.45f, base - 10 * d, p)
}

private fun DrawScope.laco(cx: Float, cy: Float, d: Float, cor: Color, meio: Color, aba: Float = 6f) {
    drawPath(Path().apply { moveTo(cx, cy); lineTo(cx - aba * d, cy - 4 * d); lineTo(cx - aba * d, cy + 4 * d); close() }, cor)
    drawPath(Path().apply { moveTo(cx, cy); lineTo(cx + aba * d, cy - 4 * d); lineTo(cx + aba * d, cy + 4 * d); close() }, cor)
    drawCircle(meio, 1.9f * d, Offset(cx, cy))
}

private fun DrawScope.roupaPescoco(r: String, hx: Float, hy: Float, d: Float) {
    when (r) {
        "gravata" -> laco(hx - 2 * d, hy + 10 * d, d, Color(0xFFD7263D), Color(0xFFA3172B), 6.5f)
        "cachecol" -> {
            val faixa = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(hx - 12 * d, hy + 6.5f * d, hx + 10 * d, hy + 12.5f * d, CornerRadius(3 * d))) }
            clipPath(faixa) { for (k in 0 until 8) drawRect(if (k % 2 == 1) Color(0xFF2F6FD6) else Color(0xFFFFD23F), Offset(hx - 12 * d + k * 3 * d, hy + 6 * d), Size(3 * d, 8 * d)) }
            translate(hx - 9 * d, hy + 10 * d) {
                rotate(graus(0.35), Offset.Zero) { for (k in 0 until 4) drawRect(if (k % 2 == 1) Color(0xFF2F6FD6) else Color(0xFFFFD23F), Offset(-2.6f * d, k * 3 * d), Size(5.2f * d, 3 * d)) }
            }
        }
        "bandana" -> {
            drawPath(Path().apply { moveTo(hx - 10 * d, hy + 6 * d); quadraticBezierTo(hx, hy + 9 * d, hx + 8 * d, hy + 6 * d); lineTo(hx - 2 * d, hy + 15 * d); close() }, Color(0xFF2F6FD6))
            listOf(-4f to 8.5f, 2f to 8.5f, -1f to 11.5f).forEach { (a, b) -> drawCircle(Color.White, 0.9f * d, Offset(hx + a * d, hy + b * d)) }
        }
    }
}

private fun DrawScope.roupaCabeca(r: String, hx: Float, hy: Float, d: Float) {
    when (r) {
        "lacinho" -> laco(hx - 8 * d, hy - 12 * d, d, Color(0xFFFF6FA8), Color(0xFFE0457F))
        "natal" -> {
            drawPath(Path().apply { moveTo(hx - 11 * d, hy - 8 * d); quadraticBezierTo(hx - 2 * d, hy - 30 * d, hx + 14 * d, hy - 22 * d); lineTo(hx + 11 * d, hy - 8 * d); close() }, Color(0xFFD7263D))
            drawRoundRect(Color.White, Offset(hx - 13 * d, hy - 11 * d), Size(26 * d, 5 * d), CornerRadius(2.5f * d))
            drawCircle(Color.White, 3.2f * d, Offset(hx + 14 * d, hy - 22 * d))
        }
        "festa" -> translate(hx + 2 * d, hy - 9 * d) {
            rotate(graus(0.25), Offset.Zero) {
                val cone = Path().apply { moveTo(-7 * d, 0f); lineTo(7 * d, 0f); lineTo(0f, -20 * d); close() }
                drawPath(cone, Color(0xFF7C8CFF))
                clipPath(cone) { drawRect(Color(0xFFFFD23F), Offset(-8 * d, -6 * d), Size(16 * d, 3 * d)); drawRect(Color(0xFFFF6FA8), Offset(-8 * d, -13 * d), Size(16 * d, 3 * d)) }
                drawCircle(Color(0xFFFFD23F), 2.6f * d, Offset(0f, -20 * d))
            }
        }
        "coroa" -> {
            val y0 = hy - 10 * d
            val c = Path().apply {
                moveTo(hx - 8 * d, y0); lineTo(hx - 9 * d, y0 - 9 * d); lineTo(hx - 4 * d, y0 - 4 * d); lineTo(hx, y0 - 11 * d)
                lineTo(hx + 4 * d, y0 - 4 * d); lineTo(hx + 9 * d, y0 - 9 * d); lineTo(hx + 8 * d, y0); close()
            }
            drawPath(c, Brush.horizontalGradient(listOf(Color(0xFFC8922E), Color(0xFFFFE08A), Color(0xFFC8922E)), startX = hx - 9 * d, endX = hx + 9 * d))
            listOf(Triple(-9f, -9f, Color(0xFFEF5D7A)), Triple(0f, -11f, Color(0xFF5EE6A8)), Triple(9f, -9f, Color(0xFF7C8CFF))).forEach { (a, b, cor) ->
                drawCircle(cor, 1.5f * d, Offset(hx + a * d, y0 + b * d))
            }
        }
        "bruxa" -> {
            ovalCheio(hx, hy - 9 * d, 15 * d, 3.2f * d, Color(0xFF2A1F3D))
            drawPath(Path().apply { moveTo(hx - 8 * d, hy - 10 * d); quadraticBezierTo(hx - 2 * d, hy - 22 * d, hx + 6 * d, hy - 30 * d); quadraticBezierTo(hx + 4 * d, hy - 20 * d, hx + 8 * d, hy - 10 * d); close() }, Color(0xFF3B2A57))
            drawRect(Color(0xFFFF8C42), Offset(hx - 7.5f * d, hy - 13 * d), Size(15 * d, 2.6f * d))
        }
        "oculos" -> {
            listOf(-5f, 5f).forEach { ex -> ovalCheio(hx + ex * d, hy - 0.5f * d, 4.2f * d, 3.4f * d, Color(0xEB14141E)) }
            drawLine(Color(0xFF111111), Offset(hx - 1 * d, hy - 1 * d), Offset(hx + 1 * d, hy - 1 * d), 1 * d)
            listOf(-6f, 4f).forEach { ex -> drawCircle(Color.White.copy(alpha = 0.5f), 1 * d, Offset(hx + ex * d, hy - 2 * d)) }
        }
    }
}
