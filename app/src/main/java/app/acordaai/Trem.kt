package app.acordaai

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/** Mostra a partida do trem por cima de tudo (destino = texto do "até …"). */
object Partida {
    val destino = MutableStateFlow<String?>(null)
    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("acorda_ai", Context.MODE_PRIVATE)
    fun ligada(ctx: Context) = sp(ctx).getBoolean("partidaTrem", true)
    fun setLigada(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("partidaTrem", v).apply()
    fun mostrar(ctx: Context, destino: String) {
        if (!ligada(ctx)) return
        this.destino.value = destino
        Apito.tocar()
    }
}

// ======================= som: apito suave + "tchuc tchuc" =======================

object Apito {
    private const val TAXA = 44100
    private const val DURACAO = 3.8

    private val amostras: ShortArray by lazy {
        val n = (TAXA * DURACAO).toInt()
        val som = DoubleArray(n)
        val rnd = java.util.Random(7)
        // apito de três notas (acorde, como os apitos de vapor), com sopro e vibrato
        val notas = doubleArrayOf(440.0, 523.25, 659.25)
        fun envelope(t: Double): Double {
            fun toque(ini: Double, dur: Double): Double {
                val u = t - ini
                if (u < 0 || u > dur + 0.35) return 0.0
                val ataque = min(1.0, u / 0.16)
                val solta = if (u > dur) exp(-(u - dur) / 0.09) else 1.0
                return ataque * solta
            }
            return toque(0.25, 0.42) + toque(0.82, 0.85)
        }
        var sopro = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / TAXA
            val e = envelope(t)
            if (e > 0.0001) {
                val vib = 1 + 0.004 * sin(2 * PI * 5.2 * t)
                var v = 0.0
                for ((k, f) in notas.withIndex()) v += (0.33 - k * 0.04) * sin(2 * PI * f * vib * t) + 0.05 * sin(4 * PI * f * vib * t)
                sopro += (rnd.nextGaussian() - sopro) * 0.08 // ruído filtrado (sopro do vapor)
                som[i] += (v * 0.85 + sopro * 0.9) * e * 0.32
            }
        }
        // "tchuc tchuc" da locomotiva saindo, cada vez mais rápido
        var tc = 1.0; var intervalo = 0.46; var vol = 0.22
        var filtro = 0.0
        while (tc < 3.5) {
            val ini = (tc * TAXA).toInt(); val dur = (0.11 * TAXA).toInt()
            for (j in 0 until dur) {
                val i = ini + j; if (i >= n) break
                filtro += (rnd.nextGaussian() - filtro) * 0.12
                som[i] += filtro * exp(-j / (0.035 * TAXA)) * vol
            }
            tc += intervalo; intervalo = maxOf(0.14, intervalo * 0.84)
            vol *= if (tc > 2.6) 0.8 else 0.97
        }
        ShortArray(n) { (som[it] * 0.8 * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort() }
    }

