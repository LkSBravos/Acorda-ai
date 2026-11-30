package br.lucas.acordaai

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

private fun jsp2(ctx: Context) = ctx.applicationContext.getSharedPreferences("jogos", Context.MODE_PRIVATE)
private fun recorde(ctx: Context, chave: String) = jsp2(ctx).getInt(chave, 0)
private fun salvarRecorde(ctx: Context, chave: String, v: Int) {
    if (v > recorde(ctx, chave)) jsp2(ctx).edit().putInt(chave, v).apply()
}

/** Faixa de mensagem por cima do jogo ("Toque pra começar", "Fim de jogo"…). */
@Composable
private fun Aviso(titulo: String, sub: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(Noite.copy(alpha = 0.82f)).padding(horizontal = 22.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(titulo, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        Text(sub, color = TextoSuave, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}

// ======================= CAPIVARA CORRE (estilo dinossauro) =======================

private class Corrida {
    var w = 0f; var h = 0f; var d = 1f
    var y = 0f; var vy = 0f
    var velocidade = 0f
    var distancia = 0f
    var proximo = 0f
    var passo = 0f
    var estado = 0 // 0 pronto, 1 correndo, 2 bateu
    val obstaculos = ArrayList<FloatArray>() // x, largura, altura, tipo(0 cacto, 1 pedra, 2 pássaro), alturaVoo
    val nuvens = ArrayList<FloatArray>()

    fun reiniciar() {
        y = 0f; vy = 0f; velocidade = 300f * d; distancia = 0f; proximo = w * 0.9f; obstaculos.clear(); estado = 1
    }

    fun pular() {
        when (estado) {
            0, 2 -> reiniciar()
            1 -> if (y <= 0.5f) vy = 880f * d
        }
    }

    fun avancar(dt: Float) {
        if (nuvens.isEmpty() && w > 0) repeat(4) { nuvens += floatArrayOf(Random.nextFloat() * w, h * (0.08f + Random.nextFloat() * 0.3f), 0.5f + Random.nextFloat()) }
        nuvens.forEach { it[0] -= velocidade.coerceAtLeast(60f * d) * 0.15f * dt; if (it[0] < -80 * d) it[0] = w + 40 * d }
        if (estado != 1) return
        velocidade = (velocidade + 9f * d * dt).coerceAtMost(720f * d)
        distancia += velocidade * dt
        passo += velocidade * dt
        vy -= 2700f * d * dt
        y = (y + vy * dt).coerceAtLeast(0f)
        if (y == 0f) vy = 0f
        obstaculos.forEach { it[0] -= velocidade * dt }
        obstaculos.removeAll { it[0] + it[1] < -20 }
        if (obstaculos.lastOrNull()?.let { it[0] < proximo } != false) {
            val tipo = when {
                distancia > 2500 * d && Random.nextFloat() < 0.22f -> 2
                Random.nextFloat() < 0.35f -> 1
                else -> 0
            }
            val (lw, lh) = when (tipo) {
                0 -> (18f + Random.nextInt(3) * 10f) to (36f + Random.nextFloat() * 22f)
                1 -> (30f + Random.nextFloat() * 14f) to (20f + Random.nextFloat() * 10f)
                else -> 34f to 22f
            }
            val voo = if (tipo == 2) (if (Random.nextBoolean()) 18f else 62f) * d else 0f
            obstaculos += floatArrayOf(w + 20 * d, lw * d, lh * d, tipo.toFloat(), voo)
            proximo = w - (velocidade * (0.75f + Random.nextFloat() * 0.85f) + 150 * d)
        }
        // colisão (com margem pra ficar justo)
        val cx = w * 0.16f; val cw = 46f * d; val ch = 30f * d
        val chao = h * 0.78f
        val topo = chao - y - ch
        for (o in obstaculos) {
            val oTopo = chao - o[4] - o[2]
            val oBase = chao - o[4]
            val sobrepoeX = cx + cw - 8 * d > o[0] + 4 * d && cx + 8 * d < o[0] + o[1] - 4 * d
            val sobrepoeY = topo + 6 * d < oBase && chao - y - 4 * d > oTopo
            if (sobrepoeX && sobrepoeY) { estado = 2; break }
        }
    }
}

private fun DrawScope.capivara(x: Float, base: Float, d: Float, passo: Float, parada: Boolean, chapeu: Boolean = false) {
    val marrom = Color(0xFFB07A45); val escuro = Color(0xFF7A5230)
    val fase = if (parada) 0f else sin(passo / (14f * d))
    // pernas
    drawRoundRect(escuro, Offset(x + 8 * d, base - 10 * d), Size(7 * d, 10 * d + fase * 3 * d), CornerRadius(3 * d))
    drawRoundRect(escuro, Offset(x + 32 * d, base - 10 * d), Size(7 * d, 10 * d - fase * 3 * d), CornerRadius(3 * d))
    // corpo
    drawRoundRect(marrom, Offset(x, base - 34 * d), Size(46 * d, 26 * d), CornerRadius(13 * d))
    // cabeça
    drawRoundRect(marrom, Offset(x + 30 * d, base - 42 * d), Size(26 * d, 20 * d), CornerRadius(9 * d))
    drawRoundRect(escuro, Offset(x + 48 * d, base - 38 * d), Size(9 * d, 12 * d), CornerRadius(5 * d))
    drawCircle(escuro, 3.5f * d, Offset(x + 36 * d, base - 42 * d))
    drawCircle(Color(0xFF1B1840), 2.2f * d, Offset(x + 45 * d, base - 35 * d))
    if (chapeu) {
        val palha = Color(0xFFE8C872)
        drawOval(palha, Offset(x + 26 * d, base - 46 * d), Size(32 * d, 7 * d))
        drawRoundRect(palha, Offset(x + 33 * d, base - 56 * d), Size(18 * d, 12 * d), CornerRadius(5 * d))
        drawRect(Color(0xFFE0603A), Offset(x + 33 * d, base - 48 * d), Size(18 * d, 3 * d))
    }
}

private fun DrawScope.obstaculo(o: FloatArray, chao: Float, d: Float, asa: Float) {
    val x = o[0]; val lw = o[1]; val lh = o[2]; val tipo = o[3].toInt(); val voo = o[4]
    when (tipo) {
        0 -> { // mandacaru
            val verde = Color(0xFF3FAF6E)
            drawRoundRect(verde, Offset(x + lw * 0.3f, chao - lh), Size(lw * 0.4f, lh), CornerRadius(lw * 0.2f))
            drawRoundRect(verde, Offset(x, chao - lh * 0.72f), Size(lw * 0.3f, lh * 0.36f), CornerRadius(lw * 0.15f))
            drawRoundRect(verde, Offset(x + lw * 0.7f, chao - lh * 0.85f), Size(lw * 0.3f, lh * 0.4f), CornerRadius(lw * 0.15f))
        }
        1 -> drawRoundRect(Color(0xFF8E96B8), Offset(x, chao - lh), Size(lw, lh), CornerRadius(lh * 0.5f))
        else -> { // bem-te-vi
            val y = chao - voo - lh
            drawOval(Color(0xFFFFD447), Offset(x, y + lh * 0.25f), Size(lw * 0.8f, lh * 0.7f))
            drawCircle(Color(0xFF5A4630), lh * 0.3f, Offset(x + lw * 0.18f, y + lh * 0.3f))
            val a = if (asa > 0) -lh * 0.35f else lh * 0.25f
            val p = Path().apply { moveTo(x + lw * 0.3f, y + lh * 0.45f); lineTo(x + lw * 0.65f, y + lh * 0.45f + a); lineTo(x + lw * 0.75f, y + lh * 0.5f); close() }
            drawPath(p, Color(0xFF7A5E3A))
        }
    }
}

@Composable
fun ColumnScope.CapivaraCorre() {
    val ctx = LocalContext.current
    val dens = LocalDensity.current.density
    val jogo = remember { Corrida().apply { d = dens } }
    var tique by remember { mutableLongStateOf(0L) }
    var recordeAtual by remember { mutableIntStateOf(recorde(ctx, "corrida_recorde")) }
    LaunchedEffect(Unit) {
        var ultimo = 0L
        while (true) {
            withFrameNanos { t ->
                val dt = if (ultimo == 0L) 0f else ((t - ultimo) / 1e9f).coerceAtMost(0.04f)
                ultimo = t
                val antes = jogo.estado
                jogo.avancar(dt)
                if (antes == 1 && jogo.estado == 2) {
                    val pts = (jogo.distancia / (10 * dens)).toInt()
                    salvarRecorde(ctx, "corrida_recorde", pts); recordeAtual = recorde(ctx, "corrida_recorde")
                }
                tique = t
            }
        }
    }
    val pontos = (jogo.distancia / (10 * dens)).toInt()
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Placa("Metros", "${if (tique >= 0) pontos else 0}")
        Placa("Recorde", "$recordeAtual")
    }
    Spacer(Modifier.height(12.dp))
    Box(
        Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(24.dp)).background(Cartao.copy(alpha = 0.5f))
            .onSizeChanged { jogo.w = it.width.toFloat(); jogo.h = it.height.toFloat() }
            .pointerInput(Unit) { detectTapGestures { jogo.pular() } },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            tique.let { }
            val d = dens
            val chao = size.height * 0.78f
            jogo.nuvens.forEach { n ->
                val c = Color.White.copy(alpha = 0.18f)
                drawCircle(c, 14 * d * n[2], Offset(n[0], n[1])); drawCircle(c, 18 * d * n[2], Offset(n[0] + 16 * d * n[2], n[1] - 4 * d))
                drawCircle(c, 12 * d * n[2], Offset(n[0] + 32 * d * n[2], n[1]))
            }
            drawRect(Color(0xFF2A3570).copy(alpha = 0.6f), Offset(0f, chao), Size(size.width, size.height - chao))
            drawLine(Color.White.copy(alpha = 0.5f), Offset(0f, chao), Offset(size.width, chao), 2 * d)
            var gx = -(jogo.passo % (40 * d))
            while (gx < size.width) { drawCircle(Color.White.copy(alpha = 0.2f), 1.5f * d, Offset(gx, chao + 12 * d)); gx += 40 * d }
            val asa = sin(jogo.passo / (20 * d))
            jogo.obstaculos.forEach { obstaculo(it, chao, d, asa) }
            capivara(size.width * 0.16f, chao - jogo.y, d, jogo.passo, jogo.y > 0f || jogo.estado != 1, Skins.usar(Skins.capivara) == 1)
        }
        when (jogo.estado) {
            0 -> Aviso("Capivara Corre", "Toque na tela pra pular os obstáculos", Modifier.align(Alignment.TopCenter).padding(top = 24.dp))
            2 -> Aviso("Ops! ${pontos} m", "Toque pra correr de novo", Modifier.align(Alignment.TopCenter).padding(top = 24.dp))
        }
    }
}

