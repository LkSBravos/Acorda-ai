package app.acordaai

import android.content.Context
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ======================= opções =======================

val FUNDOS_ESTANTE = listOf(
    "madeira" to "Madeira", "tijolo" to "Tijolinho", "listrado" to "Papel listrado",
    "azulejo" to "Azulejo português", "janela" to "Janela à noite", "musgo" to "Verde-musgo"
)
val PLANTAS_ESTANTE = listOf(
    "suculenta" to "Suculenta", "cacto" to "Cacto", "costela" to "Costela-de-adão",
    "espada" to "Espada-de-são-jorge", "violeta" to "Violeta", "orquidea" to "Orquídea", "girassol" to "Girassol",
    "anturio" to "Antúrio", "lavanda" to "Lavanda", "tulipas" to "Tulipas",
    "samambaia" to "Samambaia pendurada", "hera" to "Hera pendente"
)

private fun c(vararg h: Long) = h.map { Color(it) }
/** Cores de cada planta (nome da cor → cores usadas no desenho). A primeira é a padrão. */
val VARIANTES: Map<String, List<Pair<String, List<Color>>>> = mapOf(
    "suculenta" to listOf("Verde-água" to c(0xFFA8D8C0, 0xFF5E9E86), "Roxa" to c(0xFFC9A8E0, 0xFF7E5EA8), "Rosada" to c(0xFFF2C4C4, 0xFFC9787E)),
    "cacto" to listOf("Flor rosa" to c(0xFFFF7EB3, 0xFFFFC2DA), "Flor amarela" to c(0xFFFFD23F, 0xFFFFF1A8), "Flor vermelha" to c(0xFFE63946, 0xFFFF9AA2)),
    "violeta" to listOf("Roxa" to c(0xFF9B5DE5, 0xFFFFD23F), "Rosa" to c(0xFFFF7EB3, 0xFFFFE08A), "Branca" to c(0xFFF4F0FF, 0xFFFFD23F), "Azul" to c(0xFF5E7CE2, 0xFFFFE08A)),
    "orquidea" to listOf("Rosa" to c(0xFFFFB3D9, 0xFFE05FA8, 0xFF8E2C6B), "Branca" to c(0xFFFFFFFF, 0xFFE8DDF0, 0xFFB0508E), "Roxa" to c(0xFFD6A8FF, 0xFF8E44C9, 0xFF4A1F6E), "Amarela" to c(0xFFFFF1A8, 0xFFF5C842, 0xFFB0508E)),
    "girassol" to listOf("Amarelo" to c(0xFFFFE066, 0xFFF5A623), "Laranja" to c(0xFFFFB347, 0xFFE0701F), "Vermelho" to c(0xFFE8654A, 0xFFA8321E)),
    "anturio" to listOf("Vermelho" to c(0xFFFF7B85, 0xFFE63946), "Rosa" to c(0xFFFFB3C8, 0xFFE86A93), "Branco" to c(0xFFFFFFFF, 0xFFE2E2EA)),
    "lavanda" to listOf("Lilás" to c(0xFF9B7FE0, 0xFFB9A3F0), "Branca" to c(0xFFF2F0FA, 0xFFDAD5EA), "Rosa" to c(0xFFE88BC4, 0xFFF5B8DC)),
    "tulipas" to listOf("Misturadas" to c(0xFFFF5E78, 0xFFFFC93C, 0xFFFF8C42), "Vermelhas" to c(0xFFE63946, 0xFFD62839, 0xFFFF5E78), "Amarelas" to c(0xFFFFC93C, 0xFFFFE066, 0xFFF5A623), "Rosas" to c(0xFFFF8FB8, 0xFFFFB3D1, 0xFFE86A93))
)
fun coresDe(tipo: String, v: Int): List<Color> {
    val l = VARIANTES[tipo] ?: return listOf(Color.White, Color.White, Color.White)
    return l[v.coerceIn(0, l.size - 1)].second.let { it + List(3 - minOf(3, it.size)) { _ -> it.last() } }
}

/** O que qualquer pessoa pode usar sem o Plus. */
val GRATIS_ESTANTE = setOf("madeira", "listrado", "suculenta", "cacto", "violeta", "xicara", "aparador")
val OBJETOS_ESTANTE = listOf(
    "cordao" to "Cordão de luz", "retrato" to "Porta-retrato", "globo" to "Globo",
    "vela" to "Vela", "xicara" to "Xícara de café", "gato" to "Gatinho", "aparador" to "Aparador de livros"
)

/** Itens que ficam em cima da prateleira (os outros ficam pendurados). */
private val DE_PRATELEIRA = listOf("suculenta", "cacto", "violeta", "girassol", "costela", "orquidea", "espada", "anturio", "lavanda", "tulipas", "retrato", "globo", "vela", "xicara", "gato", "aparador")
private fun largura(t: String) = if (t == "costela" || t == "gato") 2 else 1

