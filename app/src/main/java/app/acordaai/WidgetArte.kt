package app.acordaai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Desenha as cenas do widget (trem em viagem e pôr do sol) em bitmaps. Unidades em dp. */
object WidgetArte {
    private var fonte: Typeface? = null
    private fun fonte(ctx: Context) = fonte ?: (try { ResourcesCompat.getFont(ctx, R.font.libre_baskerville) } catch (_: Exception) { null } ?: Typeface.SERIF).also { fonte = it }

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private fun cor(h: Long) = h.toInt()
    private fun Canvas.retang(x: Float, y: Float, w: Float, h: Float, c: Int) { p.shader = null; p.style = Paint.Style.FILL; p.color = c; drawRect(x, y, x + w, y + h, p) }
    private fun Canvas.arred(x: Float, y: Float, w: Float, h: Float, r: Float, c: Int) { p.shader = null; p.style = Paint.Style.FILL; p.color = c; drawRoundRect(RectF(x, y, x + w, y + h), r, r, p) }
    private fun Canvas.arredS(x: Float, y: Float, w: Float, h: Float, r: Float, s: Shader) { p.shader = s; p.style = Paint.Style.FILL; drawRoundRect(RectF(x, y, x + w, y + h), r, r, p); p.shader = null }
    private fun Canvas.bola(x: Float, y: Float, r: Float, c: Int) { p.shader = null; p.style = Paint.Style.FILL; p.color = c; drawCircle(x, y, r, p) }
    private fun vert(y0: Float, y1: Float, vararg c: Pair<Float, Long>) = LinearGradient(0f, y0, 0f, y1, c.map { cor(it.second) }.toIntArray(), c.map { it.first }.toFloatArray(), Shader.TileMode.CLAMP)

    private fun Canvas.ceu(w: Float, h: Float, vararg c: Pair<Float, Long>) { p.shader = vert(0f, h, *c); drawRect(0f, 0f, w, h, p); p.shader = null }
    private fun Canvas.morros(w: Float, base: Float, alt: Float, c: Int, fase: Float, freq: Float) {
        val path = Path().apply {
            moveTo(0f, base); var x = 0f
            while (x <= w + 10) { lineTo(x, base - alt - sin((x + fase) / freq) * alt * 0.5f - sin((x + fase) / (freq * 0.37f) + 1) * alt * 0.2f); x += 8f }
            lineTo(w, base + 300); lineTo(0f, base + 300); close()
        }
        p.shader = null; p.color = c; p.style = Paint.Style.FILL; drawPath(path, p)
    }
    private fun Canvas.roda(x: Float, y: Float, r: Float, a: Float, c: Int) {
        bola(x, y, r, cor(0xFF18142A))
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.3f; p.color = c; drawCircle(x, y, r - 1, p)
        for (k in 0 until 6) { val q = a + k * PI.toFloat() / 3; drawLine(x, y, x + cos(q) * (r - 1), y + sin(q) * (r - 1), p) }
        p.style = Paint.Style.FILL
    }
    private fun Canvas.texto(ctx: Context, t: String, x: Float, y: Float, tam: Float, c: Int, centro: Boolean = false, maxW: Float = 9999f) {
        p.shader = null; p.style = Paint.Style.FILL; p.typeface = fonte(ctx); p.textSize = tam; p.color = c
        p.textAlign = if (centro) Paint.Align.CENTER else Paint.Align.LEFT
        p.setShadowLayer(3f, 0f, 1f, 0x66000000)
        var s = t; while (p.measureText(s) > maxW && s.length > 3) s = s.dropLast(2) + "…"
        drawText(s, x, y, p)
        p.clearShadowLayer(); p.typeface = null; p.textAlign = Paint.Align.LEFT
    }

