package br.lucas.acordaai

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import android.text.Html
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.net.URLDecoder
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream

data class Livro(
    val id: String,
    val uri: String,
    val titulo: String,
    val tipo: String, // pdf | epub | txt
    val posicao: Int = 0,
    val total: Int = 0,
    val segundos: Int = 0,
    val adicionadoEm: Long = System.currentTimeMillis(),
    val lidoEm: Long = 0,
    val terminado: Long = 0
) {
    val progresso: Float get() = if (total > 1) (posicao.toFloat() / (total - 1)).coerceIn(0f, 1f) else 0f

    fun json() = JSONObject()
        .put("id", id).put("uri", uri).put("titulo", titulo).put("tipo", tipo)
        .put("posicao", posicao).put("total", total).put("segundos", segundos)
        .put("adicionadoEm", adicionadoEm).put("lidoEm", lidoEm).put("terminado", terminado)

    companion object {
        fun de(o: JSONObject) = Livro(
            o.getString("id"), o.getString("uri"), o.getString("titulo"), o.getString("tipo"),
            o.optInt("posicao"), o.optInt("total"), o.optInt("segundos"),
            o.optLong("adicionadoEm"), o.optLong("lidoEm"), o.optLong("terminado")
        )
    }
}

data class Sessao(val livroId: String, val titulo: String, val inicio: Long, val segundos: Int, val paginas: Int = 0)

object LeituraBus {
    val versao = MutableStateFlow(0)
    fun mudou() { versao.value = versao.value + 1 }
}

object Biblioteca {
    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("leitura", Context.MODE_PRIVATE)

    fun livros(ctx: Context): List<Livro> {
        val arr = JSONArray(sp(ctx).getString("livros", "[]"))
        return (0 until arr.length()).map { Livro.de(arr.getJSONObject(it)) }
            .sortedByDescending { maxOf(it.lidoEm, it.adicionadoEm) }
    }

    private fun salvar(ctx: Context, lista: List<Livro>) {
        val arr = JSONArray(); lista.forEach { arr.put(it.json()) }
        sp(ctx).edit().putString("livros", arr.toString()).apply()
        LeituraBus.mudou()
    }

    fun livro(ctx: Context, id: String) = livros(ctx).firstOrNull { it.id == id }

    fun atualizar(ctx: Context, l: Livro) = salvar(ctx, livros(ctx).map { if (it.id == l.id) l else it })

