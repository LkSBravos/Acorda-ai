package app.acordaai

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private const val POR_PRAT = 12

/** O que está sendo arrastado: [chave] do item, onde o dedo pegou (relativo ao item) e onde o dedo está. */
private data class Arrasto(val chave: String, val item: ItemEstante?, val pegaX: Float, val pegaY: Float, val dedo: Offset)

private fun padraoPendurado(chave: String): Pair<Int, Float> = when (chave) {
    "samambaia#0" -> -1 to 0.18f
    "samambaia#1" -> -1 to 0.82f
    "hera#0" -> 0 to 0.86f
    else -> 1 to 0.06f
}

@Composable
fun TelaEstante(fechar: () -> Unit) {
    val ctx = LocalContext.current
    val plus = plusAtivo()
    val v by LeituraBus.versao.collectAsState()
    val livros = remember(v) {
        val todos = Biblioteca.livros(ctx)
        todos.filter { it.terminado > 0 }.sortedBy { it.terminado } +
            todos.filter { it.terminado == 0L && (it.posicao > 0 || it.segundos > 0) }.sortedBy { it.adicionadoEm }
    }
    val terminados = livros.count { it.terminado > 0 }; val lendo = livros.size - terminados
    val sp = remember { ctx.applicationContext.getSharedPreferences("estante", android.content.Context.MODE_PRIVATE) }
    var estilo by remember { mutableIntStateOf(sp.getInt("estilo", 0)) }
    var luz by remember { mutableStateOf(sp.getBoolean("luz", true)) }
    var enfeites by remember { mutableStateOf(DecoEstante.itens(ctx)) }
    var fundoSel by remember { mutableStateOf(DecoEstante.fundo(ctx)) }
    var pelSel by remember { mutableStateOf(DecoEstante.pelagem(ctx)) }
    var roupaSel by remember { mutableStateOf(DecoEstante.roupa(ctx)) }
    var versaoCor by remember { mutableIntStateOf(0) }
    var salvas by remember { mutableStateOf(DecoEstante.posicoes(ctx)) }
    var pend by remember { mutableStateOf(DecoEstante.pendurados(ctx)) }
    var editando by remember { mutableStateOf(false) }
    var arrasto by remember { mutableStateOf<Arrasto?>(null) }
    var detalhe by remember { mutableStateOf<Livro?>(null) }
    var aba by remember { mutableIntStateOf(0) }
    val pedirCompartilhar = remember { mutableStateOf(false) }
    val gerandoImg = remember { mutableStateOf(false) }

    val e = if (plus) ESTILOS_ESTANTE[estilo] else ESTILOS_ESTANTE[0]
    val itensUsados = if (plus) enfeites else enfeites.filter { it in GRATIS_ESTANTE }.toSet()
    val fundoUsado = if (plus || fundoSel in GRATIS_ESTANTE) fundoSel else "madeira"
    val pel = if (plus) pelSel else "laranja"
    val roupa = if (plus) roupaSel else "nada"
    val usarLuz = plus && luz
    val variantes = remember(versaoCor, plus) { VARIANTES.keys.associateWith { if (plus) DecoEstante.variante(ctx, it) else 0 } }
    val tAnim by rememberInfiniteTransition(label = "est").animateFloat(0f, 628f, infiniteRepeatable<Float>(tween<Float>(600_000, easing = LinearEasing)), label = "t")
    val fmt = remember { SimpleDateFormat("dd 'de' MMMM 'de' yyyy", Locale("pt", "BR")) }
    BackHandler { if (editando) editando = false else fechar() }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState(), enabled = arrasto == null).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icones.Voltar, "Voltar", tint = Color.White, modifier = Modifier.clip(CircleShape).clickable { fechar() }.padding(8.dp))
            Column(Modifier.padding(start = 4.dp).weight(1f)) {
                Text("Minha estante", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                Text("$terminados ${if (terminados == 1) "terminado" else "terminados"}" + (if (lendo > 0) " · $lendo com marcador" else ""), color = TextoSuave, fontSize = 13.sp)
            }
            if (!editando) Text(
                if (gerandoImg.value) "…" else "📤", fontSize = 18.sp,
                modifier = Modifier.padding(end = 8.dp).clip(RoundedCornerShape(14.dp)).background(Sol.copy(alpha = 0.14f))
                    .clickable { pedirCompartilhar.value = true }.padding(horizontal = 12.dp, vertical = 7.dp)
            )
            Text(
                if (editando) "✓ Pronto" else "✋ Arrumar",
                color = if (editando) Noite else Sol, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (editando) Sol else Sol.copy(alpha = 0.14f))
                    .clickable { editando = !editando; arrasto = null }.padding(horizontal = 14.dp, vertical = 9.dp)
            )
        }

        // ---------------- a estante ----------------
        val dens = LocalDensity.current.density
        val slot = 38f * dens
        val arrumacao = remember(livros, itensUsados, salvas) { arrumarEstante(livros, itensUsados, POR_PRAT, salvas) }
        val ultima = arrumacao.maxOfOrNull { it.prateleira } ?: 0
        val prateleiras = maxOf(3, ultima + 1) + (if (editando) 1 else 0)
        val teto = if ("samambaia" in itensUsados || "cordao" in itensUsados) 70f * dens else 0f
        val largCont = 40f * dens + POR_PRAT * slot
        val altCont = teto + 16f * dens + prateleiras * 150f * dens
        fun baseDe(p: Int) = teto + 8 * dens + (p + 1) * 150 * dens - 18 * dens
        val penduradosAtivos = buildList {
            if ("samambaia" in itensUsados) { add("samambaia#0"); add("samambaia#1") }
            if ("hera" in itensUsados) { add("hera#0"); if (prateleiras > 1) add("hera#1") }
        }
        fun posPend(k: String) = pend[k] ?: padraoPendurado(k)
        var zoom by remember { mutableStateOf(1f) }
        var desloc by remember { mutableStateOf(Offset.Zero) }

        val pintar: (DrawScope, Arrasto?, Float, Boolean) -> Unit = { ds, arr, t, ed ->
          with(ds) {
            val d = dens
            val editando = ed
            // fundo e moldura
            val fundoMad = lerp(e.sombra, Color.Black, 0.45f)
            drawRoundRect(Brush.verticalGradient(listOf(lerp(fundoMad, Color.Black, 0.3f), fundoMad)), Offset.Zero, Size(largCont, altCont), CornerRadius(14 * d))
            if (fundoUsado == "madeira") veios(0f, 0f, largCont, altCont, false, 3, d) else fundoEstante(fundoUsado, 10 * d, 8 * d, largCont - 20 * d, altCont - 8 * d, d)
            drawRect(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent), startX = 10 * d, endX = 40 * d), Offset(10 * d, 0f), Size(30 * d, altCont))
            drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f)), startX = largCont - 40 * d, endX = largCont - 10 * d), Offset(largCont - 40 * d, 0f), Size(30 * d, altCont))
            drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.4f), Color.Transparent), startY = 8 * d, endY = 30 * d), Offset(0f, 8 * d), Size(largCont, 22 * d))
            listOf(0f, largCont - 10 * d).forEach { lx ->
                drawRect(Brush.horizontalGradient(listOf(lerp(e.madeira, Color.White, 0.15f), e.madeira, lerp(e.madeira, Color.Black, 0.3f)), startX = lx, endX = lx + 10 * d), Offset(lx, 0f), Size(10 * d, altCont))
                veios(lx, 0f, 10 * d, altCont, false, lx.toInt(), d)
            }
            drawRect(Brush.verticalGradient(listOf(lerp(e.madeira, Color.White, 0.18f), e.madeira), startY = 0f, endY = 8 * d), Offset.Zero, Size(largCont, 8 * d))
            if ("cordao" in itensUsados) cordaoDeLuz(16 * d, largCont - 32 * d, 10 * d, d, t)
            for (p in 0 until prateleiras) {
                val base = baseDe(p)
                if (usarLuz) drawOval(Brush.radialGradient(listOf(Color(0xFFFFD27A).copy(alpha = 0.22f), Color.Transparent), center = Offset(largCont / 2, base - 70 * d), radius = largCont * 0.5f),
                    Offset(0f, base - 140 * d), Size(largCont, 160 * d))
                tabua(8 * d, base, largCont - 16 * d, e.madeira, e.sombra, d, p + 1)
                if (editando) for (sl in 0 until POR_PRAT) drawRoundRect(Color.White.copy(alpha = 0.06f), Offset(20 * d + sl * slot + 2 * d, base - 4 * d), Size(slot - 4 * d, 3 * d), CornerRadius(1.5f * d))
            }
            // onde vai cair
            if (arr?.item != null) {
                val n = arr.item.slots
                val s = (((arr.dedo.x - arr.pegaX) - 20 * d) / slot).roundToInt().coerceIn(0, POR_PRAT - n)
                val p = ((arr.dedo.y - arr.pegaY - teto - 8 * d + 18 * d) / (150 * d) - 1).roundToInt().coerceIn(0, prateleiras - 1)
                val b = baseDe(p)
                drawRoundRect(Sol.copy(alpha = 0.18f), Offset(20 * d + s * slot, b - 120 * d), Size(n * slot, 120 * d), CornerRadius(8 * d))
                drawRoundRect(Sol.copy(alpha = 0.8f), Offset(20 * d + s * slot, b - 120 * d), Size(n * slot, 120 * d), CornerRadius(8 * d), style = Stroke(1.5f * d))
            }
            fun desenhaItem(it: ItemEstante, x: Float, base: Float) {
                val l = it.livro
                if (l != null) lombadaDe(l.titulo, x, base, slot, d, marcador = l.terminado == 0L)
                else enfeite(it.tipo, x, base, it.slots * slot, d, t, variantes[it.tipo] ?: 0, pel, roupa)
            }
            arrumacao.forEach { pos -> if (arr?.chave != pos.item.chave) desenhaItem(pos.item, 20 * d + pos.slot * slot, baseDe(pos.prateleira)) }
            // pendurados
            penduradosAtivos.forEach { k ->
                if (arr?.chave == k) return@forEach
                val (pr, fr) = posPend(k)
                if (k.startsWith("samambaia")) samambaia(fr * largCont, 8 * d, d, t + if (k.endsWith("1")) 1.5f else 0f)
                else hera(fr * largCont, baseDe(pr) + 8 * d, d, t + if (k.endsWith("1")) 2f else 0f)
            }
            // o que está na mão, por cima de tudo
            if (arr != null) {
                val x = arr.dedo.x - arr.pegaX; val y = arr.dedo.y - arr.pegaY
                scale(1.08f, Offset(arr.dedo.x, arr.dedo.y)) {
                    when {
                        arr.item != null -> desenhaItem(arr.item, x, y)
                        arr.chave.startsWith("samambaia") -> samambaia(x, 8 * d, d, t)
                        else -> hera(x, y, d, t)
                    }
                }
            }
          }
        }
        var gerando by gerandoImg
        val escopoC = rememberCoroutineScope()
        fun compartilhar() {
            if (gerando) return
            gerando = true
            escopoC.launch {
                val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    try { CompartilharEstante.gerar(ctx, largCont, altCont, terminados) { ds -> pintar(ds, null, tAnim, false) } } catch (_: Throwable) { null }
                }
                gerando = false
                if (ok == null) ErroBus.msg.value = "Não consegui gerar a imagem" else CompartilharEstante.abrir(ctx, ok)
            }
        }

        LaunchedEffect(pedirCompartilhar.value) { if (pedirCompartilhar.value) { pedirCompartilhar.value = false; compartilhar() } }

        if (editando) Text("Arraste livros, plantas, enfeites e o gatinho pra onde quiser. Com dois dedos você move e aproxima a estante.",
            color = Sol, fontSize = 13.sp, lineHeight = 18.sp)

        BoxWithConstraints(
            Modifier.fillMaxWidth().height(470.dp).clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(e.fundo, lerp(e.fundo, Color.Black, 0.3f))))
                .then(if (editando) Modifier.border(2.dp, Sol.copy(alpha = 0.7f), RoundedCornerShape(24.dp)) else Modifier)
        ) {
            val vw = constraints.maxWidth.toFloat(); val vh = constraints.maxHeight.toFloat()
            val zMin = minOf(1f, vw / largCont, vh / altCont)
            fun limitar(o: Offset, z: Float): Offset {
                val cw = largCont * z; val ch = altCont * z
                return Offset(if (cw <= vw) (vw - cw) / 2 else o.x.coerceIn(vw - cw, 0f), if (ch <= vh) (vh - ch) / 2 else o.y.coerceIn(vh - ch, 0f))
            }
            LaunchedEffect(editando) { if (editando) { zoom = maxOf(zMin, vw / largCont); desloc = limitar(Offset(0f, desloc.y), zoom) } }

            /** O que está debaixo do dedo (em coordenadas da estante). */
            fun acertar(p: Offset): Arrasto? {
                for (k in penduradosAtivos.reversed()) {
                    val (pr, fr) = posPend(k)
                    if (k.startsWith("samambaia")) {
                        val cx = fr * largCont
                        if (p.x in cx - 24 * dens..cx + 24 * dens && p.y in 6 * dens..(8 + 34 + 48) * dens) return Arrasto(k, null, p.x - cx, p.y, p)
                    } else {
                        val x0 = fr * largCont; val b = baseDe(pr) + 8 * dens
                        if (p.x in x0 - 8 * dens..x0 + 32 * dens && p.y in b..b + 105 * dens) return Arrasto(k, null, p.x - x0, p.y - b, p)
                    }
                }
                for (pos in arrumacao) {
                    val x0 = 20 * dens + pos.slot * slot; val x1 = x0 + pos.item.slots * slot; val b = baseDe(pos.prateleira)
                    if (p.x in x0..x1 && p.y in b - 125 * dens..b + 6 * dens) return Arrasto(pos.item.chave, pos.item, p.x - x0, p.y - b, p)
                }
                return null
            }

            /** Solta o item: troca de lugar com o que estiver lá, se couber. */
            fun soltar(a: Arrasto) {
                if (a.item == null) {
                    val novo = if (a.chave.startsWith("samambaia")) -1 to ((a.dedo.x - a.pegaX) / largCont).coerceIn(0.06f, 0.94f)
                    else {
                        val p = ((a.dedo.y - a.pegaY - teto - 8 * dens + 18 * dens - 8 * dens) / (150 * dens) - 1).roundToInt().coerceIn(0, prateleiras - 1)
                        p to ((a.dedo.x - a.pegaX) / largCont).coerceIn(0.02f, 0.92f)
                    }
                    pend = pend + (a.chave to novo); DecoEstante.salvarPendurados(ctx, pend)
                    return
                }
                val n = a.item.slots
                var s = (((a.dedo.x - a.pegaX) - 20 * dens) / slot).roundToInt().coerceIn(0, POR_PRAT - n)
                val p = ((a.dedo.y - a.pegaY - teto - 8 * dens + 18 * dens) / (150 * dens) - 1).roundToInt().coerceIn(0, prateleiras - 1)
                val atual = arrumacao.associate { it.item.chave to (it.prateleira to it.slot) }.toMutableMap()
                val velho = atual[a.chave] ?: return
                if (velho == p to s) return
                val ocupantes = arrumacao.filter { o -> o.item.chave != a.chave && o.prateleira == p && o.slot < s + n && o.slot + o.item.slots > s }
                if (ocupantes.isNotEmpty() && ocupantes.all { it.slot >= s && it.slot + it.item.slots <= s + n }) {
                    // troca: quem está lá vai pro lugar que ficou vazio
                    ocupantes.forEach { o -> atual[o.item.chave] = velho.first to velho.second + (o.slot - s) }
                } else if (ocupantes.isNotEmpty()) {
                    // não dá pra trocar: vai pro espaço livre mais perto nessa prateleira
                    fun livreEm(ss: Int) = ss >= 0 && ss + n <= POR_PRAT && arrumacao.none { o -> o.item.chave != a.chave && o.prateleira == p && o.slot < ss + n && o.slot + o.item.slots > ss }
                    var achou = -1; var dd = 1
                    while (dd < POR_PRAT && achou < 0) { if (livreEm(s - dd)) achou = s - dd else if (livreEm(s + dd)) achou = s + dd; dd++ }
                    if (achou < 0) { ErroBus.msg.value = "Essa prateleira está cheia"; return }
                    s = achou
                }
                atual[a.chave] = p to s
                salvas = atual; DecoEstante.salvarPosicoes(ctx, atual)
            }

            Canvas(
                Modifier.fillMaxSize().pointerInput(editando, arrumacao, penduradosAtivos, pend, vw, altCont) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        fun conteudo(pt: Offset) = (pt - limitar(desloc, zoom)) / zoom
                        val inicio = conteudo(down.position)
                        var pego = if (editando) acertar(inicio) else null
                        arrasto = pego
                        var andou = 0f
                        while (true) {
                            val ev = awaitPointerEvent()
                            val apertados = ev.changes.filter { it.pressed }
                            if (apertados.isEmpty()) break
                            if (apertados.size >= 2) {
                                if (pego != null) { pego = null; arrasto = null }
                                val z = ev.calculateZoom(); val pan = ev.calculatePan(); val centro = ev.calculateCentroid()
                                val novoZoom = (zoom * z).coerceIn(zMin, 3f); val f = novoZoom / zoom
                                desloc = limitar((limitar(desloc, zoom) - centro) * f + centro + pan, novoZoom); zoom = novoZoom
                                andou += 99f
                            } else {
                                val ch = apertados[0]; val delta = ch.positionChange()
                                andou += delta.getDistance()
                                val pg = pego
                                if (pg != null) { val np = pg.copy(dedo = conteudo(ch.position)); pego = np; arrasto = np }
                                else desloc = limitar(limitar(desloc, zoom) + delta, zoom)
                            }
                            ev.changes.forEach { it.consume() }
                        }
                        val fim = pego
                        if (fim != null) { if (andou > 6f) soltar(fim); arrasto = null }
                        else if (andou < 10f && !editando) {
                            arrumacao.firstOrNull { pos ->
                                val x0 = 20 * dens + pos.slot * slot; val b = baseDe(pos.prateleira)
                                inicio.x in x0..x0 + pos.item.slots * slot && inicio.y in b - 125 * dens..b + 6 * dens
                            }?.item?.livro?.let { detalhe = it }
                        }
                    }
                }
            ) {
                val o = limitar(desloc, zoom)
                withTransform({ translate(o.x, o.y); scale(zoom, zoom, Offset.Zero) }) { pintar(this, arrasto, tAnim, editando) }
            }
            if (!editando) Text(
                "Arraste pros lados · dois dedos pra aproximar", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp).clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.35f)).padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        if (editando) Text("↺ Arrumar tudo sozinho", color = TextoSuave, fontSize = 13.sp,
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { DecoEstante.arrumarDeNovo(ctx); salvas = emptyMap(); pend = emptyMap() }.padding(6.dp))
        if (livros.isEmpty()) Text("Os livros que você começar aparecem aqui com o marcador de página. Quando terminar, ele sai e o livro fica de vez na estante.",
            color = TextoSuave, fontSize = 13.5.sp, lineHeight = 19.sp)

        // ---------------- menu de decoração ----------------
        Text("Decorar a estante", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
        if (!plus) ChamadaPlus("Veja tudo o que dá pra colocar. O que tem ✦ vem com o Plus")
        val abas = listOf("🌿 Plantas", "🕯️ Enfeites", "🐱 Gatinho", "🧱 Fundo", "🪵 Madeira")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            abas.forEachIndexed { i, n ->
                Text(n, color = if (aba == i) Noite else Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (aba == i) Sol else Cartao).clickable { aba = i }.padding(horizontal = 14.dp, vertical = 9.dp))
            }
        }
        fun bloqueado(id: String) = !plus && id !in GRATIS_ESTANTE
        fun alternar(id: String) { if (bloqueado(id)) Plus.pedir() else { DecoEstante.alternar(ctx, id); enfeites = DecoEstante.itens(ctx) } }
        fun garantir(id: String) { if (id !in DecoEstante.itens(ctx)) { DecoEstante.alternar(ctx, id); enfeites = DecoEstante.itens(ctx) } }

        when (aba) {
            0 -> {
                GradeVitrine(PLANTAS_ESTANTE.map { (id, n) -> Vitrine(id, n, id in itensUsados, bloqueado(id)) { alternar(id) } }) { id, dd ->
                    previaEnfeite(id, d = dd, cor = variantes[id] ?: 0)
                }
                Text("Cores das flores", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                Text("Toque numa cor pra usar. A primeira cor de cada planta é a padrão.", color = TextoSuave, fontSize = 12.sp)
                VARIANTES.forEach { (tipo, cores) ->
                    val nome = PLANTAS_ESTANTE.firstOrNull { it.first == tipo }?.second ?: tipo
                    Text(nome, color = TextoSuave, fontSize = 13.sp)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        cores.forEachIndexed { i, (nc, _) ->
                            val trancado = !plus && (i > 0 || bloqueado(tipo))
                            val sel = tipo in itensUsados && (variantes[tipo] ?: 0) == i
                            Azulejo(nc, sel, trancado, largura = 88.dp, altura = 88.dp, onClick = {
                                if (trancado) Plus.pedir() else { DecoEstante.setVariante(ctx, tipo, i); garantir(tipo); versaoCor++ }
                            }) { previaEnfeite(tipo, d = it, cor = i) }
                        }
                    }
                }
            }
            1 -> GradeVitrine(OBJETOS_ESTANTE.filter { it.first != "gato" }.map { (id, n) -> Vitrine(id, n, id in itensUsados, bloqueado(id)) { alternar(id) } }) { id, dd ->
                previaEnfeite(id, d = dd)
            }
            2 -> {
                val temGato = "gato" in itensUsados
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (temGato) "O gatinho está na estante 🐾" else "Coloque um gatinho dormindo na estante", color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Text(if (temGato) "Tirar" else "Colocar", color = Noite, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Sol).clickable { alternar("gato") }.padding(horizontal = 14.dp, vertical = 8.dp))
                }
                Text("Pelagem", color = TextoSuave, fontSize = 13.sp)
                GradeVitrine(PELAGENS.map { p -> Vitrine(p.id, p.nome, temGato && pel == p.id, !plus && p.id !in GATO_GRATIS) {
                    if (!plus) Plus.pedir() else { pelSel = p.id; DecoEstante.setPelagem(ctx, p.id); garantir("gato") }
                } }, largura = 1.6f) { id, dd -> previaGato(id, roupa, dd) }
                Text("Roupinhas", color = TextoSuave, fontSize = 13.sp)
                GradeVitrine(ROUPAS_GATO.map { (id, n) -> Vitrine(id, n, temGato && roupa == id, !plus && id !in GATO_GRATIS) {
                    if (!plus) Plus.pedir() else { roupaSel = id; DecoEstante.setRoupa(ctx, id); garantir("gato") }
                } }, largura = 1.6f) { id, dd -> previaGato(pel, id, dd) }
            }
            3 -> GradeVitrine(FUNDOS_ESTANTE.map { (id, n) -> Vitrine(id, n, fundoUsado == id, bloqueado(id)) {
                if (bloqueado(id)) Plus.pedir() else { fundoSel = id; DecoEstante.setFundo(ctx, id) }
            } }) { id, dd -> previaFundo(id, e, dd) }
            4 -> {
                GradeVitrine(ESTILOS_ESTANTE.mapIndexed { i, s -> Vitrine(i.toString(), s.nome, (if (plus) estilo else 0) == i, !plus && i > 0) {
                    if (!plus && i > 0) Plus.pedir() else { estilo = i; sp.edit().putInt("estilo", i).apply() }
                } }) { id, dd -> previaMadeira(ESTILOS_ESTANTE[id.toInt()], dd) }
                LinhaSwitch("Luz quente ✦", "Um brilho amarelado em cada prateleira", usarLuz) { if (!plus) Plus.pedir() else { luz = it; sp.edit().putBoolean("luz", it).apply() } }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    detalhe?.let { l ->
        if (l.terminado == 0L) AlertDialog(
            onDismissRequest = { detalhe = null },
            title = { Text(l.titulo) },
            text = {
                Text("Lendo agora 🔖" +
                    (if (l.total > 1 && l.tipo != "fisico") "\n${(l.progresso * 100).toInt()}% lido" else if (l.posicao > 0) "\nParou na página ${l.posicao + 1}" else "") +
                    (if (l.segundos > 0) "\n${formatarDuracao(l.segundos / 60)} de leitura" else ""))
            },
            confirmButton = { TextButton(onClick = { detalhe = null; NavBus.tela.value = "livro:${l.id}" }) { Text("Continuar lendo", color = Sol, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { detalhe = null }) { Text("Fechar", color = TextoSuave) } },
            containerColor = Cartao, titleContentColor = Color.White, textContentColor = TextoSuave
        ) else AlertDialog(
            onDismissRequest = { detalhe = null },
            title = { Text(l.titulo) },
            text = {
                Text("Terminado em ${fmt.format(Date(l.terminado))}" +
                    (if (l.segundos > 0) "\n${formatarDuracao(l.segundos / 60)} de leitura" else "") +
                    (if (l.total > 0 && l.tipo != "epub" && l.tipo != "txt") "\n${l.total} páginas" else ""))
            },
            confirmButton = { TextButton(onClick = { detalhe = null }) { Text("Fechar", color = Sol) } },
            dismissButton = { TextButton(onClick = { Biblioteca.marcarTerminado(ctx, l.id, false); detalhe = null }) { Text("Tirar da estante", color = TextoSuave) } },
            containerColor = Cartao, titleContentColor = Color.White, textContentColor = TextoSuave
        )
    }
}

// ======================= vitrine (miniaturas do menu) =======================

private class Vitrine(val id: String, val nome: String, val sel: Boolean, val trancado: Boolean, val onClick: () -> Unit)

/** Grade de miniaturas, 3 por linha (ou 2 quando [largura] > 1). */
@Composable
private fun GradeVitrine(itens: List<Vitrine>, largura: Float = 1f, desenho: DrawScope.(String, Float) -> Unit) {
    val porLinha = if (largura > 1f) 2 else 3
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        itens.chunked(porLinha).forEach { linha ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                linha.forEach { v ->
                    Box(Modifier.weight(1f)) { Azulejo(v.nome, v.sel, v.trancado, altura = if (largura > 1f) 92.dp else 104.dp, onClick = v.onClick) { dd -> desenho(v.id, dd) } }
                }
                repeat(porLinha - linha.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Azulejo(
    nome: String, sel: Boolean, trancado: Boolean, largura: androidx.compose.ui.unit.Dp? = null, altura: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit, desenho: DrawScope.(Float) -> Unit
) {
    val dens = LocalDensity.current.density
    Column(
        (if (largura != null) Modifier.width(largura) else Modifier.fillMaxWidth())
            .clip(RoundedCornerShape(16.dp))
            .background(if (sel) Sol.copy(alpha = 0.16f) else Cartao)
            .border(if (sel) 2.dp else 1.dp, if (sel) Sol else CartaoBorda, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick).padding(bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box {
            Canvas(Modifier.fillMaxWidth().height(altura).clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))) { desenho(dens) }
            if (trancado) Text("✦", color = Noite, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.align(Alignment.TopEnd).padding(5.dp).clip(CircleShape).background(Sol).padding(horizontal = 5.dp, vertical = 1.dp))
            if (sel) Text("✓", color = Noite, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.align(Alignment.TopStart).padding(5.dp).clip(CircleShape).background(Sol).padding(horizontal = 5.dp, vertical = 1.dp))
        }
        Text(nome, color = if (trancado) TextoSuave else Color.White, fontSize = 11.5.sp, textAlign = TextAlign.Center, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 4.dp))
    }
}

private fun DrawScope.fundoVitrine(d: Float) {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF2A2030), Color(0xFF3A2A28))))
    val y = size.height - 12 * d
    drawRect(Color(0xFFB07A45), Offset(0f, y), Size(size.width, 4 * d))
    drawRect(Color(0xFF7A5230), Offset(0f, y + 4 * d), Size(size.width, 8 * d))
}

