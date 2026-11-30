package br.lucas.acordaai

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.random.Random

private fun jsp(ctx: Context) = ctx.applicationContext.getSharedPreferences("jogos", Context.MODE_PRIVATE)

enum class Jogo(val nome: String, val descricao: String) {
    PACIENCIA("Paciência", "O clássico das cartas"),
    MEMORIA("Memória", "Ache os pares, fase a fase"),
    DOIS_MIL("2048", "Junte os números iguais"),
    LUZES("Apague as Luzes", "Quebra-cabeça de fases"),
    BLACKJACK("21", "Blackjack contra a banca"),
    CAPIVARA("Capivara Corre", "Pule os obstáculos"),
    CORUJA("Coruja Voa", "Voe entre as árvores"),
    COBRINHA("Cobrinha", "A clássica do celular"),
    MINADO("Campo Minado", "Ache as minas sem explodir")
}

// ======================= ABA JOGOS =======================

@Composable
fun AbaJogos(abrir: (Jogo) -> Unit) {
    val ctx = LocalContext.current
    TituloAba("Jogos", "Passatempos tranquilos pra viagem")
    val linhas = Jogo.entries.chunked(2)
    linhas.forEach { par ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            par.forEach { j ->
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Cartao)
                        .border(1.dp, CartaoBorda, RoundedCornerShape(24.dp))
                        .clickable { abrir(j) }
                        .padding(14.dp)
                ) {
                    MiniaturaJogo(j, Modifier.fillMaxWidth().height(92.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(j.nome, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(j.descricao, color = TextoSuave, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(statusJogo(ctx, j), color = Sol, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
    Text("Tudo funciona sem internet.", color = TextoSuave, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
}

fun statusJogo(ctx: Context, j: Jogo): String {
    val p = jsp(ctx)
    return when (j) {
        Jogo.PACIENCIA -> "Vitórias: ${p.getInt("paciencia_vitorias", 0)}"
        Jogo.MEMORIA -> "Fase ${p.getInt("memoria_fase", 1)} de ${NIVEIS_MEMORIA.size}"
        Jogo.DOIS_MIL -> "Recorde: ${p.getInt("2048_recorde", 0)}"
        Jogo.LUZES -> "Fase ${p.getInt("luzes_fase", 1)} de 30"
        Jogo.BLACKJACK -> "Fichas: ${p.getInt("bj_fichas", 1000)}"
        Jogo.CAPIVARA -> "Recorde: ${p.getInt("corrida_recorde", 0)} m"
        Jogo.CORUJA -> "Recorde: ${p.getInt("coruja_recorde", 0)}"
        Jogo.COBRINHA -> "Recorde: ${p.getInt("cobrinha_recorde", 0)}"
        Jogo.MINADO -> p.getInt("minado_melhor", 0).let { if (it > 0) "Melhor: ${it}s" else "Ainda sem recorde" }
    }
}

@Composable
fun MiniaturaJogo(j: Jogo, modifier: Modifier) {
    Canvas(modifier.clip(RoundedCornerShape(16.dp)).background(Noite)) {
        val w = size.width; val h = size.height
        val r = CornerRadius(6.dp.toPx())
        when (j) {
            Jogo.PACIENCIA -> {
                listOf(-14f, 0f, 14f).forEachIndexed { i, ang ->
                    val cw = h * 0.5f; val ch = h * 0.7f
                    val c = Offset(w / 2 + (i - 1) * cw * 0.45f, h * 0.55f)
                    rotarDesenho(ang, c) {
                        drawRoundRect(Color.White, Offset(c.x - cw / 2, c.y - ch / 2), Size(cw, ch), r)
                        drawCircle(if (i == 1) Vermelho else Noite, cw * 0.16f, c)
                    }
                }
            }
            Jogo.MEMORIA -> {
                val s = h * 0.36f; val gap = 6.dp.toPx()
                val x0 = (w - (s * 3 + gap * 2)) / 2; val y0 = (h - (s * 2 + gap)) / 2
                for (l in 0..1) for (c in 0..2) {
                    val aberta = (l == 0 && c == 1) || (l == 1 && c == 2)
                    drawRoundRect(if (aberta) Sol else CartaoBorda, Offset(x0 + c * (s + gap), y0 + l * (s + gap)), Size(s, s), r)
                    if (aberta) drawCircle(Noite, s * 0.18f, Offset(x0 + c * (s + gap) + s / 2, y0 + l * (s + gap) + s / 2))
                }
            }
            Jogo.DOIS_MIL -> {
                val s = h * 0.36f; val gap = 6.dp.toPx()
                val cores = listOf(Color(0xFF3A4580), Sol, SolForte, Color(0xFFFFD27A))
                val x0 = (w - (s * 2 + gap)) / 2; val y0 = (h - (s * 2 + gap)) / 2
                for (i in 0..3) drawRoundRect(cores[i], Offset(x0 + (i % 2) * (s + gap), y0 + (i / 2) * (s + gap)), Size(s, s), r)
            }
            Jogo.LUZES -> {
                val s = h * 0.22f; val gap = 5.dp.toPx()
                val x0 = (w - (s * 4 + gap * 3)) / 2; val y0 = (h - (s * 3 + gap * 2)) / 2
                val acesas = setOf(1, 4, 5, 6, 9)
                for (i in 0 until 12) {
                    val o = Offset(x0 + (i % 4) * (s + gap), y0 + (i / 4) * (s + gap))
                    if (i in acesas) drawCircle(Sol.copy(alpha = 0.3f), s * 0.75f, Offset(o.x + s / 2, o.y + s / 2))
                    drawRoundRect(if (i in acesas) Sol else CartaoBorda, o, Size(s, s), r)
                }
            }
            else -> miniaturaNova(j)
        }
    }
}

private inline fun androidx.compose.ui.graphics.drawscope.DrawScope.rotarDesenho(
    graus: Float, centro: Offset, bloco: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit
) {
    drawContext.transform.rotate(graus, centro)
    bloco()
    drawContext.transform.rotate(-graus, centro)
}

@Composable
fun TelaJogo(j: Jogo, fechar: () -> Unit) {
    BackHandler { fechar() }
    var visual by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icones.Voltar, "Voltar", tint = Color.White, modifier = Modifier.clip(CircleShape).clickable { fechar() }.padding(8.dp))
            Text(j.nome, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 4.dp).weight(1f))
            if (j in listOf(Jogo.CAPIVARA, Jogo.CORUJA, Jogo.PACIENCIA, Jogo.BLACKJACK)) {
                BotaoJogo("✦ Visual") { visual = true }
            }
        }
        if (visual) DialogoVisual(j) { visual = false }
        Spacer(Modifier.height(8.dp))
        when (j) {
            Jogo.PACIENCIA -> Paciencia()
            Jogo.MEMORIA -> Memoria()
            Jogo.DOIS_MIL -> DoisMil()
            Jogo.LUZES -> Luzes()
            Jogo.BLACKJACK -> Blackjack()
            Jogo.CAPIVARA -> CapivaraCorre()
            Jogo.CORUJA -> CorujaVoa()
            Jogo.COBRINHA -> Cobrinha()
            Jogo.MINADO -> CampoMinado()
        }
    }
}

@Composable
fun BotaoJogo(texto: String, destaque: Boolean = false, modifier: Modifier = Modifier, acao: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (destaque) Sol else Cartao)
            .border(1.dp, if (destaque) Sol else CartaoBorda, RoundedCornerShape(14.dp))
            .clickable(onClick = acao)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) { Text(texto, color = if (destaque) Noite else Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
}

@Composable
fun Placa(rotulo: String, valor: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(Cartao).padding(horizontal = 14.dp, vertical = 8.dp)) {
        Text(rotulo, color = TextoSuave, fontSize = 11.sp)
        Text(valor, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun DialogoVitoria(titulo: String, texto: String, botao: String, acao: () -> Unit) {
    AlertDialog(
        onDismissRequest = acao,
        title = { Text(titulo) },
        text = { Text(texto) },
        confirmButton = { TextButton(onClick = acao) { Text(botao, color = Sol, fontWeight = FontWeight.Bold) } },
        containerColor = Cartao, titleContentColor = Color.White, textContentColor = TextoSuave
    )
}

// ======================= MEMÓRIA =======================

val NIVEIS_MEMORIA = listOf(2 to 3, 3 to 4, 4 to 4, 4 to 5, 5 to 6, 6 to 6)
private val SIMBOLOS = listOf("🌙", "⭐", "🎈", "🍉", "🐢", "🚀", "🌻", "🎧", "📚", "🍩", "🐱", "🌵", "⚽", "🎲", "🍕", "🐙", "🌈", "🍀")

@Composable
fun ColumnScope.Memoria() {
    val ctx = LocalContext.current
    val plus = plusAtivo()
    var fase by remember { mutableIntStateOf(jsp(ctx).getInt("memoria_fase", 1).coerceIn(1, if (Plus.ativo.value) NIVEIS_MEMORIA.size else Plus.FASES_MEMORIA_GRATIS)) }
    var semente by remember { mutableIntStateOf(0) }
    val (linhas, colunas) = NIVEIS_MEMORIA[fase - 1]
    val cartas = remember(fase, semente) {
        val pares = linhas * colunas / 2
        (SIMBOLOS.shuffled().take(pares).flatMap { listOf(it, it) }).shuffled()
    }
    val viradas = remember(fase, semente) { mutableStateListOf<Int>() }
    val achadas = remember(fase, semente) { mutableStateListOf<Int>() }
    var jogadas by remember(fase, semente) { mutableIntStateOf(0) }
    var venceu by remember(fase, semente) { mutableStateOf(false) }

    LaunchedEffect(viradas.size) {
        if (viradas.size == 2) {
            val (a, b) = viradas.toList()
            jogadas++
            if (cartas[a] == cartas[b]) { delay(250); achadas.addAll(listOf(a, b)); viradas.clear() }
            else { delay(750); viradas.clear() }
            if (achadas.size == cartas.size) {
                venceu = true
                if (fase < NIVEIS_MEMORIA.size) jsp(ctx).edit().putInt("memoria_fase", maxOf(fase + 1, jsp(ctx).getInt("memoria_fase", 1))).apply()
            }
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Placa("Fase", "$fase/${NIVEIS_MEMORIA.size}")
        Placa("Jogadas", "$jogadas")
        Spacer(Modifier.weight(1f))
        BotaoJogo("Recomeçar") { semente++ }
    }
    Spacer(Modifier.height(14.dp))
    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
        val gap = 8.dp
        val porLargura = (maxWidth - gap * (colunas - 1)) / colunas
        val porAltura = (maxHeight - gap * (linhas - 1)) / linhas
        val lado: Dp = minOf(porLargura, porAltura / 1.15f)
        Column(Modifier.align(Alignment.Center), verticalArrangement = Arrangement.spacedBy(gap)) {
            for (l in 0 until linhas) Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                for (c in 0 until colunas) {
                    val i = l * colunas + c
                    val aberta = i in viradas || i in achadas
                    val giro by animateFloatAsState(if (aberta) 180f else 0f, tween(300), label = "giro")
                    Box(
                        Modifier
                            .width(lado).height(lado * 1.15f)
                            .graphicsLayer { rotationY = giro; cameraDistance = 12 * density }
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (giro > 90f) (if (i in achadas) Sol.copy(alpha = 0.35f) else Color(0xFFF4F1FF))
                                else Cartao
                            )
                            .border(1.dp, if (giro > 90f) Color.Transparent else CartaoBorda, RoundedCornerShape(14.dp))
                            .clickable(enabled = !aberta && viradas.size < 2) { viradas.add(i) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (giro > 90f) Text(cartas[i], fontSize = (lado.value * 0.45f).sp, modifier = Modifier.graphicsLayer { rotationY = 180f })
                        else Text("☾", color = Sol.copy(alpha = 0.6f), fontSize = (lado.value * 0.3f).sp)
                    }
                }
            }
        }
    }
    if (venceu) {
        val ultima = fase == NIVEIS_MEMORIA.size
        val travada = !plus && fase >= Plus.FASES_MEMORIA_GRATIS && !ultima
        DialogoVitoria(
            if (ultima) "Você zerou a Memória! 🏆" else "Fase $fase concluída! 🎉",
            "Você achou todos os pares em $jogadas jogadas." + if (travada) "\nAs fases ${fase + 1} a ${NIVEIS_MEMORIA.size} são do Plus ✦" else "",
            if (ultima) "Jogar de novo" else if (travada) "Ver o Plus" else "Próxima fase"
        ) { if (travada) { semente++; Plus.pedir() } else if (!ultima) fase++ else semente++ ; venceu = false }
    }
}

// ======================= 2048 =======================

private fun mover(grade: IntArray, dir: Int): Pair<IntArray, Int>? {
    // dir: 0 esquerda, 1 direita, 2 cima, 3 baixo
    val nova = IntArray(16); var pontos = 0; var mudou = false
    for (k in 0 until 4) {
        val idx = IntArray(4) { p ->
            when (dir) { 0 -> k * 4 + p; 1 -> k * 4 + (3 - p); 2 -> p * 4 + k; else -> (3 - p) * 4 + k }
        }
        val valores = idx.map { grade[it] }.filter { it != 0 }.toMutableList()
        val linha = ArrayList<Int>()
        var i = 0
        while (i < valores.size) {
            if (i + 1 < valores.size && valores[i] == valores[i + 1]) { linha += valores[i] * 2; pontos += valores[i] * 2; i += 2 }
            else { linha += valores[i]; i++ }
        }
        for (p in 0 until 4) {
            val v = linha.getOrElse(p) { 0 }
            nova[idx[p]] = v
            if (grade[idx[p]] != v) mudou = true
        }
    }
    return if (mudou) nova to pontos else null
}

private fun novaPeca(g: IntArray): IntArray {
    val vazias = g.indices.filter { g[it] == 0 }
    if (vazias.isEmpty()) return g
    val c = g.copyOf(); c[vazias.random()] = if (Random.nextFloat() < 0.9f) 2 else 4
    return c
}

private fun corPeca(v: Int): Color = when (v) {
    0 -> Color(0xFF1F2756)
    2 -> Color(0xFFE9E6FF); 4 -> Color(0xFFD9D2FF)
    8 -> Color(0xFFFFD27A); 16 -> Color(0xFFFFB547)
    32 -> Color(0xFFFF9A52); 64 -> Color(0xFFFF7A45)
    128 -> Color(0xFF7CD9B0); 256 -> Color(0xFF5EE6A8)
    512 -> Color(0xFF6FA8FF); 1024 -> Color(0xFF7C8CFF)
    else -> Color(0xFFB57CFF)
}

@Composable
fun ColumnScope.DoisMil() {
    val ctx = LocalContext.current
    fun inicial() = novaPeca(novaPeca(IntArray(16)))
    var grade by remember { mutableStateOf(inicial()) }
    var pontos by remember { mutableIntStateOf(0) }
    var recorde by remember { mutableIntStateOf(jsp(ctx).getInt("2048_recorde", 0)) }
    var fim by remember { mutableStateOf(false) }
    var ganhou by remember { mutableStateOf(false) }
    var jaAvisou by remember { mutableStateOf(false) }

    fun jogar(dir: Int) {
        val r = mover(grade, dir) ?: return
        grade = novaPeca(r.first); pontos += r.second
        if (pontos > recorde) { recorde = pontos; jsp(ctx).edit().putInt("2048_recorde", pontos).apply() }
        if (!jaAvisou && grade.any { it >= 2048 }) { ganhou = true; jaAvisou = true }
        if ((0..3).all { mover(grade, it) == null }) fim = true
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Placa("Pontos", "$pontos")
        Placa("Recorde", "$recorde")
        Spacer(Modifier.weight(1f))
        BotaoJogo("Novo jogo") { grade = inicial(); pontos = 0; fim = false; jaAvisou = false }
    }
    Spacer(Modifier.height(10.dp))
    Text("Arraste o dedo pra juntar números iguais.", color = TextoSuave, fontSize = 13.sp)
    Spacer(Modifier.height(14.dp))
    var arrasto by remember { mutableStateOf(Offset.Zero) }
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(22.dp))
            .background(Cartao)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { arrasto = Offset.Zero },
                    onDragEnd = {
                        val (dx, dy) = arrasto
                        if (maxOf(abs(dx), abs(dy)) > 40f) {
                            jogar(if (abs(dx) > abs(dy)) (if (dx < 0) 0 else 1) else (if (dy < 0) 2 else 3))
                        }
                    },
                    onDrag = { m, d -> m.consume(); arrasto += d }
                )
            }
            .padding(8.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (l in 0..3) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (c in 0..3) {
                    val v = grade[l * 4 + c]
                    val cor by animateColorAsState(corPeca(v), tween(150), label = "cor")
                    Box(Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(12.dp)).background(cor), contentAlignment = Alignment.Center) {
                        if (v > 0) Text(
                            "$v", color = if (v <= 4) Noite else Color(0xFF1A1033), fontWeight = FontWeight.ExtraBold,
                            fontSize = when { v < 100 -> 28.sp; v < 1000 -> 22.sp; else -> 18.sp }
                        )
                    }
                }
            }
        }
    }
    if (ganhou) DialogoVitoria("Você fez 2048! 🎉", "Pode continuar jogando pra bater seu recorde.", "Continuar") { ganhou = false }
    if (fim) DialogoVitoria("Fim de jogo", "Você fez $pontos pontos.", "Jogar de novo") {
        grade = inicial(); pontos = 0; fim = false; jaAvisou = false
    }
}