object DecoEstante {
    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("estante", Context.MODE_PRIVATE)
    fun fundo(ctx: Context) = sp(ctx).getString("fundo", "madeira") ?: "madeira"
    fun setFundo(ctx: Context, v: String) = sp(ctx).edit().putString("fundo", v).apply()
    fun itens(ctx: Context): Set<String> {
        // compatível com a opção antiga "plantas"
        val padrao = if (sp(ctx).getBoolean("plantas", true)) "suculenta,costela" else ""
        return (sp(ctx).getString("itens", padrao) ?: "").split(",").filter { it.isNotBlank() }.toSet()
    }
    fun variante(ctx: Context, tipo: String) = sp(ctx).getInt("cor:$tipo", 0)
    fun setVariante(ctx: Context, tipo: String, v: Int) = sp(ctx).edit().putInt("cor:$tipo", v).apply()
    fun pelagem(ctx: Context) = sp(ctx).getString("pelagem", "laranja") ?: "laranja"
    fun setPelagem(ctx: Context, v: String) = sp(ctx).edit().putString("pelagem", v).apply()
    fun roupa(ctx: Context) = sp(ctx).getString("roupa", "nada") ?: "nada"
    fun setRoupa(ctx: Context, v: String) = sp(ctx).edit().putString("roupa", v).apply()

    /** Onde a pessoa colocou cada coisa: chave → (prateleira, espaço). */
    fun posicoes(ctx: Context): Map<String, Pair<Int, Int>> = try {
        val o = org.json.JSONObject(sp(ctx).getString("posicoes", "{}") ?: "{}")
        o.keys().asSequence().associateWith { k -> o.getString(k).split(",").let { it[0].toInt() to it[1].toInt() } }
    } catch (_: Exception) { emptyMap() }
    fun salvarPosicoes(ctx: Context, m: Map<String, Pair<Int, Int>>) {
        val o = org.json.JSONObject(); m.forEach { (k, v) -> o.put(k, "${v.first},${v.second}") }
        sp(ctx).edit().putString("posicoes", o.toString()).apply()
    }
    /** Pendurados: chave → (prateleira ou -1 pro teto, posição horizontal de 0 a 1). */
    fun pendurados(ctx: Context): Map<String, Pair<Int, Float>> = try {
        val o = org.json.JSONObject(sp(ctx).getString("pendurados", "{}") ?: "{}")
        o.keys().asSequence().associateWith { k -> o.getString(k).split(",").let { it[0].toInt() to it[1].toFloat() } }
    } catch (_: Exception) { emptyMap() }
    fun salvarPendurados(ctx: Context, m: Map<String, Pair<Int, Float>>) {
        val o = org.json.JSONObject(); m.forEach { (k, v) -> o.put(k, "${v.first},${v.second}") }
        sp(ctx).edit().putString("pendurados", o.toString()).apply()
    }
    fun arrumarDeNovo(ctx: Context) = sp(ctx).edit().remove("posicoes").remove("pendurados").apply()

    fun alternar(ctx: Context, id: String) {
        val s = itens(ctx).toMutableSet(); if (!s.add(id)) s.remove(id)
        sp(ctx).edit().putString("itens", s.joinToString(",")).apply()
    }
}

// ======================= arrumação =======================

data class ItemEstante(val tipo: String, val livro: Livro?, val slots: Int) {
    val chave: String get() = livro?.let { "l:" + it.id } ?: "e:$tipo"
}
data class Posicao(val prateleira: Int, val slot: Int, val item: ItemEstante)

/**
 * Coloca livros e enfeites nas prateleiras. Quem tem lugar salvo (a pessoa arrastou) fica lá;
 * o resto ocupa os espaços livres, com os enfeites intercalados entre os livros.
 */
fun arrumarEstante(livros: List<Livro>, enfeites: Set<String>, porPrateleira: Int, salvas: Map<String, Pair<Int, Int>> = emptyMap()): List<Posicao> {
    val chao = DE_PRATELEIRA.filter { it in enfeites }
    val fila = ArrayList<ItemEstante>()
    var di = 0
    livros.forEachIndexed { i, l ->
        fila += ItemEstante("livro", l, 1)
        if ((i + 1) % 5 == 0 && di < chao.size) { fila += ItemEstante(chao[di], null, largura(chao[di])); di++ }
    }
    while (di < chao.size) { fila += ItemEstante(chao[di], null, largura(chao[di])); di++ }
    val ocupado = HashSet<Pair<Int, Int>>()
    fun livre(p: Int, s: Int, n: Int) = s >= 0 && s + n <= porPrateleira && p >= 0 && (0 until n).none { (p to s + it) in ocupado }
    fun ocupar(p: Int, s: Int, n: Int) = repeat(n) { ocupado += p to s + it }
    val res = ArrayList<Posicao>()
    val resto = ArrayList<ItemEstante>()
    for (it in fila) {
        val sv = salvas[it.chave]
        if (sv != null && livre(sv.first, sv.second, it.slots)) { ocupar(sv.first, sv.second, it.slots); res += Posicao(sv.first, sv.second, it) } else resto += it
    }
    var p = 0; var s = 0
    for (it in resto) {
        while (!livre(p, s, it.slots)) { s++; if (s + it.slots > porPrateleira) { p++; s = 0 } }
        ocupar(p, s, it.slots); res += Posicao(p, s, it); s += it.slots
    }
    return res
}

// ======================= fundos =======================

