package br.lucas.acordaai

import android.content.Context
import android.content.Intent
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class Membro(
    val nome: String,
    val minSemana: Int,
    val minTotal: Int,
    val livro: String,
    val sequencia: Int,
    val atualizado: Long,
    val eu: Boolean = false
)

data class Grupo(val id: String, val nome: String, val membros: List<Membro>)

/**
 * Grupos de leitura sem servidor: cada pessoa envia o próprio progresso por um link
 * (no grupo do WhatsApp, por exemplo). Quem abre o link atualiza o placar no próprio app.
 */
object Grupos {
    const val SITE = "https://lksbravos.github.io/Acorda-ai"

    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("grupos", Context.MODE_PRIVATE)

    fun meuNome(ctx: Context) = sp(ctx).getString("nome", "") ?: ""
    fun definirNome(ctx: Context, n: String) { sp(ctx).edit().putString("nome", n.trim()).apply(); LeituraBus.mudou() }

    fun grupos(ctx: Context): List<Grupo> {
        val arr = JSONArray(sp(ctx).getString("lista", "[]"))
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val m = o.getJSONArray("m")
            Grupo(o.getString("id"), o.getString("nome"), (0 until m.length()).map { j ->
                val x = m.getJSONObject(j)
                Membro(x.getString("n"), x.optInt("ms"), x.optInt("mt"), x.optString("l"), x.optInt("s"), x.optLong("ts"))
            })
        }
    }

    private fun salvar(ctx: Context, lista: List<Grupo>) {
        val arr = JSONArray()
        lista.forEach { g ->
            val m = JSONArray()
            g.membros.filter { !it.eu }.forEach {
                m.put(JSONObject().put("n", it.nome).put("ms", it.minSemana).put("mt", it.minTotal).put("l", it.livro).put("s", it.sequencia).put("ts", it.atualizado))
            }
            arr.put(JSONObject().put("id", g.id).put("nome", g.nome).put("m", m))
        }
        sp(ctx).edit().putString("lista", arr.toString()).apply()
        LeituraBus.mudou()
    }

    fun criar(ctx: Context, nome: String): Grupo {
        val g = Grupo(UUID.randomUUID().toString().take(8), nome.trim().ifEmpty { "Clube de leitura" }, emptyList())
        salvar(ctx, grupos(ctx) + g)
        return g
    }

    fun sair(ctx: Context, id: String) = salvar(ctx, grupos(ctx).filter { it.id != id })

    fun eu(ctx: Context): Membro {
        val ultimo = Biblioteca.livros(ctx).maxByOrNull { it.lidoEm }?.takeIf { it.lidoEm > 0 }
        return Membro(
            meuNome(ctx).ifEmpty { "Eu" }, Biblioteca.minutosSemana(ctx), Biblioteca.totalMinutos(ctx),
            ultimo?.titulo ?: "", Biblioteca.sequencia(ctx), System.currentTimeMillis(), eu = true
        )
    }

    /** Placar com você incluído, ordenado pelos minutos da semana. */
    fun placar(ctx: Context, g: Grupo): List<Membro> =
        (g.membros.filter { it.nome != meuNome(ctx) } + eu(ctx)).sortedByDescending { it.minSemana }

    fun link(ctx: Context, g: Grupo): String {
        val e = eu(ctx)
        val o = JSONObject()
            .put("g", g.id).put("gn", g.nome).put("n", e.nome).put("ms", e.minSemana)
            .put("mt", e.minTotal).put("l", e.livro).put("s", e.sequencia).put("ts", e.atualizado)
        val d = Base64.encodeToString(o.toString().toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        return "$SITE/g.html#$d"
    }

    fun convite(ctx: Context, g: Grupo): Intent {
        val e = eu(ctx)
        val texto = "📚 Bora ler junto? Entra no grupo de leitura \"${g.nome}\" no Acorda Aí! " +
            "Essa semana já li ${formatarDuracao(e.minSemana)}. Toca aqui pra entrar e ver o placar:\n${link(ctx, g)}"
        return Intent.createChooser(
            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto),
            "Convidar para o grupo"
        )
    }

    fun progresso(ctx: Context, g: Grupo): Intent {
        val e = eu(ctx)
        val livro = if (e.livro.isNotEmpty()) " lendo \"${e.livro}\"" else ""
        val texto = "📖 ${e.nome}: ${formatarDuracao(e.minSemana)} de leitura essa semana$livro" +
            (if (e.sequencia > 1) " · 🔥 ${e.sequencia} dias seguidos" else "") +
            ". Toca pra atualizar o placar do \"${g.nome}\":\n${link(ctx, g)}"
        return Intent.createChooser(
            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto),
            "Enviar meu progresso"
        )
    }

    /** Recebe o link de um amigo. Devolve uma mensagem para mostrar. */
    fun importar(ctx: Context, dados: String): String? {
        return try {
            val json = String(Base64.decode(dados, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING))
            val o = JSONObject(json)
            val gid = o.getString("g")
            val nome = o.getString("n")
            val m = Membro(nome, o.optInt("ms"), o.optInt("mt"), o.optString("l"), o.optInt("s"), o.optLong("ts"))
            val lista = grupos(ctx).toMutableList()
            val i = lista.indexOfFirst { it.id == gid }
            val novo = i < 0
            val g = if (novo) Grupo(gid, o.optString("gn", "Clube de leitura"), emptyList()) else lista[i]
            if (nome == meuNome(ctx)) return "Esse link é seu mesmo 🙂"
            val antigo = g.membros.firstOrNull { it.nome == nome }
            if (antigo != null && antigo.atualizado > m.atualizado) return "Você já tem um progresso mais novo de $nome."
            val atualizado = g.copy(membros = g.membros.filter { it.nome != nome } + m)
            if (novo) lista += atualizado else lista[i] = atualizado
            salvar(ctx, lista)
            if (novo) "Você entrou no grupo \"${g.nome}\"!" else "Placar do \"${g.nome}\" atualizado com $nome."
        } catch (_: Exception) {
            "Esse link de grupo não é válido."
        }
    }
}

fun formatarDuracao(min: Int): String = when {
    min < 60 -> "$min min"
    min % 60 == 0 -> "${min / 60}h"
    else -> "${min / 60}h${(min % 60).toString().padStart(2, '0')}"
}
