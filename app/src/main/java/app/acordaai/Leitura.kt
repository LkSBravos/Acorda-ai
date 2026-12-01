package app.acordaai

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.max

// ======================= ABA LEITURA =======================

@Composable
fun AbaLeitura(abrirLivro: (String) -> Unit, adicionarLivro: () -> Unit) {
    val ctx = LocalContext.current
    val v by LeituraBus.versao.collectAsState()
    val livros = remember(v) { Biblioteca.livros(ctx).filter { it.terminado == 0L } }
    val semana = remember(v) { Biblioteca.ultimos7Dias(ctx) }
    val meta = remember(v) { Biblioteca.meta(ctx) }
    val seq = remember(v) { Biblioteca.sequencia(ctx) }
    val hoje = semana.last().second
    var secao by remember { mutableIntStateOf(0) }
    var escolher by remember { mutableStateOf(false) }

    TituloAba("Leitura", "Leia no caminho e acompanhe seu tempo")

    // ---- painel de foco (estilo Flipd) ----
    Bloco(null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(118.dp), contentAlignment = Alignment.Center) {
                AnelMeta(hoje / meta.toFloat(), Modifier.fillMaxSize())
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(formatarDuracao(hoje), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Text("hoje", color = TextoSuave, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (hoje >= meta) "Meta do dia batida! ✨" else "Faltam ${formatarDuracao(meta - hoje)} pra meta",
                    color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Meta diária: ${formatarDuracao(meta)}  ›", color = Sol, fontSize = 13.sp,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                        val opcoes = listOf(10, 15, 20, 30, 45, 60, 90)
                        Biblioteca.definirMeta(ctx, opcoes[(opcoes.indexOf(meta) + 1) % opcoes.size])
                    }.padding(vertical = 2.dp)
                )
                Text(if (seq > 0) "🔥 $seq ${if (seq == 1) "dia" else "dias"} seguidos" else "Comece sua sequência hoje", color = TextoSuave, fontSize = 13.sp)
                Text("Semana: ${formatarDuracao(semana.sumOf { it.second })}", color = TextoSuave, fontSize = 13.sp)
            }
        }
        BarrasSemana(semana, meta, Modifier.fillMaxWidth().height(96.dp))
        val ativo = remember(v) { Foco.livroAtivo(ctx)?.let { Biblioteca.livro(ctx, it) } }
        Button(
            onClick = { if (ativo != null) abrirLivro(ativo.id) else escolher = true },
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Sol, contentColor = Noite),
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) {
            Text(
                if (ativo != null) "▶  Continuar: ${ativo.titulo}" else "▶  Iniciar leitura",
                fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
    if (escolher) DialogoIniciarLeitura({ escolher = false }, abrirLivro)

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        listOf(Triple("📚", "Estante", "tela:estante"), Triple("📊", "Números", "tela:estatisticas"), Triple("🏆", "Conquistas", "tela:conquistas")).forEach { (e, n, t) ->
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(Cartao.copy(alpha = 0.9f))
                    .clickable { NavBus.tela.value = t }.padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(e, fontSize = 22.sp)
                Text(n, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    Chips(listOf("Meus livros" to (secao == 0), "Grupo de leitura" to (secao == 1))) { secao = it }

    if (secao == 0) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xFFB07A45).copy(alpha = 0.35f), Cartao)))
                .clickable { NavBus.tela.value = "tela:estante" }.padding(14.dp)
        ) {
            Text("📚", fontSize = 26.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Ver minha estante", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(remember(v) { Biblioteca.livros(ctx).count { it.terminado > 0 } }.let { if (it == 0) "Seus livros terminados moram aqui" else "$it ${if (it == 1) "livro lido" else "livros lidos"}" },
                    color = TextoSuave, fontSize = 12.5.sp)
            }
            Text("›", color = Sol, fontSize = 24.sp)
        }
        if (livros.isEmpty()) {
            Bloco(null) {
                IlustracaoLivros(Modifier.fillMaxWidth().height(120.dp))
                Text("Sua estante está vazia", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Text("Adicione um livro em PDF, EPUB ou TXT do seu celular. O app lembra onde você parou.",
                    color = TextoSuave, fontSize = 13.5.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        } else {
            livros.forEach { l -> CartaoLivro(l, { abrirLivro(l.id) }) }
        }
        Button(
            onClick = adicionarLivro,
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Sol, contentColor = Noite),
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) {
            Icon(Icons.Filled.Add, null)
            Spacer(Modifier.width(8.dp))
            Text("Adicionar livro", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    } else {
        SecaoGrupos(v)
    }
}

@Composable
fun AnelMeta(fracao: Float, modifier: Modifier) {
    Canvas(modifier) {
        val traco = 11.dp.toPx()
        val tam = Size(size.width - traco, size.height - traco)
        val tl = Offset(traco / 2, traco / 2)
        drawArc(CartaoBorda, -90f, 360f, false, tl, tam, style = Stroke(traco))
        drawArc(
            Brush.sweepGradient(listOf(Sol, SolForte, Sol)), -90f, 360f * fracao.coerceIn(0f, 1f), false, tl, tam,
            style = Stroke(traco, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun BarrasSemana(dias: List<Pair<String, Int>>, meta: Int, modifier: Modifier) {
    val maximo = max(meta, dias.maxOf { it.second }).coerceAtLeast(1)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        dias.forEachIndexed { i, (rot, min) ->
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                if (min > 0) Text("$min", color = TextoSuave, fontSize = 10.sp)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight((min / maximo.toFloat()).coerceIn(0.04f, 1f) * 0.72f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (i == dias.lastIndex) Sol else if (min >= meta) SolForte.copy(alpha = 0.8f) else CartaoBorda)
                )
                Spacer(Modifier.height(4.dp))
                Text(rot, color = if (i == dias.lastIndex) Color.White else TextoSuave, fontSize = 11.sp)
            }
        }
    }
}

@Composable
fun IlustracaoLivros(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val base = h * 0.88f
        drawRoundRect(CartaoBorda, Offset(w * 0.2f, base), Size(w * 0.6f, 6.dp.toPx()), CornerRadius(3.dp.toPx()))
        val cores = listOf(Sol, Color(0xFF7C8CFF), SolForte, Color(0xFF5EE6A8))
        val larg = listOf(0.07f, 0.06f, 0.08f, 0.065f)
        val alt = listOf(0.62f, 0.72f, 0.55f, 0.66f)
        var x = w * 0.33f
        cores.forEachIndexed { i, c ->
            val bw = w * larg[i]; val bh = h * alt[i]
            drawRoundRect(c, Offset(x, base - bh), Size(bw, bh), CornerRadius(4.dp.toPx()))
            drawRect(Color.White.copy(alpha = 0.35f), Offset(x + bw * 0.2f, base - bh * 0.8f), Size(bw * 0.6f, 3.dp.toPx()))
            x += bw + 4.dp.toPx()
        }
        // livro deitado e lua
        drawRoundRect(Color(0xFFE9E6FF), Offset(x + 6.dp.toPx(), base - h * 0.12f), Size(w * 0.16f, h * 0.12f), CornerRadius(4.dp.toPx()))
        drawCircle(Color(0xFFFFF1CC), h * 0.12f, Offset(w * 0.25f, h * 0.25f))
        drawCircle(Cartao, h * 0.11f, Offset(w * 0.27f, h * 0.21f))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CartaoLivro(l: Livro, abrir: () -> Unit) {
    val ctx = LocalContext.current
    var confirmar by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Cartao.copy(alpha = 0.94f))
            .combinedClickable(onClick = abrir, onLongClick = { confirmar = true })
            .padding(12.dp)
    ) {
        Capa(l, Modifier.width(58.dp).height(82.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(l.titulo, color = Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                buildString {
                    append(if (l.tipo == "fisico") "Livro físico" else l.tipo.uppercase())
                    if ((l.tipo == "pdf" || l.tipo == "fisico") && l.total > 0) append(" · pág. ${l.posicao + 1} de ${l.total}")
                    else if (l.tipo == "fisico" && l.posicao > 0) append(" · parou na pág. ${l.posicao + 1}")
                    else if (l.tipo != "fisico") append(" · ${(l.progresso * 100).toInt()}%")
                },
                color = TextoSuave, fontSize = 12.sp
            )
            LinearProgressIndicator(
                progress = { l.progresso }, color = Sol, trackColor = CartaoBorda,
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
            )
            Text(if (l.segundos > 0) "${formatarDuracao(l.segundos / 60)} lidos" else "Ainda não começou", color = TextoSuave, fontSize = 12.sp)
        }
    }
    if (confirmar) {
        AlertDialog(
            onDismissRequest = { confirmar = false },
            title = { Text(l.titulo) },
            text = { Text(if (l.terminado > 0) "Esse livro já está na sua estante de terminados." else "O que você quer fazer com esse livro?") },
            confirmButton = {
                TextButton(onClick = {
                    Biblioteca.marcarTerminado(ctx, l.id, l.terminado == 0L); confirmar = false
                    if (l.terminado == 0L) { Sino.tocar(); ErroBus.msg.value = "Livro na estante! 🎉" }
                }) { Text(if (l.terminado > 0) "Voltar a ler" else "Terminei! 🎉", color = Sol) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { Biblioteca.remover(ctx, l.id); confirmar = false }) { Text("Remover", color = Vermelho) }
                    TextButton(onClick = { confirmar = false }) { Text("Cancelar") }
                }
            },
            containerColor = Cartao, titleContentColor = Color.White, textContentColor = TextoSuave
        )
    }
}

@Composable
fun Capa(l: Livro, modifier: Modifier) {
    val ctx = LocalContext.current
    val img by produceState<ImageBitmap?>(null, l.id) {
        value = withContext(Dispatchers.IO) {
            val f = Biblioteca.capa(ctx, l.id)
            if (f.exists()) BitmapFactory.decodeFile(f.path)?.asImageBitmap() else null
        }
    }
    Box(modifier.clip(RoundedCornerShape(8.dp)).background(Color.White)) {
        val i = img
        if (i != null) {
            Image(i, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            val cores = listOf(listOf(Sol, SolForte), listOf(Color(0xFF7C8CFF), Color(0xFF3B47A8)), listOf(Color(0xFF5EE6A8), Color(0xFF1F8A70)))
            val par = cores[(l.titulo.hashCode() and 0x7fffffff) % cores.size]
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(par))) {
                TexturaCapa(Modifier.fillMaxSize())
            }
            Box(Modifier.fillMaxSize().padding(start = 11.dp, top = 8.dp, end = 6.dp, bottom = 6.dp)) {
                Text(l.titulo, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, lineHeight = 11.sp, maxLines = 5, overflow = TextOverflow.Ellipsis)
                Box(Modifier.align(Alignment.BottomStart).width(18.dp).height(2.dp).background(Color.White.copy(alpha = 0.7f)))
            }
        }
    }
}

// ----------------- grupos -----------------

@Composable
fun SecaoGrupos(v: Int) {
    val ctx = LocalContext.current
    val grupos = remember(v) { Grupos.grupos(ctx) }
    var nome by remember(v) { mutableStateOf(Grupos.meuNome(ctx)) }
    var novoGrupo by remember { mutableStateOf("") }
    val campo = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Sol, unfocusedBorderColor = CartaoBorda, cursorColor = Sol,
        focusedTextColor = Color.White, unfocusedTextColor = Color.White
    )

    if (Grupos.meuNome(ctx).isEmpty()) {
        Bloco("Como seus amigos te chamam?", Icons.Filled.Share) {
            OutlinedTextField(nome, { nome = it.take(20) }, placeholder = { Text("Seu nome") }, singleLine = true,
                shape = RoundedCornerShape(14.dp), colors = campo, modifier = Modifier.fillMaxWidth())
            Button(onClick = { if (nome.isNotBlank()) Grupos.definirNome(ctx, nome) }, enabled = nome.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = Sol, contentColor = Noite), shape = RoundedCornerShape(14.dp)) {
                Text("Salvar nome", fontWeight = FontWeight.Bold)
            }
        }
        return
    }

    grupos.forEach { g ->
        val placar = remember(v, g) { Grupos.placar(ctx, g) }
        var sair by remember { mutableStateOf(false) }
        Bloco(g.nome, Icons.Filled.Share) {
            placar.forEachIndexed { i, m ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (m.eu) Sol.copy(alpha = 0.12f) else Color.Transparent)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(listOf("🥇", "🥈", "🥉").getOrElse(i) { "${i + 1}º" }, fontSize = 18.sp, modifier = Modifier.width(34.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (m.eu) "${m.nome} (você)" else m.nome, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        if (m.livro.isNotEmpty()) Text(m.livro, color = TextoSuave, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(formatarDuracao(m.minSemana), color = Sol, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(if (m.sequencia > 1) "🔥 ${m.sequencia}" else "na semana", color = TextoSuave, fontSize = 11.sp)
                    }
                }
            }
            if (placar.size == 1) Text("Ainda só você aqui. Convide alguém!", color = TextoSuave, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { ctx.startActivity(Grupos.convite(ctx, g)) }, modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Sol, contentColor = Noite), shape = RoundedCornerShape(14.dp)) {
                    Text("Convidar", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                OutlinedButton(onClick = { ctx.startActivity(Grupos.progresso(ctx, g)) }, modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, CartaoBorda), shape = RoundedCornerShape(14.dp)) {
                    Text("Enviar progresso", color = Color.White, fontSize = 14.sp)
                }
            }
            Text("Sair do grupo", color = TextoSuave, fontSize = 12.sp, modifier = Modifier.clickable { sair = true })
        }
        if (sair) {
            AlertDialog(
                onDismissRequest = { sair = false },
                title = { Text("Sair de \"${g.nome}\"?") },
                confirmButton = { TextButton(onClick = { Grupos.sair(ctx, g.id); sair = false }) { Text("Sair", color = Vermelho) } },
                dismissButton = { TextButton(onClick = { sair = false }) { Text("Cancelar") } },
                containerColor = Cartao, titleContentColor = Color.White
            )
        }
    }

    Bloco("Criar grupo de leitura", Icons.Filled.Add) {
        OutlinedTextField(novoGrupo, { novoGrupo = it.take(30) }, placeholder = { Text("Ex: Clube do livro da turma") },
            singleLine = true, shape = RoundedCornerShape(14.dp), colors = campo, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = { val g = Grupos.criar(ctx, novoGrupo); novoGrupo = ""; ctx.startActivity(Grupos.convite(ctx, g)) },
            colors = ButtonDefaults.buttonColors(containerColor = Sol, contentColor = Noite), shape = RoundedCornerShape(14.dp)
        ) { Text("Criar e convidar amigos", fontWeight = FontWeight.Bold) }
        Text(
            "Como funciona: mande o convite no WhatsApp. Quem tocar no link entra no grupo. " +
                "Pra atualizar o placar, cada um toca em \"Enviar progresso\" de vez em quando.",
            color = TextoSuave, fontSize = 12.5.sp, lineHeight = 17.sp
        )
    }
}

