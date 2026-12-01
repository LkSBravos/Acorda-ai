package app.acordaai

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max

/** Laranja levemente avermelhado do contador de pausa. */
val CorPausa = Color(0xFFFF8566)

/** Números do cronômetro em Libre Baskerville (versão livre e gratuita da Baskerville). */
val FonteRelogio = FontFamily(androidx.compose.ui.text.font.Font(R.font.libre_baskerville))

val EstiloRelogio = TextStyle(fontFamily = FonteRelogio, fontWeight = FontWeight.Normal)

/** Cronômetro com cada dígito numa "casinha" do mesmo tamanho, pra os números não ficarem pulando. */
@Composable
fun RelogioTexto(texto: String, tamanho: androidx.compose.ui.unit.TextUnit, cor: Color) {
    val dens = androidx.compose.ui.platform.LocalDensity.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        texto.forEach { ch ->
            val largura = with(dens) { (tamanho * (if (ch == ':') 0.32f else 0.72f)).toDp() }
            Box(Modifier.width(largura), contentAlignment = Alignment.Center) {
                Text(ch.toString(), style = EstiloRelogio, fontSize = tamanho, color = cor, maxLines = 1, softWrap = false)
            }
        }
    }
}

/**
 * Sessão de leitura em andamento, guardada no celular (sobrevive a fechar o app ou bloquear a tela).
 * Os tempos são calculados por relógio, não por contagem, então nada se perde.
 */
object Foco {
    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("foco", Context.MODE_PRIVATE)

    fun livroAtivo(ctx: Context): String? = sp(ctx).getString("livro", null)

    fun iniciar(ctx: Context, livroId: String) {
        val atual = livroAtivo(ctx)
        if (atual == livroId) return
        if (atual != null) {
            // havia outra leitura aberta: guarda o tempo dela antes de começar a nova
            val s = (lidoMs(ctx) / 1000).toInt()
            if (s >= 60) Biblioteca.livro(ctx, atual)?.let { Biblioteca.registrarSessao(ctx, atual, s, it.posicao) }
        }
        sp(ctx).edit().putString("livro", livroId).putLong("inicio", System.currentTimeMillis())
            .putLong("pausaAcum", 0L).putLong("pausadoDesde", 0L).apply()
    }

    fun pausado(ctx: Context) = sp(ctx).getLong("pausadoDesde", 0L) > 0L

    fun pausar(ctx: Context) {
        if (livroAtivo(ctx) == null || pausado(ctx)) return
        sp(ctx).edit().putLong("pausadoDesde", System.currentTimeMillis()).apply()
    }

    fun continuar(ctx: Context) {
        val desde = sp(ctx).getLong("pausadoDesde", 0L)
        if (desde == 0L) return
        val acum = sp(ctx).getLong("pausaAcum", 0L) + (System.currentTimeMillis() - desde)
        sp(ctx).edit().putLong("pausaAcum", acum).putLong("pausadoDesde", 0L).putLong("pausaAtualZerada", 0L).apply()
    }

    /** Tempo de pausa: total da sessão e só da pausa atual. */
    fun pausaMs(ctx: Context, agora: Long = System.currentTimeMillis()): Long {
        val desde = sp(ctx).getLong("pausadoDesde", 0L)
        return sp(ctx).getLong("pausaAcum", 0L) + if (desde > 0) agora - desde else 0L
    }

    fun pausaAtualMs(ctx: Context, agora: Long = System.currentTimeMillis()): Long {
        val desde = sp(ctx).getLong("pausadoDesde", 0L)
        return if (desde > 0) agora - desde else 0L
    }

    fun lidoMs(ctx: Context, agora: Long = System.currentTimeMillis()): Long {
        val inicio = sp(ctx).getLong("inicio", agora)
        return max(0L, agora - inicio - pausaMs(ctx, agora))
    }

    /** Encerra e devolve os segundos lidos. */
    fun finalizar(ctx: Context): Int {
        val s = (lidoMs(ctx) / 1000).toInt()
        sp(ctx).edit().clear().apply()
        return s
    }
}

fun relogioLongo(ms: Long): String {
    val s = ms / 1000
    return "%02d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60)
}

// ======================= TELA DE FOCO (livro físico) =======================