// ======================= CORUJA VOA (estilo flappy) =======================

private class Voo {
    var w = 0f; var h = 0f; var d = 1f
    var y = 0f; var vy = 0f; var estado = 0; var pontos = 0; var asa = 0f
    val canos = ArrayList<FloatArray>() // x, centroDoVão, contado(0/1)

    fun reiniciar() { y = h * 0.45f; vy = 0f; canos.clear(); pontos = 0; estado = 1 }
    fun bater() { when (estado) { 0, 2 -> reiniciar(); 1 -> vy = -470f * d } }

    fun avancar(dt: Float) {
        asa += dt * 12
        if (estado != 1) return
        vy += 1500f * d * dt
        y += vy * dt
        val vel = 165f * d
        canos.forEach { it[0] -= vel * dt }
        canos.removeAll { it[0] < -80 * d }
        if (canos.isEmpty() || canos.last()[0] < w - 230 * d) {
            canos += floatArrayOf(w + 30 * d, h * (0.28f + Random.nextFloat() * 0.44f), 0f)
        }
        val cx = w * 0.28f; val r = 15f * d; val largura = 62f * d; val vao = 168f * d
        for (c in canos) {
            if (c[2] == 0f && c[0] + largura < cx) { c[2] = 1f; pontos++ }
            if (cx + r > c[0] && cx - r < c[0] + largura && (y - r < c[1] - vao / 2 || y + r > c[1] + vao / 2)) estado = 2
        }
        if (y > h - r || y < r) estado = 2
    }
}

