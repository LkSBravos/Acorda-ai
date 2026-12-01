package app.acordaai

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

object BoasVindas {
    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("boasvindas", Context.MODE_PRIVATE)
    fun tutorialVisto(ctx: Context) = sp(ctx).getBoolean("tutorial", false)
    fun marcarTutorial(ctx: Context) = sp(ctx).edit().putBoolean("tutorial", true).putString("promo", LocalDate.now().toString()).apply()

    /** O que abrir primeiro ao entrar no app (ou null). */
    fun telaInicial(ctx: Context, viagemAtiva: Boolean): String? {
        if (viagemAtiva) return null
        if (!tutorialVisto(ctx)) return "tela:tutorial"
        if (Plus.ativo.value) return null
        val hoje = LocalDate.now().toString()
        if (sp(ctx).getString("promo", "") == hoje) return null
        sp(ctx).edit().putString("promo", hoje).apply()
        return "tela:promo"
    }
}

// ======================= animações reaproveitáveis =======================

@Composable
internal fun tempoLoop(ms: Int): Float {
    val t = rememberInfiniteTransition(label = "loop")
    val v by t.animateFloat(0f, 1f, infiniteRepeatable(tween(ms, easing = LinearEasing), RepeatMode.Restart), label = "v")
    return v
}

private fun DrawScope.estrelinhas(qtd: Int, brilho: Float) {
    var s = 13L
    fun r(): Float { s = s * 16807 % 2147483647; return (s / 2147483647.0).toFloat() }
    repeat(qtd) { k ->
        val a = 0.25f + 0.55f * (0.5f + 0.5f * sin(brilho * 6.28f + k).toFloat())
        drawCircle(Color.White.copy(alpha = a), (1f + r() * 1.8f) * density, Offset(r() * size.width, r() * size.height * 0.7f))
    }
}

/** Ônibus/ponto andando até o destino; o alarme toca ao chegar. */
@Composable
fun AnimAlarme(modifier: Modifier) {
    val t = tempoLoop(5200)
    Canvas(modifier) {
        val w = size.width; val h = size.height; val d = density
        estrelinhas(22, t)
        val rota = Path().apply { moveTo(w * 0.08f, h * 0.78f); cubicTo(w * 0.35f, h * 0.2f, w * 0.6f, h * 1.0f, w * 0.86f, h * 0.42f) }
        val pm = PathMeasure().apply { setPath(rota, false) }
        val prog = (t / 0.72f).coerceAtMost(1f)
        drawPath(rota, Color.White.copy(alpha = 0.14f), style = Stroke(9 * d, cap = StrokeCap.Round))
        val feito = Path(); pm.getSegment(0f, pm.length * prog, feito, true)
        drawPath(feito, Sol, style = Stroke(9 * d, cap = StrokeCap.Round))
        val fim = pm.getPosition(pm.length)
        val chegou = t > 0.72f
        if (chegou) {
            val p = ((t - 0.72f) / 0.28f)
            for (k in 0..2) { val f = (p * 2 + k / 3f) % 1f; drawCircle(Sol.copy(alpha = (1 - f) * 0.6f), 14 * d + f * 46 * d, Offset(fim.x, fim.y - 22 * d), style = Stroke(3 * d)) }
        }
        pino(fim.x, fim.y, 14 * d)
        val eu = pm.getPosition(pm.length * prog)
        drawCircle(Color.White, 10 * d, eu); drawCircle(Sol, 6.5f * d, eu)
        // "zzz" enquanto dorme, sino quando chega
        if (!chegou) {
            listOf(0f, 0.33f, 0.66f).forEachIndexed { k, o ->
                val f = (t * 3 + o) % 1f
                drawContext.canvas.nativeCanvas.drawText("z", eu.x + 10 * d + f * 18 * d, eu.y - 14 * d - f * 30 * d,
                    android.graphics.Paint().apply { color = android.graphics.Color.argb(((1 - f) * 220).toInt(), 255, 255, 255); textSize = (11 + k * 3) * d; isFakeBoldText = true })
            }
        } else {
            val bx = w * 0.5f; val by = h * 0.2f; val bal = sin(t * 60f) * 14f
            rotate(bal, Offset(bx, by - 18 * d)) {
                val sino = Path().apply { moveTo(bx - 20 * d, by + 14 * d); quadraticBezierTo(bx - 18 * d, by - 22 * d, bx, by - 22 * d); quadraticBezierTo(bx + 18 * d, by - 22 * d, bx + 20 * d, by + 14 * d); close() }
                drawPath(sino, Sol); drawCircle(Sol, 5 * d, Offset(bx, by + 18 * d))
            }
        }
    }
}