@Composable
fun TelaFoco(livroId: String, fechar: () -> Unit) {
    val ctx = LocalContext.current
    val livro = remember { Biblioteca.livro(ctx, livroId) }
    if (livro == null) { LaunchedEffect(Unit) { fechar() }; return }

    var abrindo by remember { mutableStateOf(Foco.livroAtivo(ctx) != livroId) }
    var fechando by remember { mutableStateOf<Int?>(null) } // segundos salvos
    var perguntarPagina by remember { mutableStateOf(false) }
    var agora by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var pausado by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        Foco.iniciar(ctx, livroId)
        while (true) { agora = System.currentTimeMillis(); pausado = Foco.pausado(ctx); delay(200) }
    }
    BackHandler(enabled = fechando == null) { fechar() } // a sessão continua contando em segundo plano

    val lido = Foco.lidoMs(ctx, agora)
    val pausaAtual = Foco.pausaAtualMs(ctx, agora)
    val pausaTotal = Foco.pausaMs(ctx, agora)
    val metaHoje = remember { Biblioteca.meta(ctx) }
    val jaHoje = remember { Biblioteca.ultimos7Dias(ctx).last().second }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icones.Voltar, "Voltar", tint = Color.White, modifier = Modifier.clip(CircleShape).clickable { fechar() }.padding(8.dp))
                Spacer(Modifier.weight(1f))
                Text("Livro físico", color = TextoSuave, fontSize = 13.sp)
            }
            Spacer(Modifier.weight(0.8f))
            Icon(Icones.Livro, null, tint = Sol, modifier = Modifier.size(34.dp))
            Spacer(Modifier.height(10.dp))
            Text(livro.titulo, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(36.dp))
            RelogioTexto(relogioLongo(lido), 56.sp, if (pausado) Color.White.copy(alpha = 0.45f) else Color.White
            )
            Text(if (pausado) "leitura pausada" else "lendo", color = TextoSuave, fontSize = 14.sp, letterSpacing = 1.sp)
            Spacer(Modifier.height(4.dp))
            BotaoAmbiente()
            Spacer(Modifier.height(22.dp))
            if (pausado || pausaTotal > 0) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    RelogioTexto(relogioLongo(if (pausado) pausaAtual else pausaTotal), 34.sp, CorPausa.copy(alpha = if (pausado) 1f else 0.55f)
                    )
                    Text(if (pausado) "em pausa" else "pausas no total", color = CorPausa.copy(alpha = 0.8f), fontSize = 13.sp)
                }
            }
            Spacer(Modifier.weight(1f))
            val minHoje = jaHoje + (lido / 60000).toInt()
            Text(
                if (minHoje >= metaHoje) "Meta de hoje batida ✨" else "Hoje: ${formatarDuracao(minHoje)} de ${formatarDuracao(metaHoje)}",
                color = TextoSuave, fontSize = 13.sp
            )
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Box(
                    Modifier.size(76.dp).clip(CircleShape)
                        .background(if (pausado) Sol else Color.White.copy(alpha = 0.12f))
                        .border(1.5.dp, if (pausado) Sol else Color.White.copy(alpha = 0.5f), CircleShape)
                        .clickable { if (pausado) Foco.continuar(ctx) else Foco.pausar(ctx); pausado = !pausado },
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (pausado) "▶" else "❚❚", color = if (pausado) Noite else Color.White, fontSize = 24.sp)
                }
                Button(
                    onClick = { perguntarPagina = true },
                    shape = RoundedCornerShape(40.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Sol, contentColor = Noite),
                    modifier = Modifier.height(58.dp)
                ) { Text("Finalizar", fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp)) }
            }
            Spacer(Modifier.height(10.dp))
            Text("Pode bloquear a tela: o tempo continua contando.", color = TextoSuave.copy(alpha = 0.7f), fontSize = 12.sp)
            Spacer(Modifier.height(16.dp))
        }

        if (perguntarPagina) {
            DialogoPagina(livro, lido,
                cancelar = { perguntarPagina = false },
                confirmar = { pagina, total, terminou ->
                    perguntarPagina = false
                    Ambiente.parar()
                    val s = Foco.finalizar(ctx)
                    var l = Biblioteca.livro(ctx, livroId) ?: livro
                    if (total != null) l = l.copy(total = total)
                    Biblioteca.atualizar(ctx, l)
                    if (s >= 10) Biblioteca.registrarSessao(ctx, livroId, s, pagina?.minus(1) ?: l.posicao)
                    else if (pagina != null) Biblioteca.atualizar(ctx, l.copy(posicao = pagina - 1))
                    if (terminou) Biblioteca.marcarTerminado(ctx, livroId)
                    fechando = s
                })
        }
        if (abrindo) AberturaLivro(livro.titulo) { abrindo = false }
        fechando?.let { s -> FechamentoLivro(livro.titulo, s) { fechar() } }
    }
}