fun DrawScope.fundoEstante(estilo: String, x: Float, y: Float, w: Float, h: Float, d: Float) {
    when (estilo) {
        "tijolo" -> {
            drawRect(Color(0xFF4A2A22), Offset(x, y), Size(w, h))
            val bh = 11 * d; val bw = 30 * d
            var linha = 0; var yy = y
            var s = 17L
            fun r(): Float { s = s * 16807 % 2147483647; return (s / 2147483647.0).toFloat() }
            while (yy < y + h) {
                var xx = x - (if (linha % 2 == 0) 0f else bw / 2)
                while (xx < x + w) {
                    val c = lerp(Color(0xFF8A4A36), Color(0xFF6E3A2C), r())
                    drawRoundRect(Brush.verticalGradient(listOf(lerp(c, Color.White, 0.1f), lerp(c, Color.Black, 0.15f)), startY = yy, endY = yy + bh),
                        Offset(xx + 1.2f * d, yy + 1.2f * d), Size(bw - 2.4f * d, bh - 2.4f * d), CornerRadius(1.5f * d))
                    xx += bw
                }
                yy += bh; linha++
            }
            drawRect(Color.Black.copy(alpha = 0.35f), Offset(x, y), Size(w, h))
        }
        "listrado" -> {
            drawRect(Color(0xFF2A3558), Offset(x, y), Size(w, h))
            var xx = x; var k = 0
            while (xx < x + w) {
                if (k % 2 == 0) drawRect(Color(0xFF34416B), Offset(xx, y), Size(14 * d, h))
                drawLine(Color(0xFFC8A45A).copy(alpha = 0.35f), Offset(xx, y), Offset(xx, y + h), 0.7f * d)
                xx += 14 * d; k++
            }
            drawRect(Color.Black.copy(alpha = 0.25f), Offset(x, y), Size(w, h))
        }
        "azulejo" -> {
            val t = 26 * d
            drawRect(Color(0xFFDDE5F2), Offset(x, y), Size(w, h))
            var yy = y
            while (yy < y + h) {
                var xx = x
                while (xx < x + w) {
                    val c = Offset(xx + t / 2, yy + t / 2); val azul = Color(0xFF2F5EA8)
                    drawRect(azul.copy(alpha = 0.9f), Offset(xx, yy), Size(t, t), style = Stroke(0.6f * d))
                    val losango = Path().apply { moveTo(c.x, yy + 3 * d); lineTo(xx + t - 3 * d, c.y); lineTo(c.x, yy + t - 3 * d); lineTo(xx + 3 * d, c.y); close() }
                    drawPath(losango, azul, style = Stroke(1.4f * d))
                    drawCircle(azul, 3 * d, c)
                    listOf(Offset(xx, yy), Offset(xx + t, yy), Offset(xx, yy + t), Offset(xx + t, yy + t)).forEach { drawCircle(azul, 4 * d, it, style = Stroke(1.1f * d)) }
                    xx += t
                }
                yy += t
            }
            drawRect(Color(0xFF0B1026).copy(alpha = 0.45f), Offset(x, y), Size(w, h))
        }
        "janela" -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF0E1A48), Color(0xFF2A2060), Color(0xFF4A2A5A)), startY = y, endY = y + h), Offset(x, y), Size(w, h))
            var s = 5L
            fun r(): Float { s = s * 16807 % 2147483647; return (s / 2147483647.0).toFloat() }
            repeat((w * h / (900 * d * d)).toInt().coerceIn(30, 220)) { drawCircle(Color.White.copy(alpha = 0.3f + r() * 0.6f), (0.6f + r() * 1.3f) * d, Offset(x + r() * w, y + r() * h)) }
            drawCircle(Color(0xFFFFF1CC), 22 * d, Offset(x + w * 0.78f, y + 40 * d)); drawCircle(Color(0xFF15204F), 20 * d, Offset(x + w * 0.78f + 9 * d, y + 35 * d))
            // caixilhos da janela
            val mad = Color(0xFF3A2A22)
            drawRect(mad, Offset(x + w / 2 - 3 * d, y), Size(6 * d, h)); var yy = y + 120 * d
            while (yy < y + h) { drawRect(mad, Offset(x, yy), Size(w, 4 * d)); yy += 150 * d }
            drawRect(Color.Black.copy(alpha = 0.15f), Offset(x, y), Size(w, h))
        }
        "musgo" -> {
            drawRect(Color(0xFF26331F), Offset(x, y), Size(w, h))
            var yy = y; var lin = 0
            while (yy < y + h) {
                var xx = x + (if (lin % 2 == 0) 0f else 14 * d)
                while (xx < x + w) {
                    val c = Offset(xx, yy)
                    for (k in 0 until 4) rotate(k * 90f, c) { drawOval(Color(0xFF3A4A2E), Offset(c.x - 2.5f * d, c.y - 9 * d), Size(5 * d, 8 * d)) }
                    xx += 28 * d
                }
                yy += 24 * d; lin++
            }
            drawRect(Color.Black.copy(alpha = 0.2f), Offset(x, y), Size(w, h))
        }
        else -> {} // madeira: desenhado pela estante
    }
}

// ======================= enfeites de prateleira =======================

private fun DrawScope.vaso(x: Float, base: Float, w: Float, h: Float, c1: Color, c2: Color, d: Float) {
    drawOval(Color.Black.copy(alpha = 0.3f), Offset(x - 1 * d, base - 2.5f * d), Size(w + 2 * d, 5 * d))
    val p = Path().apply { moveTo(x + w * 0.06f, base - h); lineTo(x + w * 0.94f, base - h); lineTo(x + w * 0.82f, base); lineTo(x + w * 0.18f, base); close() }
    drawPath(p, Brush.horizontalGradient(listOf(lerp(c1, Color.Black, 0.25f), c1, c2, lerp(c1, Color.Black, 0.2f)), startX = x, endX = x + w))
    drawRoundRect(Brush.horizontalGradient(listOf(c1, c2, c1), startX = x, endX = x + w), Offset(x - 1 * d, base - h - 3 * d), Size(w + 2 * d, 4 * d), CornerRadius(1.5f * d))
    drawOval(Color(0xFF3E2A1C), Offset(x + 1 * d, base - h - 3 * d), Size(w - 2 * d, 2.5f * d))
}

