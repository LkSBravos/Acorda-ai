package br.lucas.acordaai

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.min

/** Pino de localização desenhado com a ponta em (x, y). */
fun DrawScope.pino(x: Float, y: Float, r: Float, cor: Color = Sol, miolo: Color = Noite) {
    val p = Path().apply {
        moveTo(x, y)
        cubicTo(x - r * 0.9f, y - r * 1.1f, x - r, y - r * 1.5f, x - r, y - r * 1.9f)
        cubicTo(x - r, y - r * 2.5f, x - r * 0.55f, y - r * 2.9f, x, y - r * 2.9f)
        cubicTo(x + r * 0.55f, y - r * 2.9f, x + r, y - r * 2.5f, x + r, y - r * 1.9f)
        cubicTo(x + r, y - r * 1.5f, x + r * 0.9f, y - r * 1.1f, x, y)
        close()
    }
    drawPath(p, cor)
    drawCircle(miolo, r * 0.42f, Offset(x, y - r * 1.95f))
}

private fun DrawScope.estrelas(qtd: Int, alturaMax: Float, semente: Int = 7) {
    var s = semente.toLong()
    fun r(): Float { s = s * 16807 % 2147483647; return (s / 2147483647.0).toFloat() }
    repeat(qtd) {
        drawCircle(Color.White.copy(alpha = 0.25f + r() * 0.6f), 1f + r() * 2.2f, Offset(r() * size.width, r() * alturaMax))
    }
}

/** Cabeçalho da aba Viagem: céu do horário atual, morros e uma estrada pontilhada até o destino. */
@Composable
fun IlustracaoNoite(modifier: Modifier) {
    val ceu = LocalCeu.current
    val t = rememberInfiniteTransition(label = "noite")
    val avanco by t.animateFloat(0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart), label = "a")
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(ceu.topo, Color.White, 0.08f), ceu.base)),
            cornerRadius = CornerRadius(px(28f), px(28f))
        )
        if (ceu.estrelas > 0.05f) {
            var s = 7L
            fun r(): Float { s = s * 16807 % 2147483647; return (s / 2147483647.0).toFloat() }
            repeat(26) {
                drawCircle(Color.White.copy(alpha = (0.25f + r() * 0.6f) * ceu.estrelas), 1f + r() * 2.2f, Offset(r() * w, r() * h * 0.55f))
            }
        }
        val sol = ceu.sol
        if (sol != null && !ceu.chuva) {
            // sol fazendo um arco no céu; fica alaranjado nas pontas do dia
            val x = w * (0.12f + 0.76f * sol)
            val y = h * (0.62f - 0.42f * kotlin.math.sin(Math.PI * sol).toFloat())
            val quente = (kotlin.math.abs(sol - 0.5f) * 2f).coerceIn(0f, 1f)
            val cor = androidx.compose.ui.graphics.lerp(Color(0xFFFFF3C4), Color(0xFFFF9A52), quente)
            drawCircle(cor.copy(alpha = 0.18f), h * 0.2f, Offset(x, y))
            drawCircle(cor, h * 0.11f, Offset(x, y))
        } else if (sol == null) {
            drawCircle(Color(0xFFFFF1CC), h * 0.13f, Offset(w * 0.82f, h * 0.24f))
            drawCircle(ceu.topo, h * 0.12f, Offset(w * 0.85f, h * 0.20f))
        }
        if (ceu.chuva) {
            // nuvens
            val nuvem = Color(0xFF8E9BB8).copy(alpha = 0.9f)
            listOf(0.25f to 0.22f, 0.7f to 0.16f).forEach { (cx, cy) ->
                val c = Offset(w * cx, h * cy)
                drawCircle(nuvem, h * 0.1f, Offset(c.x - h * 0.12f, c.y + h * 0.03f))
                drawCircle(nuvem, h * 0.14f, c)
                drawCircle(nuvem, h * 0.1f, Offset(c.x + h * 0.13f, c.y + h * 0.04f))
            }
        }
        // morros
        val m1 = Path().apply {
            moveTo(0f, h * 0.70f)
            cubicTo(w * 0.25f, h * 0.48f, w * 0.45f, h * 0.62f, w * 0.65f, h * 0.55f)
            cubicTo(w * 0.80f, h * 0.50f, w * 0.92f, h * 0.58f, w, h * 0.54f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(m1, androidx.compose.ui.graphics.lerp(ceu.base, Color(0xFF0B1026), 0.35f))
        val m2 = Path().apply {
            moveTo(0f, h * 0.82f)
            cubicTo(w * 0.3f, h * 0.68f, w * 0.6f, h * 0.80f, w, h * 0.70f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(m2, androidx.compose.ui.graphics.lerp(ceu.base, Color(0xFF0B1026), 0.6f))
        // estrada até o destino
        val estrada = Path().apply {
            moveTo(w * 0.06f, h * 0.95f)
            cubicTo(w * 0.35f, h * 0.70f, w * 0.45f, h * 0.98f, w * 0.72f, h * 0.70f)
        }
        drawPath(estrada, Color.White.copy(alpha = 0.18f), style = Stroke(px(6f), cap = StrokeCap.Round))
        drawPath(
            estrada, Sol.copy(alpha = 0.9f),
            style = Stroke(px(2.5f), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 12f), -avanco * 22f))
        )
        val pm = PathMeasure().apply { setPath(estrada, false) }
        val pos = pm.getPosition(pm.length * (0.15f + 0.7f * avanco))
        drawCircle(Sol.copy(alpha = 0.25f), px(11f), pos)
        drawCircle(Color.White, px(5f), pos)
        pino(w * 0.72f, h * 0.70f, px(11f))
    }
}

