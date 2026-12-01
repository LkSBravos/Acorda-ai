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

@Composable
fun TelaEstante(fechar: () -> Unit) {
    val ctx = LocalContext.current
    val plus = plusAtivo()
    val v by LeituraBus.versao.collectAsState()
    val livros = remember(v) { Biblioteca.livros(ctx).filter { it.terminado > 0 }.sortedBy { it.terminado } }
    var estilo by remember { mutableIntStateOf(spE(ctx).getInt("estilo", 0)) }
    var enfeites by remember { mutableStateOf(DecoEstante.itens(ctx)) }
    var fundoSel by remember { mutableStateOf(DecoEstante.fundo(ctx)) }
    var luz by remember { mutableStateOf(spE(ctx).getBoolean("luz", true)) }
    var detalhe by remember { mutableStateOf<Livro?>(null) }
    val e = if (plus) ESTILOS_ESTANTE[estilo] else ESTILOS_ESTANTE[0]
    val itensUsados = if (plus) enfeites else enfeites.filter { it in GRATIS_ESTANTE }.toSet()
    val fundoUsado = if (plus || fundoSel in GRATIS_ESTANTE) fundoSel else "madeira"
    fun rot(id: String, n: String) = if (plus || id in GRATIS_ESTANTE) n else "$n ✦"
    val tAnim by androidx.compose.animation.core.rememberInfiniteTransition(label = "est").animateFloat(
        0f, 628f, androidx.compose.animation.core.infiniteRepeatable<Float>(androidx.compose.animation.core.tween<Float>(600_000, easing = androidx.compose.animation.core.LinearEasing)), label = "t")
    val usarLuz = plus && luz
    val fmt = remember { SimpleDateFormat("dd 'de' MMMM 'de' yyyy", Locale("pt", "BR")) }
    BackHandler { fechar() }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icones.Voltar, "Voltar", tint = Color.White, modifier = Modifier.clip(CircleShape).clickable { fechar() }.padding(8.dp))
            Column(Modifier.padding(start = 4.dp)) {
                Text("Minha estante", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                Text("${livros.size} ${if (livros.size == 1) "livro terminado" else "livros terminados"}", color = TextoSuave, fontSize = 13.sp)
            }
        }

        // estante grande: arraste pros lados e use dois dedos pra aproximar
        val porPrateleira = 12
        val arrumacao = remember(livros, itensUsados) { arrumarEstante(livros, itensUsados, porPrateleira) }
        val prateleiras = maxOf(3, (arrumacao.maxOfOrNull { it.prateleira } ?: 0) + 1)
        val dens = androidx.compose.ui.platform.LocalDensity.current.density
        val slot = 38f * dens
        val teto = if ("samambaia" in itensUsados || "cordao" in itensUsados) 70f * dens else 0f
        val largCont = 40f * dens + porPrateleira * slot
        val altCont = teto + 16f * dens + prateleiras * 150f * dens
        var zoom by remember { mutableStateOf(1f) }
        var desloc by remember { mutableStateOf(Offset.Zero) }
        BoxWithConstraints(
            Modifier.fillMaxWidth().height(460.dp).clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(e.fundo, androidx.compose.ui.graphics.lerp(e.fundo, Color.Black, 0.3f))))
        ) {
            val vw = constraints.maxWidth.toFloat(); val vh = constraints.maxHeight.toFloat()
            val zMin = minOf(1f, vw / largCont, vh / altCont)
            fun limitar(o: Offset, z: Float): Offset {
                val cw = largCont * z; val ch = altCont * z
                val x = if (cw <= vw) (vw - cw) / 2 else o.x.coerceIn(vw - cw, 0f)
                val y = if (ch <= vh) (vh - ch) / 2 else o.y.coerceIn(vh - ch, 0f)
                return Offset(x, y)
            }
            Canvas(
                Modifier.fillMaxSize()
                    .pointerInput(livros, vw, altCont) {
                        detectTransformGestures { centro, pan, z, _ ->
                            val novoZoom = (zoom * z).coerceIn(zMin, 3f)
                            val f = novoZoom / zoom
                            desloc = limitar((desloc - centro) * f + centro + pan, novoZoom)
                            zoom = novoZoom
                        }
                    }
                    .pointerInput(arrumacao, zoom, desloc, teto) {
                        detectTapGestures { toque ->
                            val o = limitar(desloc, zoom)
                            val p = (toque - o) / zoom
                            val prat = ((p.y - teto - 8 * dens) / (150 * dens)).toInt()
                            val col = ((p.x - 20 * dens) / slot).toInt()
                            arrumacao.firstOrNull { it.prateleira == prat && col >= it.slot && col < it.slot + it.item.slots }?.item?.livro?.let { detalhe = it }
                        }
                    }
            ) {
                val o = limitar(desloc, zoom)
                val t = tAnim
                withTransform({ translate(o.x, o.y); scale(zoom, zoom, Offset.Zero) }) {
                    val d = dens
                    // fundo
                    val fundoMad = androidx.compose.ui.graphics.lerp(e.sombra, Color.Black, 0.45f)
                    drawRoundRect(Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(fundoMad, Color.Black, 0.3f), fundoMad)), Offset(0f, 0f), Size(largCont, altCont), CornerRadius(14 * d))
                    if (fundoUsado == "madeira") veios(0f, 0f, largCont, altCont, false, 3, d)
                    else fundoEstante(fundoUsado, 10 * d, 8 * d, largCont - 20 * d, altCont - 8 * d, d)
                    drawRect(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent), startX = 10 * d, endX = 40 * d), Offset(10 * d, 0f), Size(30 * d, altCont))
                    drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f)), startX = largCont - 40 * d, endX = largCont - 10 * d), Offset(largCont - 40 * d, 0f), Size(30 * d, altCont))
                    drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.4f), Color.Transparent), startY = 8 * d, endY = 30 * d), Offset(0f, 8 * d), Size(largCont, 22 * d))
                    // laterais e topo
                    listOf(0f, largCont - 10 * d).forEach { lx ->
                        drawRect(Brush.horizontalGradient(listOf(androidx.compose.ui.graphics.lerp(e.madeira, Color.White, 0.15f), e.madeira, androidx.compose.ui.graphics.lerp(e.madeira, Color.Black, 0.3f)), startX = lx, endX = lx + 10 * d), Offset(lx, 0f), Size(10 * d, altCont))
                        veios(lx, 0f, 10 * d, altCont, false, lx.toInt(), d)
                    }
                    drawRect(Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(e.madeira, Color.White, 0.18f), e.madeira), startY = 0f, endY = 8 * d), Offset(0f, 0f), Size(largCont, 8 * d))
                    if ("cordao" in itensUsados) cordaoDeLuz(16 * d, largCont - 32 * d, 10 * d, d, t)
                    for (p in 0 until prateleiras) {
                        val base = teto + 8 * d + (p + 1) * 150 * d - 18 * d
                        if (usarLuz) drawOval(
                            Brush.radialGradient(listOf(Color(0xFFFFD27A).copy(alpha = 0.22f), Color.Transparent), center = Offset(largCont / 2, base - 70 * d), radius = largCont * 0.5f),
                            Offset(0f, base - 140 * d), Size(largCont, 160 * d)
                        )
                        tabua(8 * d, base, largCont - 16 * d, e.madeira, e.sombra, d, p + 1)
                        arrumacao.filter { it.prateleira == p }.forEach { pos ->
                            val x = 20 * d + pos.slot * slot
                            val l = pos.item.livro
                            if (l != null) lombada(l, x, base, slot, d) else enfeite(pos.item.tipo, x, base, pos.item.slots * slot, d, t)
                        }
                    }
                    // pendurados por cima de tudo
                    if ("hera" in itensUsados) {
                        val b0 = teto + 8 * d + 150 * d - 18 * d
                        hera(largCont - 70 * d, b0 + 8 * d, d, t)
                        if (prateleiras > 2) hera(30 * d, b0 + 2 * 150 * d + 8 * d, d, t + 2f)
                    }
                    if ("samambaia" in itensUsados) {
                        samambaia(largCont * 0.18f, 8 * d, d, t)
                        samambaia(largCont * 0.82f, 8 * d, d, t + 1.5f)
                    }
                }
            }
            Text(
                "Arraste pros lados · dois dedos pra aproximar", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.35f)).padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        if (livros.isEmpty()) {
            Text(
                "Quando terminar um livro, ele vem morar aqui. Marque como terminado ao finalizar a leitura, ou segurando o dedo no livro.",
                color = TextoSuave, fontSize = 13.5.sp, lineHeight = 19.sp
            )
        }

        Text("Decorar a estante", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        if (!plus) ChamadaPlus("Algumas decorações já são suas. As marcadas com ✦ (samambaias, flores, luzinhas, gatinho e mais) vêm com o Plus")
        Text("Madeira", color = TextoSuave, fontSize = 13.sp)
        Chips(ESTILOS_ESTANTE.mapIndexed { i, s -> s.nome to (plus && estilo == i) }) { i ->
            if (!plus) Plus.pedir() else { estilo = i; spE(ctx).edit().putInt("estilo", i).apply() }
        }
        Text("Fundo", color = TextoSuave, fontSize = 13.sp)
        Chips(FUNDOS_ESTANTE.map { (id, n) -> rot(id, n) to (fundoUsado == id) }) { i ->
            val id = FUNDOS_ESTANTE[i].first
            if (!plus && id !in GRATIS_ESTANTE) Plus.pedir() else { fundoSel = id; DecoEstante.setFundo(ctx, id) }
        }
        Text("Plantas (pode escolher várias)", color = TextoSuave, fontSize = 13.sp)
        Chips(PLANTAS_ESTANTE.map { (id, n) -> rot(id, n) to (id in itensUsados) }) { i ->
            val id = PLANTAS_ESTANTE[i].first
            if (!plus && id !in GRATIS_ESTANTE) Plus.pedir() else { DecoEstante.alternar(ctx, id); enfeites = DecoEstante.itens(ctx) }
        }
        Text("Enfeites", color = TextoSuave, fontSize = 13.sp)
        Chips(OBJETOS_ESTANTE.map { (id, n) -> rot(id, n) to (id in itensUsados) }) { i ->
            val id = OBJETOS_ESTANTE[i].first
            if (!plus && id !in GRATIS_ESTANTE) Plus.pedir() else { DecoEstante.alternar(ctx, id); enfeites = DecoEstante.itens(ctx) }
        }
        LinhaSwitch("Luz quente", null, usarLuz) { if (!plus) Plus.pedir() else { luz = it; spE(ctx).edit().putBoolean("luz", it).apply() } }
        Spacer(Modifier.height(20.dp))
    }

    detalhe?.let { l ->
        AlertDialog(
            onDismissRequest = { detalhe = null },
            title = { Text(l.titulo) },
            text = {
                Text("Terminado em ${fmt.format(Date(l.terminado))}" +
                    (if (l.segundos > 0) "\n${formatarDuracao(l.segundos / 60)} de leitura" else "") +
                    (if (l.total > 0 && l.tipo != "epub" && l.tipo != "txt") "\n${l.total} páginas" else ""))
            },
            confirmButton = { TextButton(onClick = { detalhe = null }) { Text("Fechar", color = Sol) } },
            dismissButton = {
                TextButton(onClick = { Biblioteca.marcarTerminado(ctx, l.id, false); detalhe = null }) { Text("Tirar da estante", color = TextoSuave) }
            },
            containerColor = Cartao, titleContentColor = Color.White, textContentColor = TextoSuave
        )
    }
}

private fun DrawScope.lombada(l: Livro, x: Float, base: Float, lw: Float, d: Float) = lombadaDe(l.titulo, x, base, lw, d)

private val OURO = listOf(Color(0xFF9C6F22), Color(0xFFFFE3A0), Color(0xFFC8922E), Color(0xFF8A5E1A))

/** Lombada de livro com volume (luz e sombra), faixas douradas, textura de tecido e título. */
fun DrawScope.lombadaDe(titulo: String, x: Float, base: Float, lw: Float, d: Float, alpha: Float = 1f) {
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