// ======================= APAGUE AS LUZES =======================

private fun faseLuzes(n: Int): BooleanArray {
    val g = BooleanArray(25)
    val rnd = Random(n * 7919 + 13)
    val cliques = (3 + n / 2).coerceAtMost(14)
    val escolhidas = (0 until 25).shuffled(rnd).take(cliques)
    escolhidas.forEach { alternar(g, it) }
    if (g.none { it }) alternar(g, 12)
    return g
}

private fun alternar(g: BooleanArray, i: Int) {
    val l = i / 5; val c = i % 5
    g[i] = !g[i]
    if (l > 0) g[i - 5] = !g[i - 5]
    if (l < 4) g[i + 5] = !g[i + 5]
    if (c > 0) g[i - 1] = !g[i - 1]
    if (c < 4) g[i + 1] = !g[i + 1]
}

@Composable
fun ColumnScope.Luzes() {
    val ctx = LocalContext.current
    val plus = plusAtivo()
    var fase by remember { mutableIntStateOf(jsp(ctx).getInt("luzes_fase", 1).coerceIn(1, if (Plus.ativo.value) 30 else Plus.FASES_LUZES_GRATIS)) }
    var semente by remember { mutableIntStateOf(0) }
    var grade by remember(fase, semente) { mutableStateOf(faseLuzes(fase)) }
    var toques by remember(fase, semente) { mutableIntStateOf(0) }
    val venceu = grade.none { it }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Placa("Fase", "$fase/30")
        Placa("Toques", "$toques")
        Spacer(Modifier.weight(1f))
        BotaoJogo("Recomeçar") { semente++ }
    }
    Spacer(Modifier.height(10.dp))
    Text("Tocar numa luz troca ela e as vizinhas. Apague todas!", color = TextoSuave, fontSize = 13.sp)
    Spacer(Modifier.height(14.dp))
    Column(
        Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(22.dp)).background(Cartao).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        for (l in 0..4) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (c in 0..4) {
                val i = l * 5 + c
                val cor by animateColorAsState(if (grade[i]) Sol else Color(0xFF232C60), tween(180), label = "luz")
                Box(
                    Modifier.weight(1f).fillMaxSize().clip(CircleShape)
                        .background(Brush.radialGradient(listOf(cor, cor.copy(alpha = if (grade[i]) 0.75f else 1f))))
                        .clickable(enabled = !venceu) {
                            val g = grade.copyOf(); alternar(g, i); grade = g; toques++
                        }
                )
            }
        }
    }
    if (venceu) {
        LaunchedEffect(fase, semente) {
            if (fase < 30) jsp(ctx).edit().putInt("luzes_fase", maxOf(fase + 1, jsp(ctx).getInt("luzes_fase", 1))).apply()
        }
        val travada = !plus && fase >= Plus.FASES_LUZES_GRATIS && fase < 30
        DialogoVitoria(
            if (fase == 30) "Todas as fases concluídas! 🏆" else "Fase $fase concluída! 💡",
            "Você apagou tudo com $toques toques." + if (travada) "\nAs fases ${fase + 1} a 30 são do Plus ✦" else "",
            if (fase == 30) "Jogar de novo" else if (travada) "Ver o Plus" else "Próxima fase"
        ) { if (travada) { semente++; Plus.pedir() } else if (fase < 30) fase++ else semente++ }
    }
}