@Composable
fun AnimRelogio(modifier: Modifier) {
    val t = tempoLoop(4000)
    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height * 0.5f); val r = size.minDimension * 0.32f; val d = density
        drawCircle(CartaoBorda, r, c, style = Stroke(12 * d))
        drawArc(Brush.sweepGradient(listOf(Sol, SolForte, Sol)), -90f, 360f * (1 - t), false, Offset(c.x - r, c.y - r), Size(r * 2, r * 2), style = Stroke(12 * d, cap = StrokeCap.Round))
        val p = android.graphics.Paint().apply { color = android.graphics.Color.WHITE; textSize = 34 * d; textAlign = android.graphics.Paint.Align.CENTER; isFakeBoldText = true }
        drawContext.canvas.nativeCanvas.drawText("${(10 * (1 - t)).toInt().coerceAtLeast(1)} min", c.x, c.y + 12 * d, p)
        // fone de ouvido girando em volta
        val a = t * 2 * PI
        val fx = c.x + (r + 34 * d) * kotlin.math.cos(a).toFloat(); val fy = c.y + (r + 34 * d) * kotlin.math.sin(a).toFloat()
        drawArc(Color.White, 200f, 140f, false, Offset(fx - 14 * d, fy - 14 * d), Size(28 * d, 28 * d), style = Stroke(3.5f * d, cap = StrokeCap.Round))
        drawRoundRect(Sol, Offset(fx - 17 * d, fy - 2 * d), Size(7 * d, 12 * d), CornerRadius(3 * d))
        drawRoundRect(Sol, Offset(fx + 10 * d, fy - 2 * d), Size(7 * d, 12 * d), CornerRadius(3 * d))
    }
}

@Composable
fun AnimNotificacoes(modifier: Modifier) {
    val t = tempoLoop(4500)
    val itens = listOf("Passando por Campinas - SP" to "Faltam 96 km até São Paulo - SP", "Passando por Jundiaí - SP" to "Faltam 52 km · ~45 min", "Acorda! Você está chegando" to "Faltam cerca de 10 min")
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) {
        itens.forEachIndexed { i, (a, b) ->
            val aparece = ((t * 3.4f - i) ).coerceIn(0f, 1f)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = aparece; translationY = (1 - aparece) * -40f }
                    .clip(RoundedCornerShape(18.dp)).background(Color(0xFFF4F1FF)).padding(12.dp)
            ) {
                Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Brush.linearGradient(listOf(Sol, SolForte))), contentAlignment = Alignment.Center) {
                    Text(if (i == 2) "⏰" else "📍", fontSize = 16.sp)
                }
                Spacer(Modifier.width(10.dp))
                Column { Text(a, color = Color(0xFF1B1840), fontSize = 14.sp, fontWeight = FontWeight.Bold); Text(b, color = Color(0xFF5B5880), fontSize = 12.sp) }
            }
        }
    }
}