    fun tocar() {
        Thread {
            try {
                val dados = amostras
                val track = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(TAXA).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(dados.size * 2)
                    .build()
                track.write(dados, 0, dados.size)
                track.setVolume(0.55f)
                track.play()
                Thread.sleep((DURACAO * 1000).toLong() + 200)
                track.release()
            } catch (_: Exception) {}
        }.start()
    }
}

// ======================= cena =======================

private const val PARADO = 0.9f
private const val SAI = 3.6f
private const val TOTAL = 4.6f
private const val LARG_MUNDO = 270f

private fun tremX(t: Float): Float {
    if (t < PARADO) return 0f
    val u = min(1f, (t - PARADO) / (SAI - PARADO))
    return u * u * u * LARG_MUNDO * 1.9f
}

private data class Baforada(val nasce: Float, val lado: Float, val tam: Float)
private val FUMACA = List(34) { i -> Baforada(i * 0.11f, ((i * 37) % 11) / 11f - 0.5f, 0.8f + ((i * 53) % 7) / 10f) }

@Composable
fun TremPartindo(destino: String, terminar: () -> Unit) {
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val ini = withFrameNanos { it }
        while (true) {
            val agora = withFrameNanos { it }
            t = (agora - ini) / 1e9f
            if (t >= TOTAL) { terminar(); break }
        }
    }
    BackHandler { terminar() }
    Box(Modifier.fillMaxSize().background(Color(0xFF0D0F2B)).clickable(remember { MutableInteractionSource() }, null) { terminar() }) {
        Canvas(Modifier.fillMaxSize()) {
            val esc = size.width / LARG_MUNDO
            val h = size.height / esc
            withTransform({ scale(esc, esc, Offset.Zero) }) { cenaTrem(LARG_MUNDO, h, t) }
        }
        val a = (min(1f, maxOf(0f, (t - 1.5f) / 0.9f)) * (if (t > TOTAL - 0.6f) maxOf(0f, (TOTAL - t) / 0.6f) else 1f))
        Column(
            Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(bottom = 110.dp).alpha(a).offset(y = ((1 - a) * 10).dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Boa viagem", style = EstiloRelogio, fontSize = 44.sp, color = Color(0xFFFFF4DC), textAlign = TextAlign.Center)
            Text("até $destino", style = EstiloRelogio, fontSize = 16.sp, color = Color(0xFFFFF4DC).copy(alpha = 0.75f), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        }
        if (t > TOTAL - 0.5f) Box(Modifier.fillMaxSize().background(Color(0xFF0D0F2B).copy(alpha = min(1f, (t - (TOTAL - 0.5f)) / 0.5f))))
        Text("toque pra pular", color = Color.White.copy(alpha = 0.35f), fontSize = 11.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 36.dp))
    }
}

private fun DrawScope.rr(x: Float, y: Float, w: Float, h: Float, r: Float, b: Brush) = drawRoundRect(b, Offset(x, y), Size(w, h), CornerRadius(r))
private fun DrawScope.rr(x: Float, y: Float, w: Float, h: Float, r: Float, c: Color) = drawRoundRect(c, Offset(x, y), Size(w, h), CornerRadius(r))
private fun DrawScope.ret(x: Float, y: Float, w: Float, h: Float, c: Color) = drawRect(c, Offset(x, y), Size(w, h))
private fun DrawScope.ret(x: Float, y: Float, w: Float, h: Float, b: Brush) = drawRect(b, Offset(x, y), Size(w, h))
private fun DrawScope.elipse(cx: Float, cy: Float, rx: Float, ry: Float, c: Color) = drawOval(c, Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2))
private fun DrawScope.brilho(cx: Float, cy: Float, r: Float, c: Color, a: Float) =
    drawCircle(Brush.radialGradient(listOf(c.copy(alpha = a), c.copy(alpha = 0f)), center = Offset(cx, cy), radius = r), r, Offset(cx, cy))