/** Rota da viagem em andamento: origem, destino e você no meio, conforme o progresso. */
@Composable
fun IlustracaoRota(progresso: Float, modifier: Modifier, alarme: Boolean) {
    val t = rememberInfiniteTransition(label = "rota")
    val pulso by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart), label = "p")
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val rota = Path().apply {
            moveTo(w * 0.08f, h * 0.78f)
            cubicTo(w * 0.32f, h * 0.10f, w * 0.62f, h * 1.05f, w * 0.90f, h * 0.36f)
        }
        val pm = PathMeasure().apply { setPath(rota, false) }
        val total = pm.length
        val feito = Path()
        pm.getSegment(0f, total * progresso.coerceIn(0f, 1f), feito, true)
        drawPath(rota, Color.White.copy(alpha = 0.14f), style = Stroke(px(8f), cap = StrokeCap.Round))
        drawPath(rota, Color.White.copy(alpha = 0.35f), style = Stroke(px(2f), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 10f))))
        drawPath(feito, Brush.horizontalGradient(listOf(Sol.copy(alpha = 0.5f), Sol)), style = Stroke(px(8f), cap = StrokeCap.Round))
        // origem
        drawCircle(Color.White, px(6f), pm.getPosition(0f))
        drawCircle(Cartao, px(3f), pm.getPosition(0f))
        // destino
        val fim = pm.getPosition(total)
        if (alarme) drawCircle(Sol.copy(alpha = (1 - pulso) * 0.6f), px(10f) + pulso * px(26f), Offset(fim.x, fim.y - px(20f)))
        pino(fim.x, fim.y, px(12f))
        // você
        val eu = pm.getPosition(total * progresso.coerceIn(0f, 1f))
        drawCircle(Sol.copy(alpha = (1 - pulso) * 0.45f), px(8f) + pulso * px(16f), eu)
        drawCircle(Color.White, px(9f), eu)
        drawCircle(Sol, px(6f), eu)
    }
}

/** Despertador minimalista com ondas de som (aba Alarme). */
@Composable
fun IlustracaoDespertador(modifier: Modifier, fone: Boolean) {
    val t = rememberInfiniteTransition(label = "desp")
    val onda by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart), label = "o")
    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height * 0.55f)
        val r = min(size.width, size.height) * 0.27f
        for (i in 0..1) {
            val f = (onda + i * 0.5f) % 1f
            drawCircle(Sol.copy(alpha = (1 - f) * 0.35f), r + f * r * 0.9f, c, style = Stroke(px(2f)))
        }
        if (fone) {
            // arco do fone
            drawArc(Color.White, 200f, 140f, false, Offset(c.x - r * 1.15f, c.y - r * 1.25f), Size(r * 2.3f, r * 2.3f), style = Stroke(px(5f), cap = StrokeCap.Round))
            drawRoundRect(Sol, Offset(c.x - r * 1.3f, c.y - r * 0.3f), Size(r * 0.45f, r * 0.8f), CornerRadius(px(8f), px(8f)))
            drawRoundRect(Sol, Offset(c.x + r * 0.85f, c.y - r * 0.3f), Size(r * 0.45f, r * 0.8f), CornerRadius(px(8f), px(8f)))
            drawCircle(Color.White, r * 0.42f, c)
            drawCircle(Noite, r * 0.12f, c)
        } else {
            // sininhos
            drawCircle(Sol, r * 0.28f, Offset(c.x - r * 0.72f, c.y - r * 0.86f))
            drawCircle(Sol, r * 0.28f, Offset(c.x + r * 0.72f, c.y - r * 0.86f))
            drawCircle(Color.White, r, c)
            drawCircle(Noite, r * 0.84f, c)
            drawLine(Sol, c, Offset(c.x, c.y - r * 0.58f), px(4f), StrokeCap.Round)
            drawLine(Color.White, c, Offset(c.x + r * 0.42f, c.y + r * 0.18f), px(4f), StrokeCap.Round)
            drawCircle(Sol, px(5f), c)
        }
    }
}

private fun DrawScope.px(v: Float): Float = v * density