@Composable
fun DialogoPagina(livro: Livro, lidoMs: Long, cancelar: () -> Unit, confirmar: (Int?, Int?, Boolean) -> Unit) {
    var terminou by remember { mutableStateOf(false) }
    var pagina by remember { mutableStateOf("") }
    var total by remember { mutableStateOf(if (livro.total > 0) "" else "") }
    val campo = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Sol, unfocusedBorderColor = CartaoBorda, cursorColor = Sol,
        focusedTextColor = Color.White, unfocusedTextColor = Color.White
    )
    AlertDialog(
        onDismissRequest = cancelar,
        title = { Text("Finalizar leitura") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Você leu ${relogioLongo(lidoMs)}. Quer marcar a página onde parou?", color = TextoSuave)
                OutlinedTextField(pagina, { pagina = it.filter(Char::isDigit).take(5) }, label = { Text("Página (opcional)") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), colors = campo)
                LinhaSwitch("Terminei o livro! 🎉", "Ele vai pra sua estante", terminou) { terminou = it }
                if (livro.total == 0) {
                    OutlinedTextField(total, { total = it.filter(Char::isDigit).take(5) }, label = { Text("Total de páginas (opcional)") },
                        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), colors = campo)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { confirmar(pagina.toIntOrNull()?.coerceAtLeast(1), total.toIntOrNull()?.takeIf { it > 0 }, terminou) }) {
                Text("Salvar progresso", color = Sol, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = cancelar) { Text("Continuar lendo", color = Color.White) } },
        containerColor = Cartao, titleContentColor = Color.White, textContentColor = TextoSuave
    )
}

// ======================= ANIMAÇÕES =======================

private val Papel = Color(0xFFF6EFDF)
private val CapaA = Color(0xFFFF9A52)
private val CapaB = Color(0xFFE0603A)

@Composable
private fun PaginaDesenhada(modifier: Modifier) {
    Canvas(modifier) {
        // sombra da costura (miolo) e espessura das folhas na borda
        drawRect(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.22f), Color.Transparent), startX = 0f, endX = size.width * 0.18f), Offset.Zero, Size(size.width * 0.18f, size.height))
        for (k in 0 until 5) drawLine(Color(0xFFD9CDB0), Offset(size.width - (1.5f + k * 1.6f) * density, 3f * density), Offset(size.width - (1.5f + k * 1.6f) * density, size.height - 3f * density), 0.6f * density)
        val m = size.width * 0.14f
        var y = size.height * 0.14f
        var i = 0
        while (y < size.height * 0.88f) {
            val fim = if (i % 5 == 4) 0.55f else 1f
            drawRoundRect(Color(0xFFCDC3AA), Offset(m, y), Size((size.width - m * 2) * fim, size.height * 0.018f), CornerRadius(4f))
            y += size.height * 0.055f; i++
        }
    }
}

@Composable
private fun CapaDesenhada(titulo: String, modifier: Modifier) {
    Box(modifier.background(Brush.linearGradient(listOf(CapaA, CapaB)))) {
      TexturaCapa(Modifier.fillMaxSize())
      Box(Modifier.fillMaxSize().padding(12.dp)) {
        Text(titulo, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 4,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.Center).padding(start = 6.dp), textAlign = TextAlign.Center)
        Box(Modifier.align(Alignment.BottomCenter).width(26.dp).height(2.dp).background(Color.White.copy(alpha = 0.7f)))
      }
    }
}