fun DrawScope.cenaTrem(W: Float, H: Float, t: Float) {
    val chao = H * 0.52f
    // céu
    ret(0f, 0f, W, chao, Brush.verticalGradient(0f to Color(0xFF141A45), 0.55f to Color(0xFF3A2F6B), 0.85f to Color(0xFFC9715A), 1f to Color(0xFFF0A66A), startY = 0f, endY = chao))
    for (i in 0 until 40) {
        val x = ((i * 97) % W.toInt()).toFloat(); val y = ((i * 53) % (chao * 0.45f).toInt().coerceAtLeast(1)).toFloat()
        drawCircle(Color.White.copy(alpha = 0.25f + ((i * 13) % 10) / 20f), if (i % 4 != 0) 0.8f else 1.3f, Offset(x, y))
    }
    drawRect(Brush.radialGradient(listOf(Color(0xE6FFD696), Color(0x59FFB46E), Color(0x00FFB46E)), center = Offset(W * 0.72f, chao - 18), radius = 90f), Offset(0f, chao - 120), Size(W, 120f))
    fun morro(alt: Float, cor: Color, f: (Float) -> Float) {
        val p = Path().apply { moveTo(0f, chao - alt); var x = 0f; while (x <= W) { lineTo(x, chao - alt - f(x)); x += 10f }; lineTo(W, chao); lineTo(0f, chao); close() }
        drawPath(p, cor)
    }
    morro(30f, Color(0xFF2B2350)) { x -> sin(x / 70) * 14 + sin(x / 23 + 1) * 5 }
    morro(14f, Color(0xFF211A3F)) { x -> sin(x / 45 + 2) * 8 }
    ret(0f, chao, W, H - chao, Brush.verticalGradient(listOf(Color(0xFF1B1633), Color(0xFF0D0B1D)), startY = chao, endY = H))
    // trilhos
    val tr = chao + 34
    var xx = -10f; while (xx < W + 20) { ret(xx, tr + 2, 11f, 6f, Color(0xFF3A2B25)); xx += 16f }
    ret(0f, tr - 1, W, 3f, Color(0xFF8B8FA8)); ret(0f, tr - 1, W, 1f, Color.White.copy(alpha = 0.35f)); ret(0f, tr + 6, W, 2f, Color(0xFF6B6F86))
    // plataforma
    val pf = tr + 12
    ret(0f, pf, W, H - pf, Brush.verticalGradient(0f to Color(0xFF4A4560), 0.06f to Color(0xFF3A3550), 1f to Color(0xFF221E35), startY = pf, endY = H))
    xx = 0f; while (xx < W) { ret(xx, pf + 3, 9f, 2.5f, Color(0xFFFFD23F)); xx += 14f }
    ret(0f, pf - 1, W, 2f, Color.Black.copy(alpha = 0.35f))
    bancoEMala(pf + 64)
    // estação
    val ex = 8f; val ew = W * 0.62f; val eTopo = chao - 118
    ret(ex, eTopo + 22, ew, chao - eTopo - 22 + 30, Color(0xFF2A2448))
    ret(ex, eTopo + 22, ew, chao - eTopo + 8, Color(0x2EFFC878))
    for (i in 0 until 3) {
        val wx = ex + 18 + i * (ew - 36) / 3
        val jan = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(wx, eTopo + 44, wx + 28, eTopo + 78, CornerRadius(14f, 14f), CornerRadius(14f, 14f), CornerRadius(2f), CornerRadius(2f))) }
        drawPath(jan, Color(0xFFFFCF7A).copy(alpha = 0.85f))
        drawLine(Color(0xFF3B2F5C), Offset(wx + 14, eTopo + 44), Offset(wx + 14, eTopo + 78), 2f)
        drawLine(Color(0xFF3B2F5C), Offset(wx, eTopo + 62), Offset(wx + 28, eTopo + 62), 2f)
    }
    drawPath(Path().apply { moveTo(ex - 10, eTopo + 24); lineTo(ex + ew / 2, eTopo); lineTo(ex + ew + 10, eTopo + 24); close() }, Color(0xFF5A2F3A))
    ret(ex - 10, eTopo + 22, ew + 20, 5f, Color(0xFF6E3A45))
    rr(ex + ew / 2 - 46, eTopo + 6, 92f, 16f, 3f, Color(0xFFEFE6D2))
    val pTxt = android.graphics.Paint().apply { color = android.graphics.Color.rgb(42, 36, 72); textSize = 9f; isFakeBoldText = true; isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER; typeface = android.graphics.Typeface.SERIF }
    drawContext.canvas.nativeCanvas.drawText("ESTAÇÃO", ex + ew / 2, eTopo + 17.5f, pTxt)
    // poste com luz
    val px = W * 0.86f
    ret(px - 2, pf - 92, 4f, 92f, Color(0xFF1A1630)); ret(px - 9, pf - 94, 18f, 3f, Color(0xFF1A1630))
    brilho(px, pf - 84, 60f, Color(0xFFFFD68C), 0.55f)
    drawCircle(Color(0xFFFFE2A8), 4.5f, Offset(px, pf - 85))
    // trem
    val dx = tremX(t)
    val x0 = 98 + dx; val base = tr - 2
    fumaca(t, x0, base)
    clipRect(0f, 0f, W, H) { trem(x0, base, dx) }
    ret(px - 2.5f, pf - 92, 5f, 98f, Color(0xFF14112A))
}