    private fun Canvas.trem(x: Float, base: Float, ang: Float) {
        arredS(x - 58, base - 30, 54f, 24f, 3f, vert(base - 30, base - 6, 0f to 0xFFD9695A, 1f to 0xFF8E3426))
        retang(x - 60, base - 33, 58f, 4f, cor(0xFF2A1F2A))
        for (i in 0 until 3) arred(x - 54 + i * 16, base - 26, 11f, 8f, 1.5f, cor(0xFFFFE2A0))
        listOf(x - 48, x - 14).forEach { roda(it, base - 4, 4.5f, ang * 1.5f, cor(0xFF8B8FA8)) }
        retang(x - 5, base - 12, 7f, 2f, cor(0xFF18142A))
        arredS(x, base - 38, 26f, 30f, 2f, vert(base - 40, base - 8, 0f to 0xFF3A4A8E, 1f to 0xFF141B40))
        retang(x - 2, base - 41, 30f, 4f, cor(0xFF2A1F2A))
        arred(x + 6, base - 33, 13f, 11f, 2f, cor(0xFFFFE2A0))
        p.shader = vert(base - 30, base - 8, 0f to 0xFF5B6BB8, 1f to 0xFF141B40)
        drawPath(Path().apply { addRoundRect(RectF(x + 25, base - 30, x + 73, base - 9), floatArrayOf(2f, 2f, 10f, 10f, 10f, 10f, 2f, 2f), Path.Direction.CW) }, p); p.shader = null
        listOf(x + 34, x + 50, x + 64).forEach { retang(it, base - 30, 2f, 21f, cor(0xFFE8B04A)) }
        p.color = cor(0xFF141B40); drawPath(Path().apply { moveTo(x + 61, base - 30); lineTo(x + 59, base - 42); lineTo(x + 71, base - 42); lineTo(x + 69, base - 30); close() }, p)
        retang(x + 58, base - 44, 14f, 2.5f, cor(0xFFE8B04A))
        p.shader = RadialGradient(x + 76, base - 22, 30f, 0x80FFE6A0.toInt(), 0x00FFE6A0, Shader.TileMode.CLAMP)
        drawPath(Path().apply { moveTo(x + 76, base - 22); lineTo(x + 130, base - 34); lineTo(x + 130, base - 10); close() }, p); p.shader = null
        bola(x + 74, base - 22, 2.5f, cor(0xFFFFE9B0))
        retang(x - 1, base - 9, 76f, 3f, cor(0xFF18142A))
        roda(x + 12, base - 5, 5f, ang * 1.3f, cor(0xFF8B8FA8)); roda(x + 36, base - 7, 7f, ang, cor(0xFFC8922E))
        roda(x + 54, base - 7, 7f, ang, cor(0xFFC8922E)); roda(x + 70, base - 4, 4f, ang * 1.6f, cor(0xFF8B8FA8))
        p.color = cor(0xFFD9DBE6); p.strokeWidth = 2f; p.strokeCap = Paint.Cap.ROUND
        drawLine(x + 36 + cos(ang) * 4, base - 7 + sin(ang) * 4, x + 54 + cos(ang) * 4, base - 7 + sin(ang) * 4, p)
    }