    fun remover(ctx: Context, id: String) {
        livros(ctx).firstOrNull { it.id == id }?.let {
            try { ctx.contentResolver.releasePersistableUriPermission(Uri.parse(it.uri), Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
        }
        capa(ctx, id).delete()
        salvar(ctx, livros(ctx).filter { it.id != id })
    }

    /** Livro de papel: só guarda o nome (e páginas, se a pessoa informar). */
    fun adicionarFisico(ctx: Context, titulo: String): Livro {
        livros(ctx).firstOrNull { it.tipo == "fisico" && it.titulo.equals(titulo.trim(), ignoreCase = true) }?.let { return it }
        val l = Livro(UUID.randomUUID().toString().take(12), "", titulo.trim(), "fisico")
        salvar(ctx, listOf(l) + livros(ctx))
        return l
    }

    fun capa(ctx: Context, id: String) = File(File(ctx.filesDir, "capas").apply { mkdirs() }, "$id.png")

    /** Adiciona um arquivo (roda em segundo plano). */
    /** Sem Plus, a estante guarda até 3 livros em andamento. */
    fun podeAdicionar(ctx: Context): Boolean =
        Plus.ativo.value || livros(ctx).count { it.terminado == 0L } < Plus.LIMITE_ESTANTE

    fun marcarTerminado(ctx: Context, id: String, sim: Boolean = true) {
        livro(ctx, id)?.let { atualizar(ctx, it.copy(terminado = if (sim) System.currentTimeMillis() else 0L)) }
    }

    fun adicionar(ctx: Context, uri: Uri) {
        val app = ctx.applicationContext
        Thread {
            try {
                val nome = nomeArquivo(app, uri)
                val ext = nome.substringAfterLast('.', "").lowercase()
                val mime = app.contentResolver.getType(uri) ?: ""
                val tipo = when {
                    ext == "pdf" || mime.contains("pdf") -> "pdf"
                    ext == "epub" || mime.contains("epub") -> "epub"
                    else -> "txt"
                }
                val id = UUID.randomUUID().toString().take(12)
                var titulo = nome.substringBeforeLast('.').replace('_', ' ').trim().ifEmpty { "Livro" }
                var total = 0
                when (tipo) {
                    "pdf" -> PdfDoc(app, uri).use { d ->
                        total = d.paginas
                        if (total > 0) {
                            val bmp = d.render(0, 320)
                            FileOutputStream(capa(app, id)).use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }
                            bmp.recycle()
                        }
                    }
                    else -> {
                        val t = Texto.carregar(app, uri, tipo)
                        total = t.paragrafos.size
                        t.titulo?.let { if (it.isNotBlank()) titulo = it }
                    }
                }
                salvar(app, listOf(Livro(id, uri.toString(), titulo, tipo, total = total)) + livros(app))
            } catch (e: Exception) {
                ErroBus.msg.value = "Não consegui abrir esse arquivo. Use PDF, EPUB ou TXT."
            }
        }.start()
    }

    private fun nomeArquivo(ctx: Context, uri: Uri): String {
        try {
            ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) return c.getString(0) ?: "Livro"
            }
        } catch (_: Exception) {}
        return uri.lastPathSegment ?: "Livro"
    }

    // ---------- sessões e estatísticas ----------

    fun sessoes(ctx: Context): List<Sessao> {
        val arr = JSONArray(sp(ctx).getString("sessoes", "[]"))
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Sessao(o.getString("l"), o.optString("t"), o.getLong("i"), o.getInt("s"), o.optInt("p"))
        }
    }

    fun registrarSessao(ctx: Context, livroId: String, segundos: Int, posicao: Int) {
        val l = livro(ctx, livroId) ?: return
        val pags = if (l.tipo == "pdf" || l.tipo == "fisico") (posicao - l.posicao).coerceIn(0, 2000) else 0
        val todas = (sessoes(ctx) + Sessao(livroId, l.titulo, System.currentTimeMillis() - segundos * 1000L, segundos, pags)).takeLast(1500)
        val arr = JSONArray()
        todas.forEach { arr.put(JSONObject().put("l", it.livroId).put("t", it.titulo).put("i", it.inicio).put("s", it.segundos).put("p", it.paginas)) }
        sp(ctx).edit().putString("sessoes", arr.toString()).apply()
        atualizar(ctx, l.copy(segundos = l.segundos + segundos, lidoEm = System.currentTimeMillis(), posicao = posicao))
    }

    private fun dia(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()

    /** Minutos por dia nos últimos 7 dias (o último é hoje). */
    fun ultimos7Dias(ctx: Context): List<Pair<String, Int>> {
        val hoje = LocalDate.now()
        val porDia = sessoes(ctx).groupBy { dia(it.inicio) }.mapValues { (_, v) -> v.sumOf { it.segundos } }
        return (6 downTo 0).map { i ->
            val d = hoje.minusDays(i.toLong())
            val rot = if (i == 0) "hoje" else d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale("pt", "BR")).take(3)
            rot to ((porDia[d] ?: 0) / 60)
        }
    }

    fun minutosSemana(ctx: Context) = ultimos7Dias(ctx).sumOf { it.second }

    fun sequencia(ctx: Context): Int {
        val dias = sessoes(ctx).filter { it.segundos >= 60 }.map { dia(it.inicio) }.toSet()
        var d = LocalDate.now()
        if (d !in dias) d = d.minusDays(1)
        var n = 0
        while (d in dias) { n++; d = d.minusDays(1) }
        return n
    }

    fun totalMinutos(ctx: Context) = sessoes(ctx).sumOf { it.segundos } / 60

    var Context.metaDiaria: Int
        get() = sp(this).getInt("meta", 30)
        set(v) { sp(this).edit().putInt("meta", v).apply(); LeituraBus.mudou() }

    fun meta(ctx: Context) = ctx.metaDiaria
    fun definirMeta(ctx: Context, m: Int) { ctx.metaDiaria = m }
}

object ErroBus { val msg = MutableStateFlow<String?>(null) }