@Composable
fun AnimLivro(modifier: Modifier) {
    val t = tempoLoop(4200)
    val abre = when { t < 0.15f -> 0f; t < 0.4f -> (t - 0.15f) / 0.25f; t < 0.75f -> 1f; t < 0.95f -> 1 - (t - 0.75f) / 0.2f; else -> 0f }
    val ease = FastOutSlowInEasing.transform(abre)
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(Modifier.width(110.dp).height(156.dp).graphicsLayer { translationX = ease * 55 * density }) {
            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp)).background(Color(0xFFF6EFDF)).padding(14.dp)) {
                Canvas(Modifier.fillMaxSize()) { var y = 0f; while (y < size.height) { drawRect(Color(0xFFCDC3AA), Offset(0f, y), Size(size.width * if ((y / 12).toInt() % 5 == 4) 0.55f else 1f, 2f * density)); y += 12 * density } }
            }
            Box(
                Modifier.fillMaxSize().graphicsLayer { transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f); rotationY = -175f * ease; cameraDistance = 14 * density }
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (ease < 0.5f) Brush.linearGradient(listOf(Color(0xFFFF9A52), Color(0xFFE0603A))) else Brush.linearGradient(listOf(Color(0xFFF6EFDF), Color(0xFFF6EFDF)))),
                contentAlignment = Alignment.Center
            ) {
                if (ease < 0.5f) { TexturaCapa(Modifier.fillMaxSize()); Text("Seu livro", color = Color.White, fontWeight = FontWeight.Bold) }
            }
        }
        Text(relogioLongo((t * 2700_000).toLong()), style = EstiloRelogio, fontSize = 22.sp, color = Color.White,
            modifier = Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
fun AnimJogos(modifier: Modifier) {
    val t = tempoLoop(1800)
    val emojis = listOf("🦫", "🦉", "🃏", "🧠", "🐍", "💣", "💡", "🔢")
    Column(modifier, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        emojis.chunked(4).forEachIndexed { l, linha ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                linha.forEachIndexed { i, e ->
                    val k = l * 4 + i
                    val pulo = abs(sin((t * 2 * PI + k * 0.7).toFloat()))
                    Box(Modifier.size(64.dp).graphicsLayer { translationY = -pulo * 14 * density }.clip(RoundedCornerShape(18.dp)).background(Cartao), contentAlignment = Alignment.Center) {
                        Text(e, fontSize = 30.sp)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
fun AnimPassaporte(modifier: Modifier) {
    val ctx = LocalContext.current
    val t = tempoLoop(5000)
    val cidades = androidx.compose.runtime.remember { Cidades.todas(ctx).filterIndexed { i, _ -> i % 3 == 0 } }
    val visitadas = listOf(-23.55 to -46.63, -22.9 to -43.2, -25.43 to -49.27, -19.92 to -43.94, -12.97 to -38.5, -3.73 to -38.52, -15.78 to -47.93, -30.03 to -51.23)
    Canvas(modifier) {
        fun pt(la: Double, lo: Double) = Offset(((lo + 74.5) / 40.5 * size.width).toFloat(), ((5.8 - la) / 40.0 * size.height).toFloat())
        cidades.forEach { drawCircle(Color.White.copy(alpha = 0.16f), 1.1f * density, pt(it.lat, it.lon)) }
        visitadas.forEachIndexed { i, (la, lo) ->
            val a = ((t * visitadas.size * 1.2f) - i).coerceIn(0f, 1f)
            if (a > 0) { val p = pt(la, lo); drawCircle(Sol.copy(alpha = 0.25f * a), 12 * density * a, p); drawCircle(Sol.copy(alpha = a), 4 * density, p) }
        }
    }
}

@Composable
fun AnimEstanteCaindo(modifier: Modifier) {
    val t = tempoLoop(3600)
    val titulos = listOf("Dom Casmurro", "Iracema", "O Cortiço", "Senhora", "O Ateneu", "Lucíola", "Helena")
    Canvas(modifier) {
        val d = density; val base = size.height * 0.72f; val lw = 30 * d; val x0 = size.width / 2 - titulos.size * lw / 2
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF241A33), Color(0xFF3A2A4A))), Offset(size.width * 0.06f, base - 150 * d), Size(size.width * 0.88f, 150 * d), CornerRadius(10 * d), alpha = 0.7f)
        tabua(size.width * 0.06f, base, size.width * 0.88f, Color(0xFFB07A45), Color(0xFF7A5230), d, 2)
        titulos.forEachIndexed { i, tt ->
            val a = ((t * 1.6f * titulos.size) - i).coerceIn(0f, 1f)
            val e = FastOutSlowInEasing.transform(a)
            if (e > 0f) translate(top = -(1 - e) * 220 * d) { lombadaDe(tt, x0 + i * lw, base, lw, d, alpha = e) }
        }
    }
}

@Composable
fun AnimChuvaEAurora(modifier: Modifier) {
    val t = tempoLoop(3000)
    Canvas(modifier) {
        val d = density
        listOf(Color(0xFF5EE6A8), Color(0xFF7C8CFF)).forEachIndexed { k, cor ->
            val path = Path(); val y0 = size.height * (0.18f + k * 0.12f); path.moveTo(0f, y0)
            var x = 0f
            while (x <= size.width) { path.lineTo(x, y0 + sin(x / size.width * 6.28f * 1.4f + t * 6.28f + k).toFloat() * 22 * d); x += 10 * d }
            path.lineTo(size.width, y0 + 120 * d); path.lineTo(0f, y0 + 120 * d); path.close()
            drawPath(path, Brush.verticalGradient(listOf(cor.copy(alpha = 0.45f), Color.Transparent), startY = y0 - 20 * d, endY = y0 + 120 * d))
        }
        var s = 3L; fun r(): Float { s = s * 16807 % 2147483647; return (s / 2147483647.0).toFloat() }
        repeat(50) {
            val x = r() * size.width; val f = (r() + t * (0.8f + r() * 0.4f)) % 1f; val y = f * size.height
            drawLine(Color(0xFFBFD4FF).copy(alpha = 0.5f), Offset(x, y), Offset(x - 3 * d, y + 14 * d), 1.6f * d, StrokeCap.Round)
        }
    }
}

// ======================= TUTORIAL =======================

private data class Pagina(val titulo: String, val texto: String, val anim: @Composable (Modifier) -> Unit)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TelaTutorial(fechar: () -> Unit) {
    val ctx = LocalContext.current
    val paginas = listOf(
        Pagina("Durma na viagem.\nA gente te acorda.", "Escolha a cidade de destino e pode dormir. O Acorda Aí acompanha o GPS e toca o alarme antes de você chegar, mesmo com a tela bloqueada.") { AnimAlarme(it) },
        Pagina("Do seu jeito", "Acorde pelo tempo que falta (5 a 30 min) ou pela distância. Escolha qualquer som, inclusive suas músicas, e deixe tocar só no fone pra não incomodar ninguém.") { AnimRelogio(it) },
        Pagina("Sempre sabendo onde está", "Acordou no susto? Uma notificação mostra a cidade por onde você está passando e quanto falta. Se o GPS perder sinal, o app estima a chegada.") { AnimNotificacoes(it) },
        Pagina("Boa viagem, com mapa", "Ao partir, o trem sai da estação te desejando boa viagem. Durante o caminho, um mapa mostra onde você está, o trajeto feito e o destino. E um toque avisa no WhatsApp quem vai te buscar.") { AnimMapa(it) },
        Pagina("Leia no caminho", "Adicione PDF, EPUB ou leia um livro de papel com o cronômetro. Meta diária, sequência de dias, grupo de leitura com amigos e uma estante pros livros que você terminar.") { AnimLivro(it) },
        Pagina("Uma estante do seu jeito", "Os livros que você termina vão pra estante. Arraste tudo pra onde quiser e decore com flores coloridas, samambaias, luzinhas e um gatinho com roupinhas.") { AnimGatoEstante(it) },
        Pagina("Jogos pra passar o tempo", "Paciência, 21, Capivara Corre, Coruja Voa, Cobrinha, Campo Minado e mais. Tudo funciona sem internet.") { AnimJogos(it) },
        Pagina("✦ Acorda Aí Plus", "Passaporte das cidades, gatinho com roupinhas e todas as decorações, aviso automático no WhatsApp, sons pra ler, céus exclusivos e jogos extras. Pagamento único pelo Pix. E chamando 3 amigos você ganha uma semana grátis.") { AnimPassaporte(it) },
    )
    val estado = rememberPagerState(pageCount = { paginas.size })
    val escopo = rememberCoroutineScope()
    fun concluir() { BoasVindas.marcarTutorial(ctx); fechar() }
    val restaurar = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { BoasVindas.marcarTutorial(ctx); if (!Backup.restaurar(ctx, uri)) ErroBus.msg.value = "Esse arquivo não é um backup do Acorda Aí" }
    }
    BackHandler { if (estado.currentPage > 0) escopo.launch { estado.animateScrollToPage(estado.currentPage - 1) } else concluir() }

    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 14.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(1f))
            Text("Pular", color = TextoSuave, fontSize = 15.sp, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { concluir() }.padding(10.dp))
        }
        HorizontalPager(estado, modifier = Modifier.weight(1f)) { i ->
            val p = paginas[i]
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(28.dp)).background(Brush.verticalGradient(listOf(Color(0xFF1B2A6B), Cartao))).padding(18.dp)) {
                    p.anim(Modifier.fillMaxSize())
                }
                Spacer(Modifier.height(22.dp))
                Text(p.titulo, color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, lineHeight = 31.sp)
                Spacer(Modifier.height(10.dp))
                Text(p.texto, color = TextoSuave, fontSize = 15.sp, textAlign = TextAlign.Center, lineHeight = 21.sp)
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            repeat(paginas.size) { i ->
                val on = estado.currentPage == i
                Box(Modifier.padding(3.dp).height(8.dp).width(if (on) 24.dp else 8.dp).clip(CircleShape).background(if (on) Sol else CartaoBorda))
            }
        }
        Spacer(Modifier.height(16.dp))
        val ultima = estado.currentPage == paginas.lastIndex
        Button(
            onClick = { if (ultima) concluir() else escopo.launch { estado.animateScrollToPage(estado.currentPage + 1) } },
            shape = RoundedCornerShape(20.dp), colors = ButtonDefaults.buttonColors(containerColor = Sol, contentColor = Noite),
            modifier = Modifier.fillMaxWidth().height(58.dp)
        ) { Text(if (ultima) "Começar" else "Próximo", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold) }
        if (ultima) Text("Já usava o Acorda Aí? Restaurar backup", color = TextoSuave, fontSize = 13.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clickable { restaurar.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }.padding(top = 8.dp))
        if (ultima) Text("Conhecer o Plus", color = Sol, fontSize = 14.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clickable { BoasVindas.marcarTutorial(ctx); NavBus.tela.value = "tela:plus" }.padding(12.dp))
    }
}