/** Livro abre e a "câmera" entra na página. */
@Composable
fun AberturaLivro(titulo: String, aoTerminar: () -> Unit) {
    val capa = remember { Animatable(0f) }
    val zoom = remember { Animatable(1f) }
    val fundo = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        delay(120)
        capa.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        launch { zoom.animateTo(9f, tween(800, easing = FastOutLinearInEasing)) }
        delay(380)
        fundo.animateTo(0f, tween(420))
        aoTerminar()
    }
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = fundo.value }.background(Noite).clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        val w = 150.dp; val h = 212.dp
        Box(
            Modifier.width(w).height(h).graphicsLayer {
                // centraliza o livro aberto e depois mergulha na página da direita
                translationX = capa.value * (w.toPx() / 2) - (zoom.value - 1f) * (w.toPx() * 0.25f)
                scaleX = zoom.value; scaleY = zoom.value
            }
        ) {
            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp)).background(Papel)) {
                PaginaDesenhada(Modifier.fillMaxSize())
            }
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    rotationY = -178f * capa.value
                    cameraDistance = 14f * density
                }
            ) {
                if (capa.value < 0.5f) CapaDesenhada(titulo, Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)))
                else Box(Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }.background(Papel)) { PaginaDesenhada(Modifier.fillMaxSize()) }
            }
        }
    }
}

/** Livro fecha, o marcador desce, e o livro vai pra estante enquanto salva. */
@Composable
fun FechamentoLivro(titulo: String, segundos: Int, aoTerminar: () -> Unit) {
    val capa = remember { Animatable(1f) }    // 1 aberto → 0 fechado
    val marcador = remember { Animatable(0f) }
    val viagem = remember { Animatable(0f) }  // 0 no centro → 1 na estante
    val estante = remember { Animatable(0f) }
    val texto = remember { Animatable(0f) }
    var salvo by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        launch { estante.animateTo(1f, tween(600)) }
        capa.animateTo(0f, tween(850, easing = FastOutSlowInEasing))
        marcador.animateTo(1f, tween(380, easing = LinearOutSlowInEasing))
        delay(150)
        viagem.animateTo(1f, tween(1000, easing = FastOutSlowInEasing))
        if (segundos >= 10) Sino.tocar()
        salvo = true
        texto.animateTo(1f, tween(300))
        delay(1300)
        aoTerminar()
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Noite.copy(alpha = 0.97f)).clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        val w = 140.dp; val h = 198.dp
        val prateleiraY = maxHeight * 0.22f
        // estante minimalista
        Box(Modifier.graphicsLayer { alpha = estante.value; translationY = prateleiraY.toPx() }) {
            Canvas(Modifier.width(240.dp).height(140.dp)) {
                val d = density
                val base = size.height - 14 * d
                // fundinho de madeira atrás
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF241A33), Color(0xFF2E2140))), Offset(0f, 0f), Size(size.width, base), CornerRadius(8 * d), alpha = 0.6f)
                tabua(0f, base, size.width, Color(0xFFB07A45), Color(0xFF7A5230), d, 5)
                listOf("Dom Casmurro", "Iracema", "O Cortiço", "", "Senhora", "O Ateneu", "Lucíola").forEachIndexed { i, t ->
                    if (t.isNotEmpty()) lombadaDe(t, 18 * d + i * 26 * d, base, 26 * d, d)
                }
            }
        }
        // o livro
        val t = viagem.value
        Box(
            Modifier.width(w).height(h).graphicsLayer {
                val alvoX = -11.dp.toPx() // vão da estante
                val alvoY = prateleiraY.toPx() + 56.dp.toPx() - (h.toPx() * 0.5f) / 2f
                translationX = capa.value * (w.toPx() / 2) * (1 - t) + alvoX * t
                translationY = -30.dp.toPx() * (1 - t) + alvoY * t
                val escalaFinalX = 20f / 140f
                scaleX = 1f + (escalaFinalX - 1f) * t
                scaleY = 1f + (0.5f - 1f) * t
            }
        ) {
            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp)).background(Papel)) {
                PaginaDesenhada(Modifier.fillMaxSize())
            }
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    rotationY = -178f * capa.value
                    cameraDistance = 14f * density
                }
            ) {
                if (capa.value < 0.5f) CapaDesenhada(titulo, Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)))
                else Box(Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }.background(Papel)) { PaginaDesenhada(Modifier.fillMaxSize()) }
            }
            // marcador de página (fita) descendo pelo topo
            Box(
                Modifier.align(Alignment.TopEnd).padding(end = 22.dp)
                    .width(12.dp).height(46.dp * marcador.value + 1.dp)
                    .graphicsLayer { translationY = -2.dp.toPx(); alpha = if (marcador.value > 0f) 1f else 0f }
                    .background(Brush.verticalGradient(listOf(Color(0xFFFFD27A), Sol)))
            )
        }
        // texto
        Column(
            Modifier.graphicsLayer { translationY = -maxHeight.toPx() * 0.28f },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(if (salvo) "Progresso salvo" else "Salvando progresso…", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                if (segundos >= 60) "+${formatarDuracao(segundos / 60)} de leitura" else if (segundos >= 10) "+$segundos s de leitura" else "Página marcada",
                color = Sol, fontSize = 16.sp, modifier = Modifier.graphicsLayer { alpha = texto.value }
            )
        }
    }
}

