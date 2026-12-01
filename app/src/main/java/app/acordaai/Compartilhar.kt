package app.acordaai

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

/** Gera uma imagem vertical (formato Stories) da estante pra compartilhar. */
object CompartilharEstante {
    private const val W = 1080
    private const val H = 1920

    fun gerar(ctx: Context, largCont: Float, altCont: Float, terminados: Int, pintar: (DrawScope) -> Unit): File {
        // 1) desenha a estante inteira numa imagem
        val maxW = 960f; val maxH = 1380f
        val esc = minOf(maxW / largCont, maxH / altCont)
        val ew = (largCont * esc).toInt().coerceAtLeast(1); val eh = (altCont * esc).toInt().coerceAtLeast(1)
        val est = ImageBitmap(ew, eh)
        CanvasDrawScope().draw(Density(ctx.resources.displayMetrics.density), LayoutDirection.Ltr,
            androidx.compose.ui.graphics.Canvas(est), Size(ew.toFloat(), eh.toFloat())) {
            scale(esc, esc, androidx.compose.ui.geometry.Offset.Zero) { pintar(this) }
        }

        // 2) monta o cartão
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        val fundo = Paint().apply { shader = LinearGradient(0f, 0f, 0f, H.toFloat(), intArrayOf(0xFF1E2A6E.toInt(), 0xFF141A4A.toInt(), 0xFF0B0F2E.toInt()), null, Shader.TileMode.CLAMP) }
        c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), fundo)
        val estrela = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
        for (i in 0 until 110) {
            estrela.alpha = 50 + (i * 37) % 140
            c.drawCircle(((i * 397) % W).toFloat(), ((i * 211) % H).toFloat(), if (i % 4 == 0) 2.6f else 1.4f, estrela)
        }
        val serif = try { androidx.core.content.res.ResourcesCompat.getFont(ctx, R.font.libre_baskerville) } catch (_: Throwable) { null } ?: Typeface.SERIF
        val titulo = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; textSize = 92f; typeface = Typeface.create(serif, Typeface.BOLD); textAlign = Paint.Align.CENTER }
        val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFB547.toInt(); textSize = 44f; typeface = serif; textAlign = Paint.Align.CENTER }
        val topo = (H - eh) / 2f - 40f
        val tY = (topo - 70f).coerceAtLeast(150f)
        c.drawText("Minha estante", W / 2f, tY - 60f, titulo)
        c.drawText(if (terminados == 1) "1 livro terminado 📚" else "$terminados livros terminados 📚", W / 2f, tY + 6f, sub)

        val x0 = (W - ew) / 2f; val y0 = maxOf(topo, tY + 60f)
        val r = RectF(x0, y0, x0 + ew, y0 + eh)
        val sombra = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66000000; maskFilter = android.graphics.BlurMaskFilter(40f, android.graphics.BlurMaskFilter.Blur.NORMAL) }
        c.drawRoundRect(RectF(r.left, r.top + 24f, r.right, r.bottom + 24f), 44f, 44f, sombra)
        c.save()
        c.clipPath(Path().apply { addRoundRect(r, 44f, 44f, Path.Direction.CW) })
        c.drawBitmap(est.asAndroidBitmap(), x0, y0, Paint(Paint.FILTER_BITMAP_FLAG))
        c.restore()
        val borda = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4f; color = 0x66FFB547 }
        c.drawRoundRect(r, 44f, 44f, borda)

        // 3) assinatura
        val selo = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26FFFFFF }
        val marca = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; textSize = 38f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
        val link = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCCFFF4DC.toInt(); textSize = 30f; textAlign = Paint.Align.CENTER }
        val yM = minOf(H - 150f, r.bottom + 120f)
        c.drawRoundRect(RectF(W / 2f - 300f, yM - 58f, W / 2f + 300f, yM + 66f), 62f, 62f, selo)
        c.drawText("📍 Feito no Acorda Aí", W / 2f, yM - 4f, marca)
        c.drawText("lksbravos.github.io/Acorda-ai", W / 2f, yM + 42f, link)

        val pasta = File(ctx.cacheDir, "compartilhar").apply { mkdirs() }
        val f = File(pasta, "minha-estante.png")
        FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return f
    }

    fun abrir(ctx: Context, f: File) {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".arquivos", f)
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "Olha minha estante no Acorda Aí 📚🐈 ${Grupos.SITE}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(i, "Compartilhar estante").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
