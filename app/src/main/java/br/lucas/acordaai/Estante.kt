package br.lucas.acordaai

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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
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
    var plantas by remember { mutableStateOf(spE(ctx).getBoolean("plantas", true)) }
    var luz by remember { mutableStateOf(spE(ctx).getBoolean("luz", true)) }
    var detalhe by remember { mutableStateOf<Livro?>(null) }
    val e = if (plus) ESTILOS_ESTANTE[estilo] else ESTILOS_ESTANTE[0]
    val usarPlantas = plus && plantas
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

        val porPrateleira = 9
        val prateleiras = maxOf(3, (livros.size + porPrateleira - 1) / porPrateleira)
        BoxWithConstraints(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(e.fundo, androidx.compose.ui.graphics.lerp(e.fundo, Color.Black, 0.3f))))
        ) {
            val alturaPrat = 150.dp
            Canvas(
                Modifier.fillMaxWidth().height(alturaPrat * prateleiras + 16.dp)
                    .pointerInput(livros) {
                        detectTapGestures { toque ->
                            val d = density
                            val lw = (size.width - 40 * d) / porPrateleira
                            val prat = ((toque.y - 8 * d) / (150 * d)).toInt()
                            val col = ((toque.x - 20 * d) / lw).toInt()
                            livros.getOrNull(prat * porPrateleira + col)?.let { detalhe = it }
                        }
                    }
            ) {
                val d = density
                val lw = (size.width - 40 * d) / porPrateleira
                for (p in 0 until prateleiras) {
                    val base = 8 * d + (p + 1) * 150 * d - 18 * d
                    if (usarLuz) drawOval(
                        Brush.radialGradient(listOf(Color(0xFFFFD27A).copy(alpha = 0.22f), Color.Transparent), center = Offset(size.width / 2, base - 70 * d), radius = size.width * 0.5f),
                        Offset(0f, base - 140 * d), Size(size.width, 160 * d)
                    )
                    livros.drop(p * porPrateleira).take(porPrateleira).forEachIndexed { i, l -> lombada(l, 20 * d + i * lw, base, lw, d) }
                    if (usarPlantas) {
                        val qtd = livros.drop(p * porPrateleira).take(porPrateleira).size
                        if (qtd < porPrateleira - 1) planta(20 * d + (porPrateleira - 1) * lw + lw * 0.1f, base, d, p)
                    }
                    drawRoundRect(e.madeira, Offset(8 * d, base), Size(size.width - 16 * d, 12 * d), CornerRadius(3 * d))
                    drawRect(e.sombra, Offset(14 * d, base + 12 * d), Size(size.width - 28 * d, 5 * d))
                }
            }
        }
        if (livros.isEmpty()) {
            Text(
                "Quando terminar um livro, ele vem morar aqui. Marque como terminado ao finalizar a leitura, ou segurando o dedo no livro.",
                color = TextoSuave, fontSize = 13.5.sp, lineHeight = 19.sp
            )
        }

        Text("Decorar a estante", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        if (!plus) ChamadaPlus("Escolha a madeira, coloque plantinhas e uma luz quentinha com o Plus")
        Chips(ESTILOS_ESTANTE.mapIndexed { i, s -> s.nome to (plus && estilo == i) }) { i ->
            if (!plus) Plus.pedir() else { estilo = i; spE(ctx).edit().putInt("estilo", i).apply() }
        }
        LinhaSwitch("Plantinhas", null, usarPlantas) { if (!plus) Plus.pedir() else { plantas = it; spE(ctx).edit().putBoolean("plantas", it).apply() } }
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

private fun DrawScope.lombada(l: Livro, x: Float, base: Float, lw: Float, d: Float) {
    val h = l.titulo.hashCode() and 0x7fffffff
    val cor = CORES_LOMBADA[h % CORES_LOMBADA.size]
    val alt = (88 + (h / 7) % 34) * d
    val larg = lw * (0.72f + ((h / 3) % 20) / 100f)
    val inclinado = (h / 11) % 9 == 0
    val desenhar: DrawScope.() -> Unit = {
        drawRoundRect(cor, Offset(x, base - alt), Size(larg, alt), CornerRadius(3 * d))
        drawRect(Color.Black.copy(alpha = 0.12f), Offset(x + larg * 0.82f, base - alt), Size(larg * 0.18f, alt))
        drawRect(Color.White.copy(alpha = 0.45f), Offset(x + larg * 0.18f, base - alt + 10 * d), Size(larg * 0.64f, 2 * d))
        drawRect(Color.White.copy(alpha = 0.45f), Offset(x + larg * 0.18f, base - 14 * d), Size(larg * 0.64f, 2 * d))
        // título na vertical
        val p = android.graphics.Paint().apply {
            color = android.graphics.Color.argb(220, 25, 20, 45); textSize = 9.5f * d; isAntiAlias = true
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
        }
        val texto = l.titulo.take(18)
        drawContext.canvas.nativeCanvas.apply {
            save(); translate(x + larg / 2 + 3.5f * d, base - 20 * d); rotate(-90f)
            drawText(texto, 0f, 0f, p); restore()
        }
    }
    if (inclinado) rotate(-8f, Offset(x, base)) { desenhar() } else desenhar()
}

private fun DrawScope.planta(x: Float, base: Float, d: Float, semente: Int) {
    drawRoundRect(Color(0xFFE07A5F), Offset(x, base - 22 * d), Size(26 * d, 22 * d), CornerRadius(4 * d))
    drawRect(Color(0xFFC0634A), Offset(x - 2 * d, base - 24 * d), Size(30 * d, 5 * d))
    val verde = listOf(Color(0xFF5EE6A8), Color(0xFF3FAF6E))
    val cx = x + 13 * d
    if (semente % 2 == 0) {
        listOf(-35f, -10f, 15f, 40f).forEachIndexed { i, a ->
            rotate(a, Offset(cx, base - 24 * d)) {
                drawOval(verde[i % 2], Offset(cx - 5 * d, base - 64 * d), Size(10 * d, 40 * d))
            }
        }
    } else {
        drawRoundRect(verde[1], Offset(cx - 5 * d, base - 60 * d), Size(10 * d, 38 * d), CornerRadius(5 * d))
        drawRoundRect(verde[0], Offset(cx - 15 * d, base - 48 * d), Size(8 * d, 20 * d), CornerRadius(4 * d))
        drawRoundRect(verde[0], Offset(cx + 7 * d, base - 54 * d), Size(8 * d, 22 * d), CornerRadius(4 * d))
    }
}