private fun DrawScope.folhaOval(c: Offset, ang: Float, comp: Float, larg: Float, c1: Color, c2: Color, d: Float) = rotate(ang, c) {
    drawOval(Brush.horizontalGradient(listOf(c1, c2), startX = c.x - larg / 2, endX = c.x + larg / 2), Offset(c.x - larg / 2, c.y - comp), Size(larg, comp))
    drawLine(Color.Black.copy(alpha = 0.18f), Offset(c.x, c.y - comp * 0.95f), Offset(c.x, c.y - 1 * d), 0.7f * d)
}

/** Desenha um enfeite apoiado na prateleira. [w] = largura disponível. [t] = tempo (pra vela e luzes). */
fun DrawScope.enfeite(tipo: String, x: Float, base: Float, w: Float, d: Float, t: Float, v: Int = 0, pel: String = "laranja", roupa: String = "nada") {
    val cx = x + w / 2
    val V = coresDe(tipo, v)
    val terracota = Color(0xFFE07A5F); val terracotaClara = Color(0xFFF09A80)
    val v1 = Color(0xFF7EF0BE); val v2 = Color(0xFF2F9E67); val v3 = Color(0xFF1F7A50)
    when (tipo) {
        "suculenta" -> {
            vaso(cx - 11 * d, base, 22 * d, 14 * d, Color(0xFFE9E6F2), Color.White, d)
            val c = Offset(cx, base - 16 * d)
            for (k in 0 until 9) {
                val a = -80f + k * 20f
                folhaOval(c, a, (12 + (k % 3) * 3) * d, 6 * d, V[0], V[1], d)
            }
            drawCircle(Color(0xFFCFF0DF), 3 * d, c)
        }
        "cacto" -> {
            vaso(cx - 10 * d, base, 20 * d, 16 * d, terracota, terracotaClara, d)
            val b = base - 18 * d
            val corpo = Brush.horizontalGradient(listOf(v3, v2, v1, v2), startX = cx - 7 * d, endX = cx + 7 * d)
            drawRoundRect(corpo, Offset(cx - 7 * d, b - 50 * d), Size(14 * d, 52 * d), CornerRadius(7 * d))
            drawRoundRect(corpo, Offset(cx - 17 * d, b - 34 * d), Size(9 * d, 18 * d), CornerRadius(4.5f * d))
            drawRoundRect(corpo, Offset(cx - 13 * d, b - 20 * d), Size(8 * d, 6 * d))
            drawRoundRect(corpo, Offset(cx + 8 * d, b - 42 * d), Size(8 * d, 20 * d), CornerRadius(4 * d))
            drawRoundRect(corpo, Offset(cx + 5 * d, b - 26 * d), Size(7 * d, 6 * d))
            for (k in 0 until 10) drawCircle(Color.White.copy(alpha = 0.7f), 0.7f * d, Offset(cx - 4 * d + (k % 3) * 4 * d, b - 46 * d + k * 4.5f * d))
            drawCircle(V[0], 3.5f * d, Offset(cx, b - 51 * d)); drawCircle(V[1], 1.5f * d, Offset(cx, b - 51 * d))
        }
        "costela" -> {
            vaso(cx - 14 * d, base, 28 * d, 20 * d, Color(0xFF3A4A6E), Color(0xFF5A6E9E), d)
            val c = Offset(cx, base - 22 * d)
            listOf(-48f to 46f, -18f to 56f, 14f to 52f, 44f to 42f, 0f to 34f).forEachIndexed { i, (a, comp) ->
                rotate(a, c) {
                    val folha = Path().apply {
                        moveTo(c.x, c.y); cubicTo(c.x - 22 * d, c.y - comp * 0.4f * d, c.x - 18 * d, c.y - comp * d, c.x, c.y - comp * d)
                        cubicTo(c.x + 18 * d, c.y - comp * d, c.x + 22 * d, c.y - comp * 0.4f * d, c.x, c.y); close()
                    }
                    drawPath(folha, Brush.horizontalGradient(listOf(if (i % 2 == 0) v2 else v3, v1, v2), startX = c.x - 20 * d, endX = c.x + 20 * d))
                    // recortes da folha
                    for (k in 1..3) {
                        val yy = c.y - comp * d * (0.3f + k * 0.17f)
                        drawLine(Color(0xFF1A1530), Offset(c.x - 4 * d, yy), Offset(c.x - 16 * d, yy - 5 * d), 1.6f * d, StrokeCap.Round)
                        drawLine(Color(0xFF1A1530), Offset(c.x + 4 * d, yy), Offset(c.x + 16 * d, yy - 5 * d), 1.6f * d, StrokeCap.Round)
                    }
                    drawLine(Color.Black.copy(alpha = 0.2f), Offset(c.x, c.y - 2 * d), Offset(c.x, c.y - comp * d * 0.95f), 0.8f * d)
                }
            }
        }
        "espada" -> {
            vaso(cx - 10 * d, base, 20 * d, 15 * d, Color(0xFFDDD5C0), Color(0xFFF5EFE0), d)
            val b = base - 16 * d
            listOf(-12f to 66f, -4f to 78f, 5f to 72f, 13f to 58f).forEachIndexed { i, (a, comp) ->
                rotate(a, Offset(cx, b)) {
                    val f = Path().apply { moveTo(cx - 4 * d, b); quadraticBezierTo(cx - 5 * d, b - comp * d * 0.6f, cx, b - comp * d); quadraticBezierTo(cx + 5 * d, b - comp * d * 0.6f, cx + 4 * d, b); close() }
                    drawPath(f, Brush.horizontalGradient(listOf(Color(0xFFE8D36A), v3, v2, v3, Color(0xFFE8D36A)), startX = cx - 5 * d, endX = cx + 5 * d))
                    for (k in 1..5) drawLine(Color(0xFF9ED8A8).copy(alpha = 0.5f), Offset(cx - 2.5f * d, b - k * comp * d / 7), Offset(cx + 2.5f * d, b - k * comp * d / 7 - 2 * d), 0.8f * d)
                }
            }
        }
        "violeta" -> {
            vaso(cx - 11 * d, base, 22 * d, 13 * d, Color(0xFFF2B5D4), Color(0xFFFFD6EA), d)
            val c = Offset(cx, base - 15 * d)
            for (k in 0 until 7) { val a = -75f + k * 25f; folhaOval(c, a, 11 * d, 9 * d, Color(0xFF2F7A50), Color(0xFF4FAF7E), d) }
            listOf(-6f to -20f, 0f to -24f, 6f to -20f, -3f to -16f, 4f to -15f).forEach { (dx, dy) ->
                val fc = Offset(cx + dx * d, base + dy * d)
                for (p in 0 until 5) { val a = p * 72.0 * PI / 180; drawCircle(V[0], 2.3f * d, Offset(fc.x + cos(a).toFloat() * 2.2f * d, fc.y + sin(a).toFloat() * 2.2f * d)) }
                drawCircle(V[1], 1.1f * d, fc)
            }
        }
        "orquidea" -> {
            vaso(cx - 10 * d, base, 20 * d, 15 * d, Color(0xFFE9E6F2), Color.White, d)
            val b = base - 16 * d
            folhaOval(Offset(cx - 2 * d, b), -62f, 18 * d, 8 * d, Color(0xFF2F7A50), Color(0xFF5EC98A), d)
            folhaOval(Offset(cx + 2 * d, b), 58f, 16 * d, 8 * d, Color(0xFF2F7A50), Color(0xFF5EC98A), d)
            val haste = Path().apply { moveTo(cx, b); cubicTo(cx - 2 * d, b - 40 * d, cx + 6 * d, b - 62 * d, cx + 18 * d, b - 60 * d) }
            drawPath(haste, Color(0xFF6B8A3A), style = Stroke(1.4f * d))
            listOf(Offset(cx + 1 * d, b - 40 * d), Offset(cx + 7 * d, b - 54 * d), Offset(cx + 17 * d, b - 58 * d)).forEachIndexed { i, fc ->
                val r = (7.5f - i) * d
                for (p in 0 until 5) rotate(p * 72f + 18f, fc) { drawOval(Brush.verticalGradient(listOf(V[0], V[1]), startY = fc.y - r, endY = fc.y), Offset(fc.x - r * 0.38f, fc.y - r), Size(r * 0.76f, r)) }
                drawCircle(V[2], r * 0.32f, fc); drawCircle(Color(0xFFFFE08A), r * 0.14f, fc)
            }
        }
        "girassol" -> {
            vaso(cx - 11 * d, base, 22 * d, 16 * d, Color(0xFF2F6FD6), Color(0xFF6AA6FF), d)
            val b = base - 18 * d
            drawLine(Color(0xFF3F8F4A), Offset(cx, b), Offset(cx + 1 * d, b - 58 * d), 2.4f * d)
            folhaOval(Offset(cx, b - 18 * d), -55f, 15 * d, 9 * d, Color(0xFF2F7A50), Color(0xFF5EC98A), d)
            folhaOval(Offset(cx, b - 30 * d), 55f, 13 * d, 8 * d, Color(0xFF2F7A50), Color(0xFF5EC98A), d)
            val fc = Offset(cx + 1 * d, b - 62 * d)
            for (p in 0 until 14) rotate(p * 360f / 14, fc) { drawOval(Brush.verticalGradient(listOf(V[0], V[1]), startY = fc.y - 15 * d, endY = fc.y), Offset(fc.x - 2.6f * d, fc.y - 15 * d), Size(5.2f * d, 10 * d)) }
            drawCircle(Brush.radialGradient(listOf(Color(0xFF8A5A2B), Color(0xFF4A2A12)), center = fc, radius = 7 * d), 6.5f * d, fc)
            for (k in 0 until 8) drawCircle(Color(0xFF2A1608), 0.6f * d, Offset(fc.x + cos(k * 0.8).toFloat() * 3.5f * d, fc.y + sin(k * 0.8).toFloat() * 3.5f * d))
        }
        "anturio" -> {
            vaso(cx - 11 * d, base, 22 * d, 15 * d, Color(0xFF1F1F2A), Color(0xFF4A4A5E), d)
            val b = base - 17 * d
            listOf(-30f to 30f, 20f to 34f, -5f to 40f).forEach { (a, comp) -> rotate(a, Offset(cx, b)) {
                drawLine(Color(0xFF3F8F4A), Offset(cx, b), Offset(cx, b - comp * d), 1.3f * d) } }
            listOf(Offset(cx - 13 * d, b - 28 * d), Offset(cx + 12 * d, b - 32 * d), Offset(cx - 2 * d, b - 42 * d)).forEachIndexed { i, fc ->
                val r = (10 - i) * d
                val cor = if (i == 1) Color(0xFF2F9E67) else V[1]
                val cor2 = if (i == 1) Color(0xFF7EF0BE) else V[0]
                val cor3 = Path().apply { moveTo(fc.x, fc.y + r); cubicTo(fc.x - r * 1.3f, fc.y, fc.x - r, fc.y - r, fc.x, fc.y - r * 0.5f); cubicTo(fc.x + r, fc.y - r, fc.x + r * 1.3f, fc.y, fc.x, fc.y + r); close() }
                drawPath(cor3, Brush.linearGradient(listOf(cor2, cor), start = Offset(fc.x - r, fc.y - r), end = Offset(fc.x + r, fc.y + r)))
                if (i != 1) { drawLine(Color(0xFFFFE08A), Offset(fc.x, fc.y), Offset(fc.x + 3 * d, fc.y - 7 * d), 2.2f * d, StrokeCap.Round) }
            }
        }
        "lavanda" -> {
            vaso(cx - 10 * d, base, 20 * d, 15 * d, Color(0xFFD9C9A0), Color(0xFFF2E6C4), d)
            val b = base - 16 * d
            for (k in 0 until 7) {
                val a = -24f + k * 8f
                rotate(a, Offset(cx, b)) {
                    val h = (44 + (k * 7) % 14) * d
                    drawLine(Color(0xFF6B8A5A), Offset(cx, b), Offset(cx, b - h), 1 * d)
                    for (j in 0 until 7) drawOval(if (j % 2 == 0) V[0] else V[1], Offset(cx - 2.2f * d, b - h + j * 2.8f * d), Size(4.4f * d, 3.4f * d))
                }
            }
        }
        "tulipas" -> {
            vaso(cx - 9 * d, base, 18 * d, 22 * d, Color(0xFF7CC4F0).copy(alpha = 0.85f), Color(0xFFCFF0FF), d)
            val b = base - 22 * d
            listOf(Triple(-8f, 42f, V[0]), Triple(0f, 50f, V[1]), Triple(8f, 44f, V[2])).forEach { (a, h, cor) ->
                rotate(a, Offset(cx, b)) {
                    drawLine(Color(0xFF3F8F4A), Offset(cx, b + 18 * d), Offset(cx, b - h * d + 6 * d), 1.6f * d)
                    val top = b - h * d
                    val f = Path().apply { moveTo(cx - 5 * d, top); lineTo(cx - 2.5f * d, top + 3 * d); lineTo(cx, top - 1 * d); lineTo(cx + 2.5f * d, top + 3 * d); lineTo(cx + 5 * d, top); quadraticBezierTo(cx + 6 * d, top + 10 * d, cx, top + 11 * d); quadraticBezierTo(cx - 6 * d, top + 10 * d, cx - 5 * d, top); close() }
                    drawPath(f, Brush.horizontalGradient(listOf(lerp(cor, Color.Black, 0.2f), cor, lerp(cor, Color.White, 0.3f)), startX = cx - 6 * d, endX = cx + 6 * d))
                }
            }
            folhaOval(Offset(cx - 3 * d, b + 2 * d), -20f, 18 * d, 5 * d, Color(0xFF2F7A50), Color(0xFF5EC98A), d)
        }
        "retrato" -> {
            drawOval(Color.Black.copy(alpha = 0.3f), Offset(cx - 13 * d, base - 2.5f * d), Size(26 * d, 5 * d))
            rotate(-4f, Offset(cx, base)) {
                drawRoundRect(Brush.linearGradient(listOf(Color(0xFFE9C46A), Color(0xFF9C6F22))), Offset(cx - 13 * d, base - 38 * d), Size(26 * d, 36 * d), CornerRadius(2 * d))
                drawRect(Brush.verticalGradient(listOf(Color(0xFF7CC4F0), Color(0xFFFFD27A)), startY = base - 34 * d, endY = base - 6 * d), Offset(cx - 9 * d, base - 34 * d), Size(18 * d, 28 * d))
                val morro = Path().apply { moveTo(cx - 9 * d, base - 12 * d); quadraticBezierTo(cx - 2 * d, base - 24 * d, cx + 9 * d, base - 14 * d); lineTo(cx + 9 * d, base - 6 * d); lineTo(cx - 9 * d, base - 6 * d); close() }
                drawPath(morro, Color(0xFF3FAF6E)); drawCircle(Color(0xFFFFF3C4), 3 * d, Offset(cx + 4 * d, base - 27 * d))
                drawRect(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent), start = Offset(cx - 9 * d, base - 34 * d), end = Offset(cx + 2 * d, base - 20 * d)), Offset(cx - 9 * d, base - 34 * d), Size(18 * d, 28 * d))
            }
        }
        "globo" -> {
            drawOval(Color.Black.copy(alpha = 0.3f), Offset(cx - 11 * d, base - 2.5f * d), Size(22 * d, 5 * d))
            drawRoundRect(Color(0xFF6B4A33), Offset(cx - 9 * d, base - 4 * d), Size(18 * d, 4 * d), CornerRadius(2 * d))
            drawRect(Color(0xFFB08D69), Offset(cx - 1.2f * d, base - 10 * d), Size(2.4f * d, 7 * d))
            val c = Offset(cx, base - 26 * d); val r = 13 * d
            drawCircle(Brush.radialGradient(listOf(Color(0xFF7CC4F0), Color(0xFF2F5EA8), Color(0xFF16336A)), center = Offset(c.x - 4 * d, c.y - 4 * d), radius = r * 1.4f), r, c)
            val terra = Color(0xFF5EC98A)
            drawOval(terra, Offset(c.x - 9 * d, c.y - 8 * d), Size(8 * d, 6 * d)); drawOval(terra, Offset(c.x - 4 * d, c.y - 2 * d), Size(5 * d, 9 * d))
            drawOval(terra, Offset(c.x + 2 * d, c.y - 9 * d), Size(7 * d, 5 * d)); drawOval(terra, Offset(c.x + 4 * d, c.y), Size(6 * d, 5 * d))
            drawArc(Color(0xFFC8922E), 100f, 220f, false, Offset(c.x - r - 3 * d, c.y - r - 3 * d), Size(2 * r + 6 * d, 2 * r + 6 * d), style = Stroke(1.6f * d))
        }
        "vela" -> {
            drawOval(Color.Black.copy(alpha = 0.3f), Offset(cx - 10 * d, base - 2.5f * d), Size(20 * d, 5 * d))
            drawRoundRect(Color(0xFFB08D69), Offset(cx - 10 * d, base - 4 * d), Size(20 * d, 4 * d), CornerRadius(2 * d))
            drawRect(Brush.horizontalGradient(listOf(Color(0xFFD9CDB0), Color(0xFFFFF8E8), Color(0xFFD9CDB0)), startX = cx - 6 * d, endX = cx + 6 * d), Offset(cx - 6 * d, base - 30 * d), Size(12 * d, 26 * d))
            drawLine(Color(0xFF3A2A22), Offset(cx, base - 30 * d), Offset(cx, base - 33 * d), 1 * d)
            val tremor = sin(t * 18f) * 1.2f * d
            drawCircle(Color(0xFFFFD27A).copy(alpha = 0.18f + 0.05f * sin(t * 11f)), 22 * d, Offset(cx, base - 38 * d))
            val chama = Path().apply { moveTo(cx, base - 33 * d); cubicTo(cx - 4 * d, base - 37 * d, cx - 2 * d + tremor, base - 42 * d, cx + tremor, base - 46 * d); cubicTo(cx + 2 * d + tremor, base - 42 * d, cx + 4 * d, base - 37 * d, cx, base - 33 * d); close() }
            drawPath(chama, Brush.verticalGradient(listOf(Color(0xFFFFF3C4), Color(0xFFFFB547), Color(0xFFFF7A45)), startY = base - 46 * d, endY = base - 33 * d))
        }
        "xicara" -> {
            drawOval(Color.Black.copy(alpha = 0.3f), Offset(cx - 13 * d, base - 2.5f * d), Size(26 * d, 5 * d))
            drawOval(Color(0xFFE9E6F2), Offset(cx - 13 * d, base - 4 * d), Size(26 * d, 4 * d))
            drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFFC94F4F), Color(0xFFF07A6A), Color(0xFFB04040)), startX = cx - 9 * d, endX = cx + 9 * d), Offset(cx - 9 * d, base - 20 * d), Size(18 * d, 17 * d), CornerRadius(3 * d))
            drawArc(Color(0xFFC94F4F), -90f, 180f, false, Offset(cx + 5 * d, base - 17 * d), Size(9 * d, 9 * d), style = Stroke(2.2f * d))
            drawOval(Color(0xFF4A2A1C), Offset(cx - 8 * d, base - 21.5f * d), Size(16 * d, 3 * d))
            for (k in 0..1) {
                val f = (t * 0.6f + k * 0.5f) % 1f
                val v = Path().apply { val x0 = cx - 3 * d + k * 6 * d; moveTo(x0, base - 24 * d); cubicTo(x0 - 4 * d, base - 30 * d, x0 + 4 * d, base - 34 * d, x0, base - 40 * d) }
                drawPath(v, Color.White.copy(alpha = 0.35f * (1 - f)), style = Stroke(1.4f * d, cap = StrokeCap.Round))
            }
        }
        "gato" -> gatoReal(x, base, w, d, t, pel, roupa)
        "aparador" -> {
            drawOval(Color.Black.copy(alpha = 0.3f), Offset(cx - 9 * d, base - 2.5f * d), Size(18 * d, 5 * d))
            val metal = Brush.horizontalGradient(listOf(Color(0xFF5A5F70), Color(0xFFD0D4E0), Color(0xFF6A7080)), startX = cx - 8 * d, endX = cx + 8 * d)
            drawRoundRect(metal, Offset(cx - 8 * d, base - 4 * d), Size(16 * d, 4 * d), CornerRadius(1 * d))
            drawRoundRect(metal, Offset(cx - 8 * d, base - 60 * d), Size(4 * d, 58 * d), CornerRadius(1.5f * d))
            drawCircle(Color(0xFFC8922E), 3.5f * d, Offset(cx - 6 * d, base - 54 * d))
        }
    }
}