@Composable
fun ColumnScope.CorujaVoa() {
    val ctx = LocalContext.current
    val dens = LocalDensity.current.density
    val jogo = remember { Voo().apply { d = dens } }
    var tique by remember { mutableLongStateOf(0L) }
    var rec by remember { mutableIntStateOf(recorde(ctx, "coruja_recorde")) }
    LaunchedEffect(Unit) {
        var ultimo = 0L
        while (true) withFrameNanos { t ->
            val dt = if (ultimo == 0L) 0f else ((t - ultimo) / 1e9f).coerceAtMost(0.04f)
            ultimo = t
            val antes = jogo.estado
            jogo.avancar(dt)
            if (antes == 1 && jogo.estado == 2) { salvarRecorde(ctx, "coruja_recorde", jogo.pontos); rec = recorde(ctx, "coruja_recorde") }
            tique = t
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Placa("Pontos", "${if (tique >= 0) jogo.pontos else 0}")
        Placa("Recorde", "$rec")
    }
    Spacer(Modifier.height(12.dp))
    Box(
        Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(24.dp)).background(Brush.verticalGradient(listOf(Color(0xFF1B2A6B), Noite)))
            .onSizeChanged { jogo.w = it.width.toFloat(); jogo.h = it.height.toFloat(); if (jogo.estado == 0) jogo.y = it.height * 0.45f }
            .pointerInput(Unit) { detectTapGestures { jogo.bater() } },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            tique.let { }
            val d = dens
            // lua e estrelas
            drawCircle(Color(0xFFFFF1CC), 26 * d, Offset(size.width * 0.8f, size.height * 0.14f))
            var s = 5L
            fun r(): Float { s = s * 16807 % 2147483647; return (s / 2147483647.0).toFloat() }
            repeat(30) { drawCircle(Color.White.copy(alpha = 0.3f + r() * 0.5f), (0.8f + r() * 1.4f) * d, Offset(r() * size.width, r() * size.height)) }
            val largura = 62f * d; val vao = 168f * d
            jogo.canos.forEach { c ->
                val tronco = Color(0xFF6B4A33); val folha = Color(0xFF3FAF6E)
                drawRoundRect(tronco, Offset(c[0], -20f), Size(largura, c[1] - vao / 2 + 20f), CornerRadius(10 * d))
                drawRoundRect(folha, Offset(c[0] - 6 * d, c[1] - vao / 2 - 18 * d), Size(largura + 12 * d, 18 * d), CornerRadius(9 * d))
                drawRoundRect(tronco, Offset(c[0], c[1] + vao / 2), Size(largura, size.height), CornerRadius(10 * d))
                drawRoundRect(folha, Offset(c[0] - 6 * d, c[1] + vao / 2), Size(largura + 12 * d, 18 * d), CornerRadius(9 * d))
            }
            // coruja
            val cx = size.width * 0.28f; val cy = jogo.y
            val asa = sin(jogo.asa) * 6 * d
            val buraqueira = Skins.usar(Skins.coruja) == 1
            val corpo = if (buraqueira) Color(0xFFC9A878) else Color(0xFFB08D69)
            if (buraqueira) {
                drawLine(Color(0xFFD9C9A0), Offset(cx - 4 * d, cy + 14 * d), Offset(cx - 5 * d, cy + 26 * d), 2.5f * d)
                drawLine(Color(0xFFD9C9A0), Offset(cx + 6 * d, cy + 14 * d), Offset(cx + 7 * d, cy + 26 * d), 2.5f * d)
            }
            drawOval(if (buraqueira) Color(0xFFA88A5E) else Color(0xFF9A7B5C), Offset(cx - 22 * d, cy - 6 * d + asa), Size(14 * d, 18 * d))
            drawCircle(corpo, 16 * d, Offset(cx, cy))
            drawCircle(Color(0xFFE9DCC6), 10 * d, Offset(cx + 4 * d, cy + 4 * d))
            if (buraqueira) repeat(4) { k -> drawCircle(Color.White.copy(alpha = 0.7f), 1.6f * d, Offset(cx - 8 * d + k * 3 * d, cy - 13 * d + (k % 2) * 3 * d)) }
            drawCircle(if (buraqueira) Sol else Color.White, 6 * d, Offset(cx - 1 * d, cy - 5 * d)); drawCircle(if (buraqueira) Sol else Color.White, 6 * d, Offset(cx + 10 * d, cy - 5 * d))
            drawCircle(Noite, 3 * d, Offset(cx, cy - 5 * d)); drawCircle(Noite, 3 * d, Offset(cx + 11 * d, cy - 5 * d))
            val bico = Path().apply { moveTo(cx + 3 * d, cy); lineTo(cx + 8 * d, cy); lineTo(cx + 5.5f * d, cy + 5 * d); close() }
            drawPath(bico, Sol)
        }
        when (jogo.estado) {
            0 -> Aviso("Coruja Voa", "Toque pra bater as asas e passar entre as árvores", Modifier.align(Alignment.TopCenter).padding(top = 24.dp))
            2 -> Aviso("Fim de voo: ${jogo.pontos}", "Toque pra voar de novo", Modifier.align(Alignment.TopCenter).padding(top = 24.dp))
        }
    }
}