private fun DrawScope.bancoEMala(by: Float) {
    elipse(70f, by + 2, 48f, 5f, Color.Black.copy(alpha = 0.3f))
    for (k in 0 until 3) rr(28f, by - 34 + k * 7, 84f, 5f, 2f, Color(0xFF6B4A33))
    rr(28f, by - 16, 84f, 6f, 2f, Color(0xFF7A5638))
    listOf(34f, 102f).forEach { x -> ret(x, by - 12, 4f, 13f, Color(0xFF1B1633)); ret(x - 1, by - 36, 3f, 22f, Color(0xFF1B1633)) }
    elipse(150f, by + 2, 18f, 4f, Color.Black.copy(alpha = 0.3f))
    rr(136f, by - 24, 30f, 25f, 4f, Brush.horizontalGradient(listOf(Color(0xFFA8402F), Color(0xFFD9634A), Color(0xFF8E3426)), startX = 136f, endX = 166f))
    drawRoundRect(Color(0xFF3A2420), Offset(145f, by - 30), Size(12f, 7f), CornerRadius(3f), style = Stroke(2.5f))
    ret(141f, by - 24, 2.5f, 25f, Color(0xFFE8B04A)); ret(159f, by - 24, 2.5f, 25f, Color(0xFFE8B04A))
    ret(138f, by - 21, 26f, 2f, Color.White.copy(alpha = 0.12f))
}

private fun DrawScope.fumaca(t: Float, x0: Float, base: Float) {
    for (f in FUMACA) {
        val idade = t - f.nasce
        if (idade < 0 || idade > 2.6f) continue
        val ox = 98 + tremX(f.nasce) + 150; val oy = base - 74
        val u = idade / 2.6f
        val x = ox - idade * 14 + f.lado * 20 * u; val y = oy - idade * 46 - u * u * 30
        val r = (7 + idade * 16) * f.tam
        val al = 0.55f * (1 - u) * min(1f, idade * 6)
        drawCircle(Brush.radialGradient(0f to Color(0xFFF5F0FA).copy(alpha = al), 0.6f to Color(0xFFD2CDE1).copy(alpha = al * 0.7f), 1f to Color(0x00C8C3DC),
            center = Offset(x - r * 0.3f, y - r * 0.3f), radius = r * 1.3f), r, Offset(x, y))
    }
    if (t > 0.25f && t < 1.5f) {
        val u = (t - 0.25f) / 1.25f
        for (k in 0 until 5) drawCircle(Color.White.copy(alpha = 0.35f * (1 - u)), 4f + k * 3 + u * 8, Offset(x0 + 122 - k * 5 - u * 18, base - 66 - k * 7 - u * 14))
    }
}

private fun DrawScope.roda(x: Float, y: Float, r: Float, ang: Float, cor: Color) {
    drawCircle(Color(0xFF18142A), r, Offset(x, y))
    drawCircle(cor, r - 1.5f, Offset(x, y), style = Stroke(2f))
    for (k in 0 until 8) { val a = ang + k * PI.toFloat() / 4; drawLine(cor, Offset(x, y), Offset(x + cos(a) * (r - 2), y + sin(a) * (r - 2)), 1.2f) }
    drawCircle(cor, r * 0.22f, Offset(x, y))
}

private fun DrawScope.vagao(x: Float, base: Float, w: Float, corA: Color, corB: Color, janelas: Int) {
    val h = 40f; val y = base - 12 - h
    rr(x, y, w, h, 4f, Brush.verticalGradient(0f to corB, 0.15f to corA, 1f to lerp(corA, Color.Black, 0.35f), startY = y, endY = y + h))
    rr(x - 2, y - 6, w + 4, 8f, 4f, Color(0xFF2A1F2A))
    ret(x, y + h - 10, w, 2f, Color(0xFFE8B04A))
    for (i in 0 until janelas) {
        val jx = x + 8 + i * (w - 16) / janelas; val jw = (w - 16) / janelas - 6
        rr(jx, y + 8, jw, 16f, 2f, Brush.verticalGradient(listOf(Color(0xFFFFE7A8), Color(0xFFF2B660)), startY = y + 8, endY = y + 24))
    }
    ret(x + 4, base - 12, w - 8, 4f, Color(0xFF18142A))
}