// ======================= INICIAR LEITURA =======================

@Composable
fun DialogoIniciarLeitura(fechar: () -> Unit, abrir: (String) -> Unit) {
    val ctx = LocalContext.current
    val fisicos = remember { Biblioteca.livros(ctx).filter { it.tipo == "fisico" } }
    var titulo by remember { mutableStateOf("") }
    val campo = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Sol, unfocusedBorderColor = CartaoBorda, cursorColor = Sol,
        focusedTextColor = Color.White, unfocusedTextColor = Color.White
    )
    AlertDialog(
        onDismissRequest = fechar,
        title = { Text("O que você vai ler?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Pra livro de papel: o app só conta o tempo. Pra PDF ou EPUB, toque no livro na estante.", color = TextoSuave, fontSize = 13.sp)
                if (fisicos.isNotEmpty()) {
                    fisicos.take(4).forEach { l ->
                        OutlinedButton(
                            onClick = { fechar(); abrir(l.id) }, border = BorderStroke(1.dp, CartaoBorda),
                            shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()
                        ) { Text(l.titulo, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                    Text("ou um livro novo:", color = TextoSuave, fontSize = 12.sp)
                }
                OutlinedTextField(titulo, { titulo = it.take(60) }, placeholder = { Text("Nome do livro (opcional)") },
                    singleLine = true, shape = RoundedCornerShape(12.dp), colors = campo, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val nome = titulo.ifBlank { "Livro físico" }
                val existe = Biblioteca.livros(ctx).any { it.tipo == "fisico" && it.titulo.equals(nome.trim(), true) }
                if (!existe && !Biblioteca.podeAdicionar(ctx)) {
                    fechar(); ErroBus.msg.value = "Sem o Plus, a estante guarda até ${Plus.LIMITE_ESTANTE} livros em andamento"; Plus.pedir()
                } else {
                    val l = Biblioteca.adicionarFisico(ctx, nome)
                    fechar(); abrir(l.id)
                }
            }) { Text("Começar", color = Sol, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = fechar) { Text("Cancelar", color = TextoSuave) } },
        containerColor = Cartao, titleContentColor = Color.White, textContentColor = TextoSuave
    )
}

// ======================= SONS PRA LER =======================

@Composable
fun BotaoAmbiente() {
    var aberto by remember { mutableStateOf(false) }
    var atual by remember { mutableStateOf(Ambiente.tocando) }
    val plus = plusAtivo()
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { Ambiente.parar() } }
    Text(
        if (atual != null) "♫ " + (Ambiente.opcoes.firstOrNull { it.first == atual }?.second?.drop(2) ?: "") else "♫",
        color = if (atual != null) Sol else Color.White, fontSize = 15.sp,
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { aberto = true }.padding(8.dp)
    )
    if (aberto) {
        AlertDialog(
            onDismissRequest = { aberto = false },
            title = { Text("Som pra ler") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!plus) ChamadaPlus("Os sons ambiente são do Plus")
                    Chips(Ambiente.opcoes.map { (id, nome) -> nome to (atual == id) }) { i ->
                        if (!plus) { aberto = false; Plus.pedir() }
                        else { val id = Ambiente.opcoes[i].first; Ambiente.tocar(id); atual = id }
                    }
                    Text("Dica: fica ótimo com fone.", color = TextoSuave, fontSize = 12.sp)
                }
            },
            confirmButton = { TextButton(onClick = { aberto = false }) { Text("Pronto", color = Sol) } },
            dismissButton = { TextButton(onClick = { Ambiente.parar(); atual = null; aberto = false }) { Text("Silêncio", color = TextoSuave) } },
            containerColor = Cartao, titleContentColor = Color.White, textContentColor = TextoSuave
        )
    }
}