private fun DrawScope.previaEnfeite(tipo: String, d: Float, cor: Int = 0) {
    fundoVitrine(d)
    val base = size.height - 12 * d
    when (tipo) {
        "samambaia" -> scale(0.72f, Offset(size.width / 2, 0f)) { samambaia(size.width / 2, 0f, d, 1.2f) }
        "hera" -> {
            drawRect(Color(0xFFB07A45), Offset(0f, 6 * d), Size(size.width, 6 * d))
            scale(0.85f, Offset(size.width / 2, 10 * d)) { hera(size.width / 2 - 12 * d, 6 * d, d, 1.2f) }
        }
        "cordao" -> cordaoDeLuz(6 * d, size.width - 12 * d, 14 * d, d, 1.2f)
        else -> {
            val w = (if (tipo == "costela" || tipo == "gato") 2 else 1) * 38 * d
            scale(0.82f, Offset(size.width / 2, base)) { enfeite(tipo, size.width / 2 - w / 2, base, w, d, 1.2f, cor) }
        }
    }
}

private fun DrawScope.previaGato(pel: String, roupa: String, d: Float) {
    fundoVitrine(d)
    val base = size.height - 12 * d
    scale(1.15f, Offset(size.width / 2, base)) { gatoReal(size.width / 2 - 38 * d, base, 76 * d, d, 1.2f, pel, roupa) }
}