// ======================= PROMO DIÁRIA DO PLUS =======================

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TelaPromoPlus(fechar: () -> Unit) {
    val destaques = listOf(
        Pagina("Seu passaporte de viagens", "Cada cidade vira um carimbo e o mapa do Brasil vai se acendendo.") { AnimPassaporte(it) },
        Pagina("Uma estante só sua", "Gatinho com 7 pelagens e 10 roupinhas, flores de todas as cores, samambaias penduradas, luzinhas e fundos. Arrume do seu jeito.") { AnimGatoEstante(it) },
        Pagina("Avise quem te espera", "Na hora certa, o app lembra de mandar no WhatsApp: \"tô chegando, faltam 20 min\". Ninguém fica esperando à toa.") { AnimMapa(it) },
        Pagina("Céus e sons exclusivos", "Aurora, chuva de meteoros, praia e cerrado. Chuva, trem e lareira enquanto você lê.") { AnimChuvaEAurora(it) },
        Pagina("Acorde com calma", "Despertar suave que sobe aos poucos e toques exclusivos de passarinhos, sino e marimba.") { AnimRelogio(it) },
        Pagina("Mais jogos e fases", "Fases extras, Paciência tirando 3 e visuais especiais: capivara de chapéu, carta dourada.") { AnimJogos(it) },
    )
    val estado = rememberPagerState(pageCount = { destaques.size })
    LaunchedEffect(estado) {
        while (true) { delay(3800); estado.animateScrollToPage((estado.currentPage + 1) % destaques.size) }
    }
    BackHandler { fechar() }
    val brilho = tempoLoop(2400)

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF3A2368), Noite, Noite)))) {
        Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth()) {
                Spacer(Modifier.weight(1f))
                Text("✕", color = TextoSuave, fontSize = 20.sp, modifier = Modifier.clip(CircleShape).clickable { fechar() }.padding(10.dp))
            }
            Text("✦", color = Sol, fontSize = 34.sp, modifier = Modifier.graphicsLayer { scaleX = 0.9f + 0.2f * sin(brilho * 6.28f).toFloat(); scaleY = scaleX; rotationZ = brilho * 360f })
            Text("Acorda Aí Plus", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
            Text("Deixe cada viagem e cada leitura mais gostosa", color = TextoSuave, fontSize = 14.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            HorizontalPager(estado, modifier = Modifier.weight(1f)) { i ->
                val p = destaques[i]
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(28.dp)).background(Brush.verticalGradient(listOf(Color(0xFF1B2A6B), Cartao))).padding(16.dp)) {
                        p.anim(Modifier.fillMaxSize())
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(p.titulo, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Text(p.texto, color = TextoSuave, fontSize = 14.sp, textAlign = TextAlign.Center, lineHeight = 20.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.Center) {
                repeat(destaques.size) { i ->
                    val on = estado.currentPage == i
                    Box(Modifier.padding(3.dp).height(7.dp).width(if (on) 22.dp else 7.dp).clip(CircleShape).background(if (on) Sol else CartaoBorda))
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().height(62.dp).clip(RoundedCornerShape(22.dp))
                .background(Brush.horizontalGradient(listOf(Sol, SolForte, Sol), startX = -400f + brilho * 1200f, endX = 400f + brilho * 1200f))
                .clickable { NavBus.tela.value = "tela:plus" }, contentAlignment = Alignment.Center) {
                Text("Quero o Plus · R$ 14,49 pra sempre", color = Noite, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
            }
            Text("Pagamento único pelo Pix · libera na hora", color = TextoSuave, fontSize = 12.5.sp, modifier = Modifier.padding(top = 8.dp))
            Text("Agora não", color = TextoSuave, fontSize = 14.sp, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { fechar() }.padding(12.dp))
        }
    }
}