/** PDF usando o leitor nativo do Android. */
class PdfDoc(ctx: Context, uri: Uri) : Closeable {
    private val pfd = ctx.contentResolver.openFileDescriptor(uri, "r") ?: throw IllegalStateException("sem arquivo")
    private val renderer = PdfRenderer(pfd)
    private val trava = Any()
    val paginas: Int get() = renderer.pageCount

    fun proporcao(i: Int): Float = synchronized(trava) {
        renderer.openPage(i).use { it.height.toFloat() / it.width.coerceAtLeast(1) }
    }

    fun render(i: Int, largura: Int): Bitmap = synchronized(trava) {
        renderer.openPage(i).use { p ->
            val h = (largura * p.height.toFloat() / p.width.coerceAtLeast(1)).toInt().coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(largura, h, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(AColor.WHITE)
            p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bmp
        }
    }

    override fun close() {
        synchronized(trava) {
            try { renderer.close() } catch (_: Exception) {}
            try { pfd.close() } catch (_: Exception) {}
        }
    }
}

/** EPUB e TXT viram uma lista de parágrafos. */
class Texto(val titulo: String?, val paragrafos: List<String>) {
    companion object {
        private val cache = HashMap<String, Texto>()

        fun carregar(ctx: Context, uri: Uri, tipo: String): Texto {
            cache[uri.toString()]?.let { return it }
            val t = if (tipo == "epub") epub(ctx, uri) else txt(ctx, uri)
            cache.clear(); cache[uri.toString()] = t
            return t
        }

        private fun txt(ctx: Context, uri: Uri): Texto {
            val bruto = ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
            val s = String(bruto, Charsets.UTF_8).let { if (it.contains('\uFFFD')) String(bruto, Charsets.ISO_8859_1) else it }
                .replace("\r\n", "\n")
            var partes = s.split(Regex("\n\\s*\n")).map { it.trim() }.filter { it.isNotEmpty() }
            if (partes.size < 3) partes = s.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
            return Texto(null, partes)
        }

        private fun atributo(tag: String, nome: String) =
            Regex("\\b$nome\\s*=\\s*[\"']([^\"']+)[\"']").find(tag)?.groupValues?.get(1)

        private fun epub(ctx: Context, uri: Uri): Texto {
            val arquivos = HashMap<String, ByteArray>()
            ZipInputStream(ctx.contentResolver.openInputStream(uri)!!).use { z ->
                var e = z.nextEntry
                while (e != null) {
                    if (!e.isDirectory) arquivos[e.name] = z.readBytes()
                    e = z.nextEntry
                }
            }
            val container = String(arquivos["META-INF/container.xml"] ?: error("epub inválido"))
            val opfPath = atributo(Regex("<rootfile\\b[^>]*>").find(container)?.value ?: "", "full-path") ?: error("sem opf")
            val opf = String(arquivos[opfPath] ?: error("sem opf"))
            val base = opfPath.substringBeforeLast('/', "")
            val titulo = Regex("(?s)<dc:title[^>]*>(.*?)</dc:title>").find(opf)?.groupValues?.get(1)?.trim()
            val manifesto = HashMap<String, String>()
            Regex("<item\\b[^>]*>").findAll(opf).forEach { m ->
                val id = atributo(m.value, "id"); val href = atributo(m.value, "href")
                if (id != null && href != null) manifesto[id] = href
            }
            val ordem = Regex("<itemref\\b[^>]*>").findAll(opf).mapNotNull { atributo(it.value, "idref") }.toList()
            val paragrafos = ArrayList<String>()
            for (idref in ordem) {
                val href = manifesto[idref] ?: continue
                val caminho = URLDecoder.decode((if (base.isEmpty()) href else "$base/$href").substringBefore('#'), "UTF-8")
                val bytes = arquivos[caminho] ?: continue
                val html = String(bytes)
                    .replace(Regex("(?is)<head.*?</head>"), "")
                    .replace(Regex("(?is)<(script|style)[^>]*>.*?</\\1>"), "")
                val texto = Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY).toString().replace("\uFFFC", "")
                texto.split(Regex("\n\\s*\n")).map { it.trim() }.filter { it.isNotEmpty() }.forEach { paragrafos += it }
            }
            if (paragrafos.isEmpty()) error("epub vazio")
            return Texto(titulo?.let { Html.fromHtml(it, Html.FROM_HTML_MODE_LEGACY).toString() }, paragrafos)
        }
    }
}