// ======================= enfeites pendurados =======================

/** Samambaia num vaso pendurado por cordas, com folhas caindo. */
fun DrawScope.samambaia(cx: Float, teto: Float, d: Float, t: Float) {
    val vasoY = teto + 34 * d
    listOf(-11f, 0f, 11f).forEach { dx -> drawLine(Color(0xFFD9C9A0), Offset(cx, teto), Offset(cx + dx * d, vasoY), 1 * d) }
    drawCircle(Color(0xFFC8922E), 2.5f * d, Offset(cx, teto + 2 * d))
    val vaso = Path().apply { moveTo(cx - 13 * d, vasoY); lineTo(cx + 13 * d, vasoY); quadraticBezierTo(cx + 12 * d, vasoY + 16 * d, cx, vasoY + 17 * d); quadraticBezierTo(cx - 12 * d, vasoY + 16 * d, cx - 13 * d, vasoY); close() }
    drawPath(vaso, Brush.horizontalGradient(listOf(Color(0xFFB85C44), Color(0xFFF09A80), Color(0xFFA8503A)), startX = cx - 13 * d, endX = cx + 13 * d))
    val balanco = sin(t * 1.3f) * 2.5f
    for (k in 0 until 9) {
        val ang = -70f + k * 17.5f + balanco
        val comp = (38 + (k * 13) % 22) * d
        val rad = Math.toRadians(ang.toDouble())
        val dirX = sin(rad).toFloat(); val origem = Offset(cx + dirX * 9 * d, vasoY + 1 * d)
        val fimX = origem.x + dirX * comp * 0.9f; val fimY = origem.y - 8 * d + comp * 0.95f * (0.55f + 0.45f * kotlin.math.abs(dirX))
        val ctrl = Offset(origem.x + dirX * comp * 0.7f, origem.y - comp * 0.45f)
        val haste = Path().apply { moveTo(origem.x, origem.y); quadraticBezierTo(ctrl.x, ctrl.y, fimX, fimY) }
        drawPath(haste, Color(0xFF2F9E67), style = Stroke(1.2f * d))
        // folíolos ao longo da haste
        for (j in 1..9) {
            val u = j / 10f
            val px = (1 - u) * (1 - u) * origem.x + 2 * (1 - u) * u * ctrl.x + u * u * fimX
            val py = (1 - u) * (1 - u) * origem.y + 2 * (1 - u) * u * ctrl.y + u * u * fimY
            val tam = (6.5f - u * 4f) * d
            val cor = if (j % 2 == 0) Color(0xFF5EE6A8) else Color(0xFF3FAF6E)
            drawOval(cor, Offset(px - tam, py - tam * 0.35f), Size(tam, tam * 0.7f))
            drawOval(cor, Offset(px, py - tam * 0.35f), Size(tam, tam * 0.7f))
        }
    }
}