// ======================= COBRINHA =======================

@Composable
fun ColumnScope.Cobrinha() {
    val ctx = LocalContext.current
    val n = 15
    val cobra = remember { mutableStateListOf(7 * n + 5, 7 * n + 4, 7 * n + 3) }
    var dir by remember { mutableIntStateOf(1) } // 0 cima 1 dir 2 baixo 3 esq
    var proxDir by remember { mutableIntStateOf(1) }
    var comida by remember { mutableIntStateOf(7 * n + 10) }
    var estado by remember { mutableIntStateOf(0) }
    var pontos by remember { mutableIntStateOf(0) }
    var rec by remember { mutableIntStateOf(recorde(ctx, "cobrinha_recorde")) }

    fun reiniciar() {
        cobra.clear(); cobra.addAll(listOf(7 * n + 5, 7 * n + 4, 7 * n + 3)); dir = 1; proxDir = 1; comida = 7 * n + 10; pontos = 0; estado = 1
    }
    LaunchedEffect(estado) {
        while (estado == 1) {
            delay((165 - pontos * 3L).coerceAtLeast(70))
            dir = proxDir
            val c = cobra.first(); val l = c / n; val col = c % n
            val (nl, nc) = when (dir) { 0 -> l - 1 to col; 1 -> l to col + 1; 2 -> l + 1 to col; else -> l to col - 1 }
            val novo = nl * n + nc
            if (nl !in 0 until n || nc !in 0 until n || (novo in cobra && novo != cobra.last())) {
                estado = 2; salvarRecorde(ctx, "cobrinha_recorde", pontos); rec = recorde(ctx, "cobrinha_recorde"); break
            }
            cobra.add(0, novo)
            if (novo == comida) {
                pontos++
                comida = (0 until n * n).filter { it !in cobra }.randomOrNull() ?: 0
            } else cobra.removeAt(cobra.lastIndex)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Placa("Pontos", "$pontos"); Placa("Recorde", "$rec")
    }
    Spacer(Modifier.height(8.dp))
    Text("Arraste o dedo pra virar a cobrinha.", color = TextoSuave, fontSize = 13.sp)
    Spacer(Modifier.height(10.dp))
    var acum by remember { mutableStateOf(Offset.Zero) }
    Box(
        Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(22.dp)).background(Cartao)
            .pointerInput(Unit) {
                detectTapGestures { if (estado != 1) reiniciar() }
            }
            .pointerInput(Unit) {
                detectDragGestures(onDragStart = { acum = Offset.Zero; if (estado != 1) reiniciar() }) { m, delta ->
                    m.consume(); acum += delta
                    if (abs(acum.x) > 28 || abs(acum.y) > 28) {
                        val nd = if (abs(acum.x) > abs(acum.y)) (if (acum.x > 0) 1 else 3) else (if (acum.y > 0) 2 else 0)
                        if ((nd + 2) % 4 != dir) proxDir = nd
                        acum = Offset.Zero
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize().padding(8.dp)) {
            val c = size.width / n
            for (i in 0 until n * n) if ((i / n + i % n) % 2 == 0) drawRect(Color.White.copy(alpha = 0.025f), Offset((i % n) * c, (i / n) * c), Size(c, c))
            drawCircle(SolForte, c * 0.36f, Offset((comida % n + 0.5f) * c, (comida / n + 0.5f) * c))
            cobra.forEachIndexed { k, p ->
                val cor = androidx.compose.ui.graphics.lerp(Color(0xFF5EE6A8), Color(0xFF1F8A70), k / cobra.size.toFloat())
                drawRoundRect(cor, Offset((p % n) * c + c * 0.08f, (p / n) * c + c * 0.08f), Size(c * 0.84f, c * 0.84f), CornerRadius(c * 0.3f))
            }
            val cab = cobra.first()
            drawCircle(Noite, c * 0.1f, Offset((cab % n + 0.5f) * c, (cab / n + 0.38f) * c))
        }
        when (estado) {
            0 -> Aviso("Cobrinha", "Toque pra começar")
            2 -> Aviso("Fim de jogo: $pontos", "Toque pra jogar de novo")
        }
    }
}

// ======================= CAMPO MINADO =======================

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ColumnScope.CampoMinado() {
    val ctx = LocalContext.current
    val cols = 9; val linhas = 12; val minas = 16
    var semente by remember { mutableIntStateOf(0) }
    val bombas = remember(semente) { mutableStateListOf<Int>() }
    val abertas = remember(semente) { mutableStateListOf<Int>() }
    val bandeiras = remember(semente) { mutableStateListOf<Int>() }
    var estado by remember(semente) { mutableIntStateOf(0) } // 0 novo, 1 jogando, 2 perdeu, 3 venceu
    var modoBandeira by remember { mutableStateOf(false) }
    var inicio by remember(semente) { mutableLongStateOf(0L) }
    var agora by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var melhor by remember { mutableIntStateOf(jsp2(ctx).getInt("minado_melhor", 0)) }
    LaunchedEffect(estado) { while (estado == 1) { agora = System.currentTimeMillis(); delay(500) } }

    fun vizinhos(i: Int) = buildList {
        val l = i / cols; val c = i % cols
        for (dl in -1..1) for (dc in -1..1) if (dl != 0 || dc != 0) {
            val nl = l + dl; val nc = c + dc
            if (nl in 0 until linhas && nc in 0 until cols) add(nl * cols + nc)
        }
    }
    fun conta(i: Int) = vizinhos(i).count { it in bombas }
    fun abrir(i: Int) {
        if (estado >= 2 || i in bandeiras || i in abertas) return
        if (estado == 0) {
            val proibidas = vizinhos(i) + i
            bombas.addAll((0 until cols * linhas).filter { it !in proibidas }.shuffled().take(minas))
            estado = 1; inicio = System.currentTimeMillis(); agora = inicio
        }
        if (i in bombas) { estado = 2; abertas.addAll(bombas); return }
        val fila = ArrayDeque(listOf(i))
        while (fila.isNotEmpty()) {
            val x = fila.removeFirst()
            if (x in abertas || x in bandeiras) continue
            abertas.add(x)
            if (conta(x) == 0) vizinhos(x).filter { it !in abertas }.forEach { fila.add(it) }
        }
        if (abertas.size == cols * linhas - minas) {
            estado = 3
            val t = ((System.currentTimeMillis() - inicio) / 1000).toInt()
            if (melhor == 0 || t < melhor) { melhor = t; jsp2(ctx).edit().putInt("minado_melhor", t).apply() }
        }
    }
    fun marcar(i: Int) {
        if (estado >= 2 || i in abertas) return
        if (i in bandeiras) bandeiras.remove(i) else bandeiras.add(i)
    }

    val segundos = if (estado == 1) ((agora - inicio) / 1000).toInt() else if (estado >= 2) ((agora - inicio) / 1000).toInt() else 0
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Placa("Minas", "${minas - bandeiras.size}")
        Placa("Tempo", "${segundos}s")
        Spacer(Modifier.weight(1f))
        BotaoJogo(if (modoBandeira) "🚩 Bandeira" else "⛏ Cavar", destaque = modoBandeira) { modoBandeira = !modoBandeira }
    }
    Spacer(Modifier.height(6.dp))
    Text(
        if (melhor > 0) "Toque pra cavar, segure pra pôr bandeira. Melhor tempo: ${melhor}s" else "Toque pra cavar, segure pra pôr bandeira.",
        color = TextoSuave, fontSize = 12.sp
    )
    Spacer(Modifier.height(10.dp))
    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
        val gap = 4.dp
        val lado = minOf((maxWidth - gap * (cols - 1)) / cols, (maxHeight - gap * (linhas - 1)) / linhas)
        Column(Modifier.align(Alignment.TopCenter), verticalArrangement = Arrangement.spacedBy(gap)) {
            for (l in 0 until linhas) Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                for (c in 0 until cols) {
                    val i = l * cols + c
                    val aberta = i in abertas
                    val k = if (aberta && i !in bombas) conta(i) else 0
                    Box(
                        Modifier.size(lado).clip(RoundedCornerShape(7.dp))
                            .background(
                                when {
                                    aberta && i in bombas -> Vermelho.copy(alpha = 0.8f)
                                    aberta -> Color(0xFF10163A)
                                    else -> Color(0xFF2C3870)
                                }
                            )
                            .combinedClickable(
                                onClick = { if (modoBandeira) marcar(i) else abrir(i) },
                                onLongClick = { marcar(i) }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            aberta && i in bombas -> Text("✹", color = Color.White, fontSize = (lado.value * 0.5f).sp)
                            aberta && k > 0 -> Text(
                                "$k", fontWeight = FontWeight.ExtraBold, fontSize = (lado.value * 0.5f).sp,
                                color = listOf(Color(0xFF7C8CFF), Verde, Sol, SolForte, Vermelho, Color(0xFFB57CFF), Color.White, Color.White)[k - 1]
                            )
                            i in bandeiras -> Text("🚩", fontSize = (lado.value * 0.42f).sp)
                        }
                    }
                }
            }
        }
    }
    if (estado == 2) DialogoVitoria("Boom! 💥", "Você achou uma mina. Bora de novo?", "Novo jogo") { semente++ }
    if (estado == 3) DialogoVitoria("Campo limpo! 🎉", "Você terminou em ${segundos}s.", "Novo jogo") { semente++ }
}