// ======================= PACIÊNCIA (Klondike) =======================

data class Carta(val valor: Int, val naipe: Int, val aberta: Boolean = false) {
    val vermelha get() = naipe == 1 || naipe == 2
    val simbolo get() = listOf("♠", "♥", "♦", "♣")[naipe]
    val rotulo get() = when (valor) { 1 -> "A"; 11 -> "J"; 12 -> "Q"; 13 -> "K"; else -> "$valor" }
}

private class Mesa {
    val monte = mutableStateListOf<Carta>()
    val descarte = mutableStateListOf<Carta>()
    val fundacoes = List(4) { mutableStateListOf<Carta>() }
    val colunas = List(7) { mutableStateListOf<Carta>() }
    var tres = false

    fun distribuir() {
        val baralho = (0..3).flatMap { n -> (1..13).map { Carta(it, n) } }.shuffled().toMutableList()
        monte.clear(); descarte.clear(); fundacoes.forEach { it.clear() }; colunas.forEach { it.clear() }
        for (c in 0 until 7) for (k in 0..c) {
            val carta = baralho.removeAt(baralho.lastIndex)
            colunas[c].add(if (k == c) carta.copy(aberta = true) else carta)
        }
        monte.addAll(baralho)
    }

    fun comprar() {
        if (monte.isEmpty()) { monte.addAll(descarte.reversed().map { it.copy(aberta = false) }); descarte.clear() }
        else repeat(if (tres) 3 else 1) { if (monte.isNotEmpty()) descarte.add(monte.removeAt(monte.lastIndex).copy(aberta = true)) }
    }