private fun DrawScope.trem(x0: Float, base: Float, dx: Float) {
    val ang = dx / 9
    vagao(x0 - 94, base, 86f, Color(0xFFB5453A), Color(0xFFD9695A), 3)
    listOf(x0 - 82, x0 - 24).forEach { roda(it, base - 7, 7f, ang * 1.6f, Color(0xFF8B8FA8)) }
    ret(x0 - 10, base - 18, 12f, 3f, Color(0xFF18142A))
    val lx = x0
    // cabine
    rr(lx, base - 66, 46f, 54f, 3f, Brush.verticalGradient(listOf(Color(0xFF2A3870), Color(0xFF141B40)), startY = base - 70, endY = base - 12))
    rr(lx - 4, base - 72, 54f, 8f, 4f, Color(0xFF2A1F2A))
    rr(lx + 10, base - 58, 24f, 20f, 3f, Brush.verticalGradient(listOf(Color(0xFFFFE7A8), Color(0xFFF2B660)), startY = base - 58, endY = base - 38))
    drawLine(Color(0xFF141B40), Offset(lx + 22, base - 58), Offset(lx + 22, base - 38), 2f)
    // caldeira
    val cald = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(lx + 44, base - 52, lx + 130, base - 16, CornerRadius(3f), CornerRadius(16f), CornerRadius(16f), CornerRadius(3f))) }
    drawPath(cald, Brush.verticalGradient(0f to Color(0xFF5B6BB8), 0.3f to Color(0xFF2F3C7E), 1f to Color(0xFF141B40), startY = base - 54, endY = base - 18))
    listOf(lx + 60, lx + 88, lx + 114).forEach { ret(it, base - 52, 3f, 36f, Color(0xFFE8B04A)) }
    ret(lx + 46, base - 47, 80f, 3f, Color.White.copy(alpha = 0.18f))
    // frente e farol
    drawArc(Color(0xFF1B1633), -90f, 180f, true, Offset(lx + 115, base - 49), Size(30f, 30f))
    drawPath(Path().apply { moveTo(lx + 136, base - 44); lineTo(lx + 230, base - 64); lineTo(lx + 230, base - 24); close() },
        Brush.radialGradient(listOf(Color(0x99FFE6A0), Color(0x00FFE6A0)), center = Offset(lx + 136, base - 44), radius = 40f))
    drawCircle(Color(0xFFFFE9B0), 4f, Offset(lx + 137, base - 44))
    drawPath(Path().apply { moveTo(lx + 128, base - 16); lineTo(lx + 148, base - 4); lineTo(lx + 128, base - 4); close() }, Color(0xFF3A3550))
    // chaminé, domo e apito
    drawPath(Path().apply { moveTo(lx + 143, base - 52); lineTo(lx + 139, base - 74); lineTo(lx + 161, base - 74); lineTo(lx + 157, base - 52); close() },
        Brush.horizontalGradient(listOf(Color(0xFF141B40), Color(0xFF3A4A8E), Color(0xFF141B40)), startX = lx + 142, endX = lx + 158))
    ret(lx + 137, base - 77, 26f, 4f, Color(0xFFE8B04A))
    drawArc(Color(0xFFE8B04A), 180f, 180f, true, Offset(lx + 86, base - 61), Size(20f, 14f))
    ret(lx + 120, base - 62, 4f, 10f, Color(0xFFC8922E))
    // chassi e rodas
    ret(lx - 2, base - 16, 134f, 5f, Color(0xFF18142A))
    roda(lx + 20, base - 8, 8f, ang * 1.4f, Color(0xFF8B8FA8))
    roda(lx + 62, base - 13, 13f, ang, Color(0xFFC8922E)); roda(lx + 96, base - 13, 13f, ang, Color(0xFFC8922E))
    roda(lx + 124, base - 7, 7f, ang * 1.8f, Color(0xFF8B8FA8))
    val b1 = Offset(lx + 62 + cos(ang) * 7, base - 13 + sin(ang) * 7); val b2 = Offset(lx + 96 + cos(ang) * 7, base - 13 + sin(ang) * 7)
    drawLine(Color(0xFFD9DBE6), b1, b2, 3f, StrokeCap.Round)
    drawLine(Color(0xFFD9DBE6), b2, Offset(lx + 128, base - 22), 3f, StrokeCap.Round)
}
