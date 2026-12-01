package app.acordaai

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/** Cores da paisagem de cada momento do dia. */
data class PaletaW(val ceu: List<Pair<Float, Int>>, val m1: Int, val m2: Int, val chao: Int, val agua: Int)

val CEUS_WIDGET = listOf("meteoros" to "Estrelas e meteoros", "aurora" to "Aurora boreal", "andromeda" to "Galáxia de Andrômeda")

object CeuWidget {
    private fun c(h: Long) = h.toInt()
    private val PAL = mapOf(
        "madrugada" to PaletaW(listOf(0f to c(0xFF0B1030), 0.6f to c(0xFF141B48), 1f to c(0xFF232A66)), c(0xFF1B2048), c(0xFF131735), c(0xFF0D1027), c(0xFF0F1534)),
        "amanhecer" to PaletaW(listOf(0f to c(0xFF2B3A80), 0.45f to c(0xFF9A6AA8), 0.75f to c(0xFFF2A08A), 1f to c(0xFFFFD2A0)), c(0xFF6A4C7E), c(0xFF4A3660), c(0xFF2E2346), c(0xFF3E3060)),
        "dia" to PaletaW(listOf(0f to c(0xFF2F74C9), 0.6f to c(0xFF6FB0EA), 1f to c(0xFFBFE3FF)), c(0xFF4F8F5A), c(0xFF3B7048), c(0xFF2F5A36), c(0xFF4A8FC8)),
        "entardecer" to PaletaW(listOf(0f to c(0xFF2A2266), 0.35f to c(0xFF7A3F7A), 0.62f to c(0xFFE0705A), 0.8f to c(0xFFFFB35A)), c(0xFF5A2F5E), c(0xFF3A1F48), c(0xFF2A1A40), c(0xFF3A2450)),
        "noite" to PaletaW(listOf(0f to c(0xFF070A22), 0.55f to c(0xFF121845), 1f to c(0xFF2B2A66)), c(0xFF1C1F4A), c(0xFF13163A), c(0xFF0C0F26), c(0xFF10163A))
    )
    private val CHUVA = PaletaW(listOf(0f to c(0xFF3A4254), 0.6f to c(0xFF5A6274), 1f to c(0xFF7A8090)), c(0xFF3C4A46), c(0xFF2C3836), c(0xFF1E2626), c(0xFF3A4656))
    private val CHUVA_NOITE = PaletaW(listOf(0f to c(0xFF10131C), 0.6f to c(0xFF1C2130), 1f to c(0xFF2A3040)), c(0xFF171C26), c(0xFF10141C), c(0xFF0B0E15), c(0xFF141A26))