    fun podeFundacao(c: Carta, f: Int): Boolean {
        val p = fundacoes[f]
        return if (p.isEmpty()) c.valor == 1 else p.last().naipe == c.naipe && p.last().valor + 1 == c.valor
    }

    fun podeColuna(c: Carta, k: Int): Boolean {
        val p = colunas[k]
        return if (p.isEmpty()) c.valor == 13 else p.last().aberta && p.last().vermelha != c.vermelha && p.last().valor == c.valor + 1
    }

    /** origem: "d" descarte, "f0".."f3" fundação, "c0".."c6" coluna com índice inicial */
    fun pegar(origem: String, idx: Int): List<Carta> = when {
        origem == "d" -> listOfNotNull(descarte.lastOrNull())
        origem.startsWith("f") -> listOfNotNull(fundacoes[origem[1].digitToInt()].lastOrNull())
        else -> colunas[origem[1].digitToInt()].drop(idx)
    }

    fun remover(origem: String, idx: Int) {
        when {
            origem == "d" -> descarte.removeAt(descarte.lastIndex)
            origem.startsWith("f") -> fundacoes[origem[1].digitToInt()].let { it.removeAt(it.lastIndex) }
            else -> {
                val col = colunas[origem[1].digitToInt()]
                while (col.size > idx) col.removeAt(col.lastIndex)
                if (col.isNotEmpty() && !col.last().aberta) col[col.lastIndex] = col.last().copy(aberta = true)
            }
        }
    }