/** Hera caindo pela frente da prateleira. */
fun DrawScope.hera(x: Float, base: Float, d: Float, t: Float) {
    for (k in 0 until 3) {
        val x0 = x + k * 9 * d
        val comp = (46 + k * 18) * d
        val bal = sin(t * 1.1f + k) * 3 * d
        val p = Path().apply { moveTo(x0, base + 4 * d); cubicTo(x0 + 6 * d, base + comp * 0.3f, x0 - 6 * d + bal, base + comp * 0.7f, x0 + bal, base + comp) }
        drawPath(p, Color(0xFF2F7A50), style = Stroke(1.2f * d))
        for (j in 1..7) {
            val u = j / 8f
            val py = base + 4 * d + comp * u; val px = x0 + sin(u * 3.14f * 2) * 5 * d + bal * u
            val cor = if (j % 2 == 0) Color(0xFF5EE6A8) else Color(0xFF3FAF6E)
            rotate(if (j % 2 == 0) 35f else -35f, Offset(px, py)) {
                val f = Path().apply { moveTo(px, py + 5 * d); cubicTo(px - 6 * d, py, px - 3 * d, py - 5 * d, px, py - 2 * d); cubicTo(px + 3 * d, py - 5 * d, px + 6 * d, py, px, py + 5 * d); close() }
                drawPath(f, cor)
            }
        }
    }
}