private fun DrawScope.previaFundo(id: String, e: EstiloEstante, d: Float) {
    if (id == "madeira") {
        drawRect(lerp(e.sombra, Color.Black, 0.45f)); veios(0f, 0f, size.width, size.height, false, 3, d)
    } else fundoEstante(id, 0f, 0f, size.width, size.height, d)
    tabua(0f, size.height - 22 * d, size.width, e.madeira, e.sombra, d, 1)
}

private fun DrawScope.previaMadeira(e: EstiloEstante, d: Float) {
    drawRect(lerp(e.sombra, Color.Black, 0.45f)); veios(0f, 0f, size.width, size.height, false, 5, d)
    val base = size.height - 22 * d
    listOf("Dom Casmurro", "Iracema", "Til").forEachIndexed { i, tt -> lombadaDe(tt, size.width / 2 - 52 * d + i * 34 * d, base, 30 * d, d) }
    tabua(0f, base, size.width, e.madeira, e.sombra, d, 2)
    listOf(0f, size.width - 8 * d).forEach { lx -> drawRect(Brush.horizontalGradient(listOf(lerp(e.madeira, Color.White, 0.15f), e.madeira), startX = lx, endX = lx + 8 * d), Offset(lx, 0f), Size(8 * d, size.height)) }
}