    fun moverPara(origem: String, idx: Int, destino: String): Boolean {
        val cartas = pegar(origem, idx)
        if (cartas.isEmpty() || !cartas.first().aberta || destino == "d") return false
        if (destino.startsWith("f")) {
            val f = destino[1].digitToInt()
            if (cartas.size != 1 || !podeFundacao(cartas[0], f)) return false
            remover(origem, idx); fundacoes[f].add(cartas[0]); return true
        } else {
            val k = destino[1].digitToInt()
            if (origem == destino || !podeColuna(cartas[0], k)) return false
            remover(origem, idx); colunas[k].addAll(cartas); return true
        }
    }

    /** Toque duplo: manda pra fundação, senão pra alguma coluna. */
    fun automatico(origem: String, idx: Int): Boolean {
        val cartas = pegar(origem, idx)
        if (cartas.size == 1 && !origem.startsWith("f")) for (f in 0..3) if (moverPara(origem, idx, "f$f")) return true
        for (k in 0..6) if ("c$k" != origem && moverPara(origem, idx, "c$k")) return true
        return false
    }

    val venceu get() = fundacoes.sumOf { it.size } == 52
}

@Composable
fun ColumnScope.Paciencia() {
    val ctx = LocalContext.current
    val mesa = remember { Mesa().apply { distribuir() } }
    var selecao by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var movimentos by remember { mutableIntStateOf(0) }
    var mostrouVitoria by remember { mutableStateOf(false) }

    fun tocar(origem: String, idx: Int) {
        val s = selecao
        if (s == null) {
            val cartas = mesa.pegar(origem, idx)
            if (cartas.isNotEmpty() && cartas.first().aberta) selecao = origem to idx
        } else if (s.first == origem && s.second == idx) {
            if (mesa.automatico(origem, idx)) movimentos++
            selecao = null
        } else {
            if (mesa.moverPara(s.first, s.second, origem)) movimentos++
            else {
                val cartas = mesa.pegar(origem, idx)
                selecao = if (cartas.isNotEmpty() && cartas.first().aberta) origem to idx else null
                return
            }
            selecao = null
        }
    }

    val plus = plusAtivo()
    var modoTres by remember { mutableStateOf(false) }
    Chips(listOf("Tirar 1" to !modoTres, "Tirar 3 ✦" to modoTres)) { i ->
        if (i == 1 && !plus) Plus.pedir()
        else { modoTres = i == 1; mesa.tres = modoTres; mesa.distribuir(); selecao = null; movimentos = 0 }
    }
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Placa("Movimentos", "$movimentos")
        Spacer(Modifier.weight(1f))
        BotaoJogo("Novo jogo") { mesa.distribuir(); selecao = null; movimentos = 0; mostrouVitoria = false }
    }
    Spacer(Modifier.height(6.dp))
    Text("Toque numa carta e depois onde ela vai. Toque duas vezes pra mover sozinha.", color = TextoSuave, fontSize = 12.sp)
    Spacer(Modifier.height(10.dp))

    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
        val gap = 5.dp
        val cw = (maxWidth - gap * 6) / 7
        val ch = cw * 1.4f
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                // monte
                Box(Modifier.width(cw).height(ch).clickable { mesa.comprar(); selecao = null }) {
                    if (mesa.monte.isNotEmpty()) VersoCarta(cw, ch) else EspacoCarta(cw, ch, "↻")
                }
                // descarte
                Box(Modifier.width(cw).height(ch)) {
                    val topo = mesa.descarte.lastOrNull()
                    if (topo != null) FaceCarta(topo, cw, ch, selecao?.first == "d") { tocar("d", 0) } else EspacoCarta(cw, ch, "")
                }
                Spacer(Modifier.width(cw))
                for (f in 0..3) {
                    Box(Modifier.width(cw).height(ch).clickable { tocar("f$f", 0) }) {
                        val topo = mesa.fundacoes[f].lastOrNull()
                        if (topo != null) FaceCarta(topo, cw, ch, selecao?.first == "f$f") { tocar("f$f", 0) }
                        else EspacoCarta(cw, ch, "A")
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                for (k in 0..6) {
                    val col = mesa.colunas[k]
                    val passoFechada = ch * 0.16f
                    val passoAberta = ch * 0.30f
                    var altura = ch
                    col.forEachIndexed { i, c -> if (i < col.lastIndex) altura += if (c.aberta) passoAberta else passoFechada }
                    Box(Modifier.width(cw).height(maxOf(altura, ch * 2.5f)).clickable { tocar("c$k", col.size) }) {
                        if (col.isEmpty()) EspacoCarta(cw, ch, "K")
                        var y = 0.dp
                        col.forEachIndexed { i, c ->
                            Box(Modifier.offset(y = y)) {
                                if (c.aberta) {
                                    val sel = selecao?.first == "c$k" && i >= (selecao?.second ?: 99)
                                    FaceCarta(c, cw, ch, sel) { tocar("c$k", i) }
                                } else VersoCarta(cw, ch)
                            }
                            y += if (c.aberta) passoAberta else passoFechada
                        }
                    }
                }
            }
        }
    }
    if (mesa.venceu && !mostrouVitoria) {
        LaunchedEffect(Unit) {
            jsp(ctx).edit().putInt("paciencia_vitorias", jsp(ctx).getInt("paciencia_vitorias", 0) + 1).apply()
        }
        DialogoVitoria("Você venceu! 🃏", "Paciência completa em $movimentos movimentos.", "Novo jogo") {
            mostrouVitoria = true; mesa.distribuir(); movimentos = 0; mostrouVitoria = false
        }
    }
}