    fun periodo(): String {
        val cal = java.util.Calendar.getInstance()
        val h = cal.get(java.util.Calendar.HOUR_OF_DAY) + cal.get(java.util.Calendar.MINUTE) / 60f
        return when { h < 5 -> "madrugada"; h < 7 -> "amanhecer"; h < 16.5f -> "dia"; h < 18.8f -> "entardecer"; else -> "noite" }
    }
    fun paleta(per: String, chuva: Boolean) = if (chuva) (if (per == "dia" || per == "amanhecer") CHUVA else CHUVA_NOITE) else PAL[per] ?: PAL.getValue("noite")

    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("acorda_ai", Context.MODE_PRIVATE)
    fun tipoNoite(ctx: Context): String = if (Plus.ativo.value) sp(ctx).getString("ceuWidget", "meteoros") ?: "meteoros" else "meteoros"
    fun setTipoNoite(ctx: Context, v: String) = sp(ctx).edit().putString("ceuWidget", v).apply()
    /** Chuva: o que o app sabe agora ou o último valor salvo nas últimas 2 horas. */
    fun chovendo(ctx: Context): Boolean = CeuBus.chovendo.value ?: run {
        val s = sp(ctx); if (System.currentTimeMillis() - s.getLong("chuvaWEm", 0) < 2 * 3600_000L) s.getBoolean("chuvaW", false) else false
    }
    fun guardarChuva(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("chuvaW", v).putLong("chuvaWEm", System.currentTimeMillis()).apply()

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private class Rnd(var s: Long) { fun n(): Float { s = (s * 9301 + 49297) % 233280; return s / 233280f } }
    private fun argb(a: Float, cor: Int) = Color.argb((a.coerceIn(0f, 1f) * 255).toInt(), Color.red(cor), Color.green(cor), Color.blue(cor))

    /** Céu completo (gradiente + astros) até o horizonte [hz]. [u] = fase da animação, de 0 a 1. */
    fun desenhar(cv: Canvas, W: Float, H: Float, hz: Float, per: String, chuva: Boolean, tipo: String, u: Float) {
        val P = paleta(per, chuva)
        p.shader = LinearGradient(0f, 0f, 0f, hz, P.ceu.map { it.second }.toIntArray(), P.ceu.map { it.first }.toFloatArray(), Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, W, hz + 2, p); p.shader = null
        val escuro = per == "noite" || per == "madrugada"
        if (chuva) { nuvens(cv, W, hz, u, if (escuro || per == "entardecer") c(0xFF2A3040) else c(0xFF8A92A2), 0.9f, 7); return }
        if (escuro || per == "entardecer") estrelas(cv, W, hz, if (escuro) 80 else 35, if (escuro) 1f else 0.5f, u)
        val forca = if (escuro) 1f else 0.4f
        if ((escuro || per == "entardecer") && tipo == "aurora") aurora(cv, W, hz, u, forca)
        if ((escuro || per == "entardecer") && tipo == "andromeda") andromeda(cv, W, hz, if (escuro) 1f else 0.6f)
        if (escuro) meteoros(cv, W, hz, u)
        when (per) {
            "dia" -> {
                val sx = W * 0.8f; val sy = hz * 0.28f
                p.shader = RadialGradient(sx, sy, 60f, intArrayOf(0xE6FFFADC.toInt(), 0x59FFF0B4, 0x00FFF0B4), floatArrayOf(0f, 0.25f, 1f), Shader.TileMode.CLAMP)
                cv.drawRect(0f, 0f, W, hz, p); p.shader = null
                p.color = c(0xFFFFF6D0); cv.drawCircle(sx, sy, 13f, p)
                nuvens(cv, W, hz, u, Color.WHITE, 0.75f, 4)
            }
            "amanhecer" -> {
                val sx = W * 0.22f; val sy = hz - 4
                p.shader = RadialGradient(sx, sy, 90f, intArrayOf(0xD9FFE1AA.toInt(), 0x4DFFAA82, 0x00FFAA82), floatArrayOf(0f, 0.3f, 1f), Shader.TileMode.CLAMP)
                cv.drawRect(0f, 0f, W, hz, p); p.shader = null
                p.color = c(0xFFFFE2A8); cv.drawArc(RectF(sx - 15, sy - 15, sx + 15, sy + 15), 180f, 180f, true, p)
            }
            "entardecer" -> {
                val sx = W * 0.68f
                p.shader = RadialGradient(sx, hz, 120f, intArrayOf(0xE6FFDC96.toInt(), 0x59FFAA64, 0x00FFAA64), floatArrayOf(0f, 0.3f, 1f), Shader.TileMode.CLAMP)
                cv.drawRect(0f, 0f, W, hz, p); p.shader = null
                p.color = c(0xFFFFD98A); cv.drawArc(RectF(sx - 22, hz - 22, sx + 22, hz + 22), 180f, 180f, true, p)
            }
        }
        if (escuro && tipo != "andromeda") {
            p.color = c(0xFFF4EFE0); cv.drawCircle(W * 0.86f, hz * 0.22f, 9f, p)
            p.color = P.ceu.first().second; cv.drawCircle(W * 0.86f + 4, hz * 0.22f - 3, 8f, p)
        }
    }

    fun chuvaPorCima(cv: Canvas, W: Float, H: Float, u: Float) {
        val r = Rnd(9); p.style = Paint.Style.STROKE; p.strokeWidth = 1f; p.color = 0x73C8D7EB
        for (i in 0 until 70) {
            val x0 = r.n() * (W + 40); val y0 = r.n() * H
            val y = (y0 + u * H * 2) % H; val x = x0 - y * 0.18f
            cv.drawLine(x, y, x - 2.5f, y + 11, p)
        }
        p.style = Paint.Style.FILL
    }

    private fun estrelas(cv: Canvas, W: Float, H: Float, n: Int, alfa: Float, u: Float) {
        val r = Rnd(7)
        for (i in 0 until n) {
            val x = r.n() * W; val y = r.n() * H; val b = r.n()
            val tw = 0.6f + 0.4f * sin(u * 6.283f * 2 + i)
            p.color = argb(alfa * (0.25f + b * 0.75f) * tw, if (b > 0.85f) c(0xFFFFE9C8) else Color.WHITE)
            cv.drawCircle(x, y, if (b > 0.92f) 1.3f else 0.7f, p)
        }
    }

    private fun meteoros(cv: Canvas, W: Float, H: Float, u: Float) {
        listOf(floatArrayOf(0.08f, 0.42f, W * 0.85f, H * 0.05f, 46f), floatArrayOf(0.55f, 0.82f, W * 0.55f, H * 0.02f, 56f)).forEach { m ->
            if (u < m[0] || u > m[1]) return@forEach
            val v = (u - m[0]) / (m[1] - m[0]); val len = m[4]
            val x = m[2] - v * W * 0.45f; val y = m[3] + v * H * 0.3f
            val dx = 0.83f; val dy = -0.55f; val fade = sin(v * PI.toFloat())
            p.shader = LinearGradient(x, y, x + dx * len, y + dy * len, argb(0.95f * fade, 0xFFFFFAEB.toInt()), 0x00FFFAEB, Shader.TileMode.CLAMP)
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f; p.strokeCap = Paint.Cap.ROUND
            cv.drawLine(x, y, x + dx * len, y + dy * len, p); p.shader = null; p.style = Paint.Style.FILL
            p.color = argb(fade, Color.WHITE); cv.drawCircle(x, y, 1.4f, p)
        }
    }

    private fun aurora(cv: Canvas, W: Float, H: Float, u: Float, forca: Float) {
        val ph = u * 6.283f
        p.shader = RadialGradient(W * 0.5f, H * 0.5f, W * 0.6f, argb(0.12f * forca, 0xFF3CFFA0.toInt()), 0x003CFFA0, Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, W, H, p); p.shader = null
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
        val fitas = listOf(floatArrayOf(H * 0.5f, 46f, 0f, 1f), floatArrayOf(H * 0.36f, 36f, 2.3f, 0.8f), floatArrayOf(H * 0.62f, 28f, 4.6f, 0.6f))
        for (fi in fitas) {
            val y0 = fi[0]; val alt = fi[1]; val f = fi[2]; val peso = fi[3]
            var x = 0f
            while (x < W) {
                val y = y0 + sin(x / 55 + ph + f) * 11 + sin(x / 17 - ph * 1.3f + f) * 3.5f
                val raio = 0.2f + 0.8f * (0.5f + 0.5f * sin(x / 3.7f + f * 3 + ph * 2)).pow(3) * (0.55f + 0.45f * sin(x / 13 + ph + f))
                val len = alt * (0.7f + 0.6f * (0.5f + 0.5f * sin(x / 37 + ph + f)))
                val a = forca * peso * raio
                p.shader = LinearGradient(0f, y + 2, 0f, y - len,
                    intArrayOf(0x0078FFBE, argb(0.75f * a, 0xFF96FFC8.toInt()), argb(0.45f * a, 0xFF3CF096.toInt()), argb(0.2f * a, 0xFF28C8AA.toInt()), argb(0.12f * a, 0xFFAA5AFF.toInt()), 0x00FF50C8),
                    floatArrayOf(0f, 0.04f, 0.2f, 0.55f, 0.8f, 1f), Shader.TileMode.CLAMP)
                cv.drawRect(x, y - len, x + 1.6f, y + 2, p)
                x += 1.5f
            }
        }
        p.shader = null; p.xfermode = null
    }

    private fun andromeda(cv: Canvas, W: Float, H: Float, forca: Float) {
        // Via Láctea bem fraquinha
        cv.save(); cv.translate(W * 0.55f, H * 0.2f); cv.rotate(-28.6f)
        p.shader = LinearGradient(0f, -40f, 0f, 40f, intArrayOf(0x00B4BEFF, argb(0.12f * forca, 0xFFC8C3FF.toInt()), 0x00B4BEFF), null, Shader.TileMode.CLAMP)
        cv.drawRect(-W, -40f, W, 40f, p); p.shader = null; cv.restore()
        val r = Rnd(11)
        for (i in 0 until 70) {
            val t = r.n() * 2 - 1; val d = (r.n() - 0.5f) * 50
            val x = W * 0.55f + t * W * cos(-0.5f) - d * sin(-0.5f); val y = H * 0.2f + t * W * sin(-0.5f) + d * cos(-0.5f)
            p.color = argb(0.5f * r.n() * forca, Color.WHITE); cv.drawRect(x, y, x + 0.8f, y + 0.8f, p)
        }
        val cx = W * 0.66f; val cy = H * 0.36f; val rx = minOf(78f, W * 0.24f); val ry = rx * 0.27f
        cv.save(); cv.translate(cx, cy); cv.rotate(-35.5f)
        p.shader = RadialGradient(0f, 0f, rx * 1.25f, argb(0.18f * forca, 0xFFA0B4FF.toInt()), 0x00A0B4FF, Shader.TileMode.CLAMP)
        cv.drawOval(RectF(-rx * 1.25f, -ry * 1.6f, rx * 1.25f, ry * 1.6f), p); p.shader = null
        cv.save(); cv.scale(1f, ry / rx)
        p.shader = RadialGradient(0f, 0f, rx, intArrayOf(argb(0.95f * forca, 0xFFFFF6E1.toInt()), argb(0.85f * forca, 0xFFFFE8BE.toInt()), argb(0.45f * forca, 0xFFE6C8B4.toInt()), argb(0.22f * forca, 0xFF96AAE6.toInt()), 0x00788CDC),
            floatArrayOf(0f, 0.08f, 0.3f, 0.6f, 1f), Shader.TileMode.CLAMP)
        cv.drawCircle(0f, 0f, rx, p); p.shader = null
        p.style = Paint.Style.STROKE
        p.color = argb(0.55f * forca, 0xFF191228.toInt()); p.strokeWidth = 3.2f
        cv.drawArc(RectF(-rx * 0.62f, rx * 0.06f - rx * 0.5f, rx * 0.62f, rx * 0.06f + rx * 0.5f), 189f, 162f, false, p)
        p.color = argb(0.4f * forca, 0xFF191228.toInt()); p.strokeWidth = 2f
        cv.drawArc(RectF(-rx * 0.82f, rx * 0.1f - rx * 0.72f, rx * 0.82f, rx * 0.1f + rx * 0.72f), 198f, 144f, false, p)
        p.style = Paint.Style.FILL
        val r2 = Rnd(5)
        for (i in 0 until 60) { val a = r2.n() * 6.283f; val d = 0.35f + r2.n() * 0.6f; p.color = argb(0.5f * r2.n() * forca, 0xFFBED2FF.toInt()); cv.drawCircle(cos(a) * rx * d, sin(a) * rx * d, 1.2f, p) }
        cv.restore()
        p.shader = RadialGradient(0f, 0f, 7f, argb(forca, 0xFFFFFFF5.toInt()), 0x00FFF0D2, Shader.TileMode.CLAMP); cv.drawCircle(0f, 0f, 7f, p); p.shader = null
        cv.restore()
        fun sat(x: Float, y: Float, a: Float, b: Float, ang: Float, al: Float) {
            cv.save(); cv.translate(x, y); cv.rotate(ang); cv.scale(1f, b / a)
            p.shader = RadialGradient(0f, 0f, a, argb(al * forca, 0xFFFFF0DC.toInt()), 0x00FFF0DC, Shader.TileMode.CLAMP); cv.drawCircle(0f, 0f, a, p); p.shader = null
            cv.restore()
        }
        sat(cx + rx * 0.18f, cy + ry * 0.9f, 4f, 3.4f, 0f, 0.8f)       // M32
        sat(cx - rx * 0.42f, cy - ry * 2.4f, 9f, 4.5f, 51.6f, 0.45f)   // M110
    }

    private fun nuvens(cv: Canvas, W: Float, H: Float, u: Float, cor: Int, alfa: Float, n: Int) {
        val r = Rnd(3); p.color = argb(alfa, cor)
        for (i in 0 until n) {
            val w = 50 + r.n() * 60; val x = r.n() * (W + 120) - 60 + sin(u * 6.283f + i) * 6; val y = r.n() * H * 0.35f
            listOf(floatArrayOf(0f, 0f, w * 0.32f), floatArrayOf(w * 0.28f, -6f, w * 0.26f), floatArrayOf(w * 0.55f, 2f, w * 0.24f), floatArrayOf(w * 0.22f, 6f, w * 0.3f)).forEach { (dx, dy, rr) ->
                cv.drawOval(RectF(x + dx - rr, y + dy - rr * 0.55f, x + dx + rr, y + dy + rr * 0.55f), p)
            }
        }
    }
}