    private fun novo(wDp: Float, hDp: Float, escala: Float, transparente: Boolean = false): Pair<Bitmap, Canvas> {
        val b = Bitmap.createBitmap((wDp * escala).toInt().coerceAtLeast(1), (hDp * escala).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val c = Canvas(b); c.scale(escala, escala)
        if (!transparente) c.clipPath(Path().apply { addRoundRect(RectF(0f, 0f, wDp, hDp), 22f, 22f, Path.Direction.CW) })
        return b to c
    }

    /** Um quadro da cena do trem (só a paisagem; o texto vai por cima, em outra camada). [f] de 0 a [n]-1. */
    fun cenaViagem(W: Float, H: Float, escala: Float, f: Int, n: Int, per: String, chuva: Boolean, tipo: String): Bitmap {
        val (b, c) = novo(W, H, escala)
        val u = f / n.toFloat()
        val chao = H * 0.82f
        CeuWidget.desenhar(c, W, H, chao, per, chuva, tipo, u)
        val P = CeuWidget.paleta(per, chuva)
        c.morros(W, chao - 6, 16f, P.m1, 0f, 60f)
        c.morros(W, chao - 2, 9f, P.m2, 40f, 34f)
        c.retang(0f, chao, W, H - chao, P.chao)
        val dia = per == "dia" && !chuva
        val poste = if (dia) cor(0xFF3A3328) else cor(0xFF0F0C22)
        val esp = 70f
        var k = -1
        val fio = Path()
        while (k < W / esp + 2) {
            val px = k * esp - u * esp
            c.retang(px, chao - 30, 2.5f, 30f, poste); c.retang(px - 5, chao - 28, 12f, 2f, poste)
            fio.moveTo(px, chao - 27); fio.quadTo(px + esp / 2, chao - 21, px + esp, chao - 27)
            k++
        }
        p.style = Paint.Style.STROKE; p.strokeWidth = 0.8f; p.color = poste; c.drawPath(fio, p); p.style = Paint.Style.FILL
        c.retang(0f, chao + 1, W, 2f, cor(0xFF8B8FA8))
        var x = -12f - (u * 48f) % 12f
        while (x < W) { c.retang(x, chao + 3, 8f, 3f, cor(0xFF3A2B25)); x += 12f }
        val tx = W - 122f; val base = chao + 1
        for (j in 0 until 6) {
            val idade = ((j + u * 2) % 6) / 6f
            val sx = tx + 66 - idade * 120; val sy = base - 46 - idade * 26 - sin(idade * 3) * 4; val r = 4 + idade * 13
            val a = (0.55f * (1 - idade) * 255).toInt()
            p.shader = RadialGradient(sx, sy, r, Color.argb(a, 240, 236, 250), Color.argb(0, 220, 215, 235), Shader.TileMode.CLAMP)
            c.drawCircle(sx, sy, r, p); p.shader = null
        }
        c.trem(tx, base, u * PI.toFloat() * 2)
        if (chuva) CeuWidget.chuvaPorCima(c, W, H, u)
        // escurece o topo pra dar leitura ao texto
        p.shader = LinearGradient(0f, 0f, 0f, H * 0.62f, intArrayOf(0x73000000, 0x00000000), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, W, H * 0.62f, p); p.shader = null
        return b
    }

    /** Camada de texto do widget em viagem (fundo transparente, nítida). */
    fun textoViagem(ctx: Context, W: Float, H: Float, escala: Float, cidade: String, km: String, eta: String): Bitmap {
        val (b, c) = novo(W, H, escala, transparente = true)
        val pad = 16f; val maxW = W - 2 * pad
        c.texto(ctx, "📍 " + cidade.ifBlank { "procurando a cidade…" }, pad, 26f, 14f, cor(0xFFFFF4DC), maxW = maxW)
        c.texto(ctx, km, pad, 62f, 32f, cor(0xFFFFB547), maxW = maxW)
        c.texto(ctx, eta, pad, 83f, 13f, 0xE6FFF4DC.toInt(), maxW = maxW)
        return b
    }

    /** Um quadro da paisagem parada (céu do horário, lago e morros). */
    fun cenaParado(W: Float, H: Float, escala: Float, f: Int, n: Int, per: String, chuva: Boolean, tipo: String): Bitmap {
        val (b, c) = novo(W, H, escala)
        val u = f / n.toFloat()
        val hz = H * 0.62f
        CeuWidget.desenhar(c, W, H, hz, per, chuva, tipo, u)
        val P = CeuWidget.paleta(per, chuva)
        c.morros(W, hz, 14f, P.m1, 0f, 50f); c.morros(W, hz + 6, 8f, P.m2, 30f, 28f)
        p.shader = vertI(hz, H, P.agua, P.chao); c.drawRect(0f, hz + 8, W, H, p); p.shader = null
        // reflexo do sol ou da lua na água
        val (rx, cr) = when {
            chuva -> 0f to 0
            per == "entardecer" -> W * 0.68f to 0x00FFC882
            per == "amanhecer" -> W * 0.22f to 0x00FFD2A0
            per == "dia" -> W * 0.8f to 0x00FFFFFF
            else -> W * 0.86f to 0x00F4EFE0
        }
        if (cr != 0) for (i in 0 until 6) {
            val tremor = sin(u * 6.283f * 2 + i) * 2
            c.retang(rx - 18 + i * 3 + tremor, hz + 12 + i * 5, 36f - i * 6, 1.6f, (((0.5f - i * 0.07f) * 255).toInt() shl 24) or cr)
        }
        if (!chuva && (per == "dia" || per == "entardecer" || per == "amanhecer")) {
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f; p.color = 0xCC281432.toInt()
            val bat = sin(u * 6.283f * 4) * 1.5f
            listOf(W * 0.55f to 26f, W * 0.6f to 34f, W * 0.58f to 18f).forEachIndexed { i, (bx0, by) ->
                val bx = bx0 + u * 10 - 5
                c.drawPath(Path().apply { moveTo(bx - 4, by + bat * (if (i % 2 == 0) 1 else -1)); quadTo(bx - 2, by - 3, bx, by); quadTo(bx + 2, by - 3, bx + 4, by + bat * (if (i % 2 == 0) 1 else -1)) }, p)
            }
            p.style = Paint.Style.FILL
        }
        if (chuva) CeuWidget.chuvaPorCima(c, W, H, u)
        p.shader = LinearGradient(0f, 0f, 0f, H * 0.4f, intArrayOf(0x59000000, 0x00000000), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, W, H * 0.4f, p); p.shader = null
        return b
    }

    /** Título e botões do widget parado (mesma geometria das áreas de toque do layout). */
    fun textoParado(ctx: Context, W: Float, H: Float, escala: Float, saudacao: String, b1: String, b2: String): Bitmap {
        val (b, c) = novo(W, H, escala, transparente = true)
        c.texto(ctx, "Pra onde hoje?", 16f, 34f, 20f, cor(0xFFFFF4DC))
        c.texto(ctx, saudacao, 16f, 52f, 11f, 0xCCFFF4DC.toInt())
        val bh = 46f; val m = 10f; val gap = 8f; val bw = (W - 2 * m - gap) / 2; val by = H - m - bh
        listOf(b1 to m, b2 to m + bw + gap).forEachIndexed { i, (t, bx) ->
            c.arred(bx, by, bw, bh, 14f, if (i == 0) cor(0xFFFFB547) else 0xB80D0F2B.toInt())
            if (i == 1) { p.style = Paint.Style.STROKE; p.strokeWidth = 1f; p.color = 0x40FFF4DC; c.drawRoundRect(RectF(bx, by, bx + bw, by + bh), 14f, 14f, p); p.style = Paint.Style.FILL }
            c.texto(ctx, t, bx + bw / 2, by + bh / 2 + 5, 14f, if (i == 0) cor(0xFF1A0F2A) else cor(0xFFFFF4DC), centro = true, maxW = bw - 12)
        }
        return b
    }

    private fun vertI(y0: Float, y1: Float, a: Int, b: Int) = LinearGradient(0f, y0, 0f, y1, a, b, Shader.TileMode.CLAMP)
}