@Composable
fun FaceCarta(c: Carta, w: Dp, h: Dp, selecionada: Boolean, toque: () -> Unit) {
    val cor = if (c.vermelha) Color(0xFFE0455A) else Color(0xFF1B1840)
    Box(
        Modifier
            .width(w).height(h)
            .clip(RoundedCornerShape(6.dp))
            .background(if (selecionada) Color(0xFFFFE9B8) else Color.White)
            .border(if (selecionada) 2.dp else 0.5.dp, if (selecionada) Sol else Color(0xFFCFCBE6), RoundedCornerShape(6.dp))
            .clickable(onClick = toque)
            .padding(3.dp)
    ) {
        Text(c.rotulo + c.simbolo, color = cor, fontSize = (w.value * 0.3f).sp, fontWeight = FontWeight.Bold, lineHeight = (w.value * 0.32f).sp)
        Text(c.simbolo, color = cor, fontSize = (w.value * 0.5f).sp, modifier = Modifier.align(Alignment.BottomEnd))
    }
}

@Composable
fun VersoCarta(w: Dp, h: Dp) {
    Box(
        Modifier.width(w).height(h).clip(RoundedCornerShape(6.dp))
            .background(
                if (Skins.usar(Skins.carta) == 1) Brush.linearGradient(listOf(Color(0xFFFFE08A), Color(0xFFC8902E), Color(0xFFFFD27A)))
                else Brush.linearGradient(listOf(Color(0xFF3B47A8), Color(0xFF1B2A6B)))
            )
            .border(1.dp, Color(0xFF7C8CFF).copy(alpha = 0.5f), RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center
    ) { Text("☾", color = Sol.copy(alpha = 0.7f), fontSize = (w.value * 0.4f).sp) }
}

@Composable
fun EspacoCarta(w: Dp, h: Dp, marca: String) {
    Box(
        Modifier.width(w).height(h).clip(RoundedCornerShape(6.dp)).border(1.dp, CartaoBorda, RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center
    ) { Text(marca, color = CartaoBorda, fontSize = (w.value * 0.35f).sp, fontWeight = FontWeight.Bold) }
}