// ======================= 21 (BLACKJACK) =======================

private fun pontos21(m: List<Carta>): Int {
    var t = m.sumOf { minOf(it.valor, 10) }
    if (m.any { it.valor == 1 } && t + 10 <= 21) t += 10
    return t
}

@Composable
fun ColumnScope.Blackjack() {
    val ctx = LocalContext.current
    var fichas by remember { mutableIntStateOf(jsp2(ctx).getInt("bj_fichas", 1000)) }
    var aposta by remember { mutableIntStateOf(50) }
    val baralho = remember { mutableStateListOf<Carta>() }
    val jogador = remember { mutableStateListOf<Carta>() }
    val banca = remember { mutableStateListOf<Carta>() }
    var fase by remember { mutableIntStateOf(0) } // 0 apostando, 1 sua vez, 2 resultado
    var resultado by remember { mutableStateOf("") }
    var apostaRodada by remember { mutableIntStateOf(0) }

    fun salvar() { jsp2(ctx).edit().putInt("bj_fichas", fichas).apply() }
    fun comprar(): Carta {
        if (baralho.size < 15) { baralho.clear(); baralho.addAll(List(4) { (0..3).flatMap { n -> (1..13).map { Carta(it, n, true) } } }.flatten().shuffled()) }
        return baralho.removeAt(baralho.lastIndex)
    }
    fun encerrar(msg: String, ganho: Int) {
        fichas += ganho; salvar(); resultado = msg; fase = 2
        if (fichas <= 0) { fichas = 500; salvar(); resultado += "\nVocê ganhou 500 fichas pra continuar." }
    }
    fun vezDaBanca() {
        while (pontos21(banca) < 17) banca.add(comprar())
        val p = pontos21(jogador); val b = pontos21(banca)
        when {
            b > 21 -> encerrar("A banca estourou! +$apostaRodada", apostaRodada * 2)
            p > b -> encerrar("Você ganhou! +$apostaRodada", apostaRodada * 2)
            p == b -> encerrar("Empate. Aposta devolvida.", apostaRodada)
            else -> encerrar("A banca ganhou. −$apostaRodada", 0)
        }
    }
    fun distribuir() {
        if (aposta > fichas) aposta = fichas
        apostaRodada = aposta; fichas -= aposta
        jogador.clear(); banca.clear()
        jogador.add(comprar()); banca.add(comprar()); jogador.add(comprar()); banca.add(comprar())
        fase = 1
        val bjJog = pontos21(jogador) == 21; val bjBanca = pontos21(banca) == 21
        when {
            bjJog && bjBanca -> encerrar("Os dois fizeram 21! Empate.", apostaRodada)
            bjJog -> encerrar("Blackjack! +${apostaRodada * 3 / 2}", apostaRodada + apostaRodada * 3 / 2)
            bjBanca -> encerrar("A banca fez Blackjack. −$apostaRodada", 0)
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Placa("Fichas", "$fichas")
        if (fase != 0) Placa("Aposta", "$apostaRodada")
    }
    Spacer(Modifier.height(12.dp))
    Column(
        Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(26.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF1F6B4E), Color(0xFF144434))))
            .border(3.dp, Color(0xFF6B4A33), RoundedCornerShape(26.dp)).padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cw = (maxWidth / 6.2f); val ch = cw * 1.4f
            Column {
                Text(
                    if (fase == 1) "Banca" else if (banca.isEmpty()) "Banca" else "Banca: ${pontos21(banca)}",
                    color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp
                )
                Spacer(Modifier.height(6.dp))
                MaoCartas(banca, cw, ch, esconderSegunda = fase == 1)
            }
        }
        if (fase == 2) {
            Text(resultado, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        } else if (fase == 0) {
            Text("Faça sua aposta", color = Color.White.copy(alpha = 0.85f), fontSize = 17.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cw = (maxWidth / 6.2f); val ch = cw * 1.4f
            Column {
                MaoCartas(jogador, cw, ch, false)
                Spacer(Modifier.height(6.dp))
                Text(if (jogador.isEmpty()) "Você" else "Você: ${pontos21(jogador)}", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    if (fase == 1) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            BotaoJogo("Pedir carta", destaque = true, modifier = Modifier.weight(1f)) {
                jogador.add(comprar())
                if (pontos21(jogador) > 21) encerrar("Estourou! −$apostaRodada", 0)
                else if (pontos21(jogador) == 21) vezDaBanca()
            }
            BotaoJogo("Parar", modifier = Modifier.weight(1f)) { vezDaBanca() }
            if (jogador.size == 2 && fichas >= apostaRodada) {
                BotaoJogo("Dobrar", modifier = Modifier.weight(1f)) {
                    fichas -= apostaRodada; apostaRodada *= 2
                    jogador.add(comprar())
                    if (pontos21(jogador) > 21) encerrar("Estourou! −$apostaRodada", 0) else vezDaBanca()
                }
            }
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            listOf(10, 50, 100, 250).forEach { v ->
                Box(
                    Modifier.size(50.dp).clip(androidx.compose.foundation.shape.CircleShape)
                        .background(if (aposta == v) Sol else Cartao)
                        .border(2.dp, if (aposta == v) Color.White else CartaoBorda, androidx.compose.foundation.shape.CircleShape)
                        .combinedClickableSimples { if (v <= fichas) aposta = v },
                    contentAlignment = Alignment.Center
                ) { Text("$v", color = if (aposta == v) Noite else Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
            }
            Spacer(Modifier.weight(1f))
            BotaoJogo(if (fase == 2) "Nova mão" else "Distribuir", destaque = true) { distribuir() }
        }
    }
}

@Composable
private fun MaoCartas(cartas: List<Carta>, cw: androidx.compose.ui.unit.Dp, ch: androidx.compose.ui.unit.Dp, esconderSegunda: Boolean) {
    Box(Modifier.height(ch)) {
        cartas.forEachIndexed { i, c ->
            Box(Modifier.offset(x = cw * 0.62f * i)) {
                if (esconderSegunda && i == 1) VersoCarta(cw, ch) else FaceCarta(c, cw, ch, false) {}
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.combinedClickableSimples(acao: () -> Unit) = this.combinedClickable(onClick = acao)

// ======================= miniaturas =======================

fun DrawScope.miniaturaNova(j: Jogo) {
    val w = size.width; val h = size.height; val d = density
    when (j) {
        Jogo.BLACKJACK -> {
            drawRoundRect(Color(0xFF1F6B4E), Offset(0f, 0f), size, CornerRadius(16 * d))
            listOf(-1, 1).forEachIndexed { k, s ->
                val cw = h * 0.42f; val ch = h * 0.6f
                drawRoundRect(Color.White, Offset(w / 2 - cw / 2 + s * cw * 0.32f, h * 0.2f + k * 4 * d), Size(cw, ch), CornerRadius(6 * d))
                drawCircle(if (k == 0) Noite else Vermelho, cw * 0.15f, Offset(w / 2 + s * cw * 0.32f, h * 0.5f + k * 4 * d))
            }
        }
        Jogo.CAPIVARA -> {
            drawLine(Color.White.copy(alpha = 0.5f), Offset(0f, h * 0.8f), Offset(w, h * 0.8f), 2 * d)
            capivara(w * 0.18f, h * 0.8f - 10 * d, d * 0.9f, 0f, true)
            obstaculo(floatArrayOf(w * 0.72f, 22 * d, 40 * d, 0f, 0f), h * 0.8f, d, 0f)
        }
        Jogo.CORUJA -> {
            drawRoundRect(Color(0xFF6B4A33), Offset(w * 0.62f, 0f), Size(26 * d, h * 0.3f), CornerRadius(6 * d))
            drawRoundRect(Color(0xFF6B4A33), Offset(w * 0.62f, h * 0.68f), Size(26 * d, h * 0.32f), CornerRadius(6 * d))
            drawCircle(Color(0xFFB08D69), 14 * d, Offset(w * 0.35f, h * 0.48f))
            drawCircle(Color.White, 5 * d, Offset(w * 0.33f, h * 0.44f)); drawCircle(Color.White, 5 * d, Offset(w * 0.4f, h * 0.44f))
            drawCircle(Noite, 2.5f * d, Offset(w * 0.335f, h * 0.44f)); drawCircle(Noite, 2.5f * d, Offset(w * 0.405f, h * 0.44f))
        }
        Jogo.COBRINHA -> {
            val c = 12 * d
            listOf(0 to 0, 1 to 0, 2 to 0, 2 to 1, 3 to 1, 4 to 1).forEachIndexed { k, (x, y) ->
                drawRoundRect(androidx.compose.ui.graphics.lerp(Color(0xFF5EE6A8), Color(0xFF1F8A70), k / 6f),
                    Offset(w * 0.2f + x * c * 1.1f, h * 0.35f + y * c * 1.1f), Size(c, c), CornerRadius(4 * d))
            }
            drawCircle(SolForte, 5 * d, Offset(w * 0.8f, h * 0.5f))
        }
        Jogo.MINADO -> {
            val c = h * 0.2f; val g = 4 * d
            val x0 = (w - (c * 4 + g * 3)) / 2; val y0 = (h - (c * 3 + g * 2)) / 2
            for (i in 0 until 12) {
                val aberta = i in setOf(0, 1, 4, 5, 8)
                drawRoundRect(if (aberta) Color(0xFF10163A) else Color(0xFF2C3870), Offset(x0 + (i % 4) * (c + g), y0 + (i / 4) * (c + g)), Size(c, c), CornerRadius(4 * d))
            }
            drawCircle(Vermelho, c * 0.25f, Offset(x0 + 3 * (c + g) + c / 2, y0 + 2 * (c + g) + c / 2))
        }
        else -> {}
    }
}