// ======================= LEITOR =======================

@Composable
fun TelaLeitor(livroId: String, fechar: () -> Unit) {
    val ctx = LocalContext.current
    val livro = remember { Biblioteca.livro(ctx, livroId) }
    if (livro == null) { LaunchedEffect(Unit) { fechar() }; return }

    var abrindo by remember { mutableStateOf(Foco.livroAtivo(ctx) != livroId) }
    var fechando by remember { mutableStateOf<Int?>(null) }
    var agora by remember { androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis()) }
    var pausado by remember { mutableStateOf(false) }
    var pausadoPorSair by remember { mutableStateOf(false) }
    var perguntar by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<String?>(null) }
    var temaClaro by remember { mutableStateOf(false) }
    var fonte by remember { mutableIntStateOf(18) }
    val estado = rememberLazyListState(initialFirstVisibleItemIndex = livro.posicao.coerceAtLeast(0))

    LaunchedEffect(Unit) {
        Foco.iniciar(ctx, livroId)
        while (true) { agora = System.currentTimeMillis(); pausado = Foco.pausado(ctx); delay(250) }
    }
    // pausa quando você sai do app, como no Flipd
    val dono = LocalLifecycleOwner.current
    DisposableEffect(dono) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_STOP && fechando == null && !Foco.pausado(ctx)) { Foco.pausar(ctx); pausadoPorSair = true }
        }
        dono.lifecycle.addObserver(obs)
        onDispose { dono.lifecycle.removeObserver(obs) }
    }
    val view = LocalView.current
    DisposableEffect(Unit) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }

    LaunchedEffect(estado) {
        snapshotFlow { estado.firstVisibleItemIndex }.collect { i ->
            Biblioteca.livro(ctx, livroId)?.let { if (it.posicao != i) Biblioteca.atualizar(ctx, it.copy(posicao = i)) }
        }
    }
    LaunchedEffect(aviso) { if (aviso != null) { delay(2500); aviso = null } }

    val lido = Foco.lidoMs(ctx, agora)
    val pausaAtual = Foco.pausaAtualMs(ctx, agora)

    fun finalizar() {
        val s = Foco.finalizar(ctx)
        Ambiente.parar()
        if (s >= 10) Biblioteca.registrarSessao(ctx, livroId, s, estado.firstVisibleItemIndex)
        val total = Biblioteca.livro(ctx, livroId)?.total ?: 0
        if (total > 3 && estado.firstVisibleItemIndex >= total - 2) Biblioteca.marcarTerminado(ctx, livroId)
        fechando = s
    }
    fun sair() { if (lido >= 30_000) perguntar = true else { Foco.finalizar(ctx); fechar() } }

    BackHandler(enabled = fechando == null) { sair() }

    val fundo = if (livro.tipo == "pdf") Color(0xFF2A2F45) else if (temaClaro) Color(0xFFF6EFDF) else Color(0xFF12152E)
    val tinta = if (temaClaro) Color(0xFF2B2416) else Color(0xFFE6E3F5)

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(fundo)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().background(Noite).padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Icon(Icones.Voltar, "Voltar", tint = Color.White,
                modifier = Modifier.clip(CircleShape).clickable { sair() }.padding(8.dp))
            Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(livro.titulo, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (pausado && pausadoPorSair) "Pausado: você saiu do app" else if (pausado) "Pausado" else "Lendo…",
                    color = if (pausado) CorPausa else TextoSuave, fontSize = 11.sp
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.clip(RoundedCornerShape(12.dp))
                    .clickable {
                        if (pausado) { Foco.continuar(ctx); pausadoPorSair = false } else Foco.pausar(ctx)
                        pausado = !pausado
                    }
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (pausado) "▶ " else "❚❚ ", color = if (pausado) Color.White.copy(alpha = 0.5f) else Color.White, fontSize = 12.sp)
                    RelogioTexto(relogioLongo(lido), 18.sp, if (pausado) Color.White.copy(alpha = 0.5f) else Color.White)
                }
                if (pausado) RelogioTexto(relogioLongo(pausaAtual), 14.sp, CorPausa)
            }
            Spacer(Modifier.width(4.dp))
            Button(
                onClick = { finalizar() }, shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Sol, contentColor = Noite),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) { Text("Finalizar", fontWeight = FontWeight.Bold, fontSize = 14.sp) }
        }

        Box(Modifier.weight(1f)) {
            if (livro.tipo == "pdf") LeitorPdf(livro, estado) else LeitorTexto(livro, estado, fonte, tinta)
            val av = aviso
            if (av != null) {
                Text(av, color = Noite, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp)
                        .clip(RoundedCornerShape(20.dp)).background(Sol).padding(horizontal = 16.dp, vertical = 8.dp))
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().background(Noite).padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            val atual = estado.firstVisibleItemIndex + 1
            Text(
                if (livro.tipo == "pdf") "Página $atual de ${livro.total}" else "${(atual * 100 / max(1, livro.total))}%",
                color = TextoSuave, fontSize = 13.sp, modifier = Modifier.weight(1f)
            )
            BotaoAmbiente()
            if (livro.tipo != "pdf") {
                Text("A-", color = Color.White, fontSize = 15.sp, modifier = Modifier.clickable { fonte = (fonte - 2).coerceAtLeast(12) }.padding(8.dp))
                Text("A+", color = Color.White, fontSize = 15.sp, modifier = Modifier.clickable { fonte = (fonte + 2).coerceAtMost(32) }.padding(8.dp))
                Text(if (temaClaro) "☾" else "☀", color = Sol, fontSize = 17.sp, modifier = Modifier.clickable { temaClaro = !temaClaro }.padding(8.dp))
            }
        }
    }
    if (abrindo) AberturaLivro(livro.titulo) { abrindo = false }
    fechando?.let { s -> FechamentoLivro(livro.titulo, s) { fechar() } }
    }

    if (perguntar) {
        AlertDialog(
            onDismissRequest = { perguntar = false },
            title = { Text("Finalizar a leitura?") },
            text = { Text("Você leu ${relogioLongo(lido)}. Dá pra salvar agora ou continuar depois de onde parou.") },
            confirmButton = { TextButton(onClick = { perguntar = false; finalizar() }) { Text("Finalizar e salvar", color = Sol) } },
            dismissButton = {
                Row {
                    TextButton(onClick = { perguntar = false; Foco.pausar(ctx); fechar() }) { Text("Continuar depois", color = Color.White) }
                }
            },
            containerColor = Cartao, titleContentColor = Color.White, textContentColor = TextoSuave
        )
    }
}