/** Cordão de luzinhas quentes, piscando devagar. */
fun DrawScope.cordaoDeLuz(x: Float, w: Float, y: Float, d: Float, t: Float) {
    val n = (w / (26 * d)).toInt().coerceAtLeast(4)
    val pts = (0..n).map { i -> val u = i / n.toFloat(); Offset(x + w * u, y + sin(u * PI.toFloat() * 3) * 6 * d + 10 * d * sin(u * PI.toFloat())) }
    val fio = Path().apply { moveTo(pts[0].x, pts[0].y); for (i in 1 until pts.size) { val a = pts[i - 1]; val b = pts[i]; quadraticBezierTo((a.x + b.x) / 2, maxOf(a.y, b.y) + 5 * d, b.x, b.y) } }
    drawPath(fio, Color(0xFF2A2A2A), style = Stroke(1 * d))
    pts.forEachIndexed { i, p ->
        val brilho = 0.6f + 0.4f * sin(t * 2.2f + i * 1.7f)
        val cor = listOf(Color(0xFFFFD27A), Color(0xFFFFB547), Color(0xFFFFE9B0))[i % 3]
        drawCircle(cor.copy(alpha = 0.22f * brilho), 11 * d, Offset(p.x, p.y + 5 * d))
        drawRoundRect(cor.copy(alpha = 0.6f + 0.4f * brilho), Offset(p.x - 2.5f * d, p.y + 1.5f * d), Size(5 * d, 7 * d), CornerRadius(2.5f * d))
        drawRect(Color(0xFF3A3A3A), Offset(p.x - 1.5f * d, p.y), Size(3 * d, 2 * d))
    }
}

@Suppress("unused") private fun naoUsado() = cos(0.0)