fun relogio(s: Int): String {
    val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
}

@Composable
fun LeitorPdf(livro: Livro, estado: androidx.compose.foundation.lazy.LazyListState) {
    val ctx = LocalContext.current
    val doc = remember {
        try { PdfDoc(ctx, Uri.parse(livro.uri)) } catch (_: Exception) { null }
    }
    DisposableEffect(doc) { onDispose { doc?.close() } }
    if (doc == null) { ArquivoSumiu(); return }
    val larguraPx = with(LocalDensity.current) { LocalConfiguration.current.screenWidthDp.dp.toPx().toInt() }.coerceIn(400, 1400)
    LazyColumn(state = estado, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
        items(doc.paginas) { i ->
            val img by produceState<ImageBitmap?>(null, i) {
                value = withContext(Dispatchers.IO) { try { doc.render(i, larguraPx).asImageBitmap() } catch (_: Exception) { null } }
            }
            val im = img
            if (im != null) {
                Image(im, "Página ${i + 1}", contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth())
            } else {
                Box(Modifier.fillMaxWidth().aspectRatio(0.707f).background(Color.White.copy(alpha = 0.9f)))
            }
        }
    }
}

@Composable
fun LeitorTexto(livro: Livro, estado: androidx.compose.foundation.lazy.LazyListState, fonte: Int, tinta: Color) {
    val ctx = LocalContext.current
    val texto by produceState<Texto?>(null, livro.id) {
        value = withContext(Dispatchers.IO) { try { Texto.carregar(ctx, Uri.parse(livro.uri), livro.tipo) } catch (_: Exception) { null } }
    }
    val t = texto
    if (t == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Abrindo o livro…", color = TextoSuave) }
        return
    }
    LazyColumn(state = estado, modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp)) {
        items(t.paragrafos.size) { i ->
            Text(
                t.paragrafos[i], color = tinta, fontSize = fonte.sp, lineHeight = (fonte * 1.55f).sp,
                fontFamily = FontFamily.Serif, modifier = Modifier.padding(vertical = (fonte * 0.45f).dp)
            )
        }
    }
}

@Composable
fun ArquivoSumiu() {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text("Não encontrei o arquivo. Ele pode ter sido movido ou apagado. Remova da estante e adicione de novo.",
            color = TextoSuave, textAlign = TextAlign.Center)
    }
}
