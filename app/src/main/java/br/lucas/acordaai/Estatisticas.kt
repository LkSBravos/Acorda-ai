package br.lucas.acordaai

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

private fun dataDe(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())

@Composable
private fun Cabecalho(titulo: String, sub: String, fechar: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icones.Voltar, "Voltar", tint = Color.White, modifier = Modifier.clip(CircleShape).clickable { fechar() }.padding(8.dp))
        Column(Modifier.padding(start = 4.dp)) {
            Text(titulo, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Text(sub, color = TextoSuave, fontSize = 13.sp)
        }
    }
}

// ======================= ESTATÍSTICAS =======================

@Composable
fun TelaEstatisticas(fechar: () -> Unit) {
    val ctx = LocalContext.current
    val plus = plusAtivo()
    val v by LeituraBus.versao.collectAsState()
    val sessoes = remember(v) { Biblioteca.sessoes(ctx) }
    val livros = remember(v) { Biblioteca.livros(ctx) }
    BackHandler { fechar() }

    val hoje = LocalDate.now()
    val doMes = sessoes.filter { dataDe(it.inicio).toLocalDate().let { d -> d.year == hoje.year && d.month == hoje.month } }
    val doAno = sessoes.filter { dataDe(it.inicio).year == hoje.year }
    val minMes = doMes.sumOf { it.segundos } / 60
    val minAno = doAno.sumOf { it.segundos } / 60
    val maisLonga = sessoes.maxOfOrNull { it.segundos } ?: 0
    val media = if (sessoes.isNotEmpty()) sessoes.sumOf { it.segundos } / sessoes.size else 0
    val comPaginas = sessoes.filter { it.paginas > 0 }
    val ritmo = if (comPaginas.isNotEmpty()) comPaginas.sumOf { it.paginas } / (comPaginas.sumOf { it.segundos } / 3600.0).coerceAtLeast(0.05) else 0.0
    val porHora = IntArray(24).also { a -> sessoes.forEach { a[dataDe(it.inicio).hour] += it.segundos } }
    val horaFav = porHora.indices.maxByOrNull { porHora[it] }?.takeIf { porHora[it] > 0 }
    val livroTop = sessoes.groupBy { it.livroId }.maxByOrNull { (_, l) -> l.sumOf { it.segundos } }
        ?.let { (id, l) -> (livros.firstOrNull { it.id == id }?.titulo ?: l.first().titulo) to l.sumOf { it.segundos } / 60 }
    val porDia = doMes.groupBy { dataDe(it.inicio).dayOfMonth }.mapValues { (_, l) -> l.sumOf { it.segundos } / 60 }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Cabecalho("Estatísticas", "Seu jeito de ler, em números", fechar)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Bloquinho("Este mês", formatarDuracao(minMes), Modifier.weight(1f))
            Bloquinho("Este ano", formatarDuracao(minAno), Modifier.weight(1f))
            Bloquinho("Terminados", "${livros.count { it.terminado > 0 }}", Modifier.weight(1f))
        }
        if (!plus) {
            ChamadaPlus("Calendário de leitura, horário favorito, ritmo de páginas e mais no Plus")
            return@Column
        }

        Bloco("Calendário de ${hoje.month.getDisplayName(TextStyle.FULL, Locale("pt", "BR"))}", null) {
            val primeiro = hoje.withDayOfMonth(1)
            val vazios = primeiro.dayOfWeek.value % 7 // domingo = 0
            val dias = hoje.lengthOfMonth()
            val maximo = (porDia.values.maxOrNull() ?: 1).coerceAtLeast(1)
            Row(Modifier.fillMaxWidth()) {
                listOf("D", "S", "T", "Q", "Q", "S", "S").forEach {
                    Text(it, color = TextoSuave, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                }
            }
            val celulas = List(vazios) { 0 } + (1..dias).toList()
            celulas.chunked(7).forEach { semana ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    semana.forEach { dia ->
                        val min = porDia[dia] ?: 0
                        Box(
                            Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (dia == 0) Color.Transparent
                                    else if (min == 0) CartaoBorda.copy(alpha = 0.5f)
                                    else Sol.copy(alpha = 0.3f + 0.7f * (min / maximo.toFloat()))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (dia > 0) Text("$dia", color = if (min > 0) Noite else TextoSuave, fontSize = 11.sp,
                                fontWeight = if (dia == hoje.dayOfMonth) FontWeight.ExtraBold else FontWeight.Normal)
                        }
                    }
                    repeat(7 - semana.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        Bloco("Quando você mais lê", null) {
            val max = (porHora.maxOrNull() ?: 1).coerceAtLeast(1)
            Row(Modifier.fillMaxWidth().height(90.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
                porHora.forEachIndexed { h, s ->
                    Box(
                        Modifier.weight(1f).fillMaxHeight((s / max.toFloat()).coerceAtLeast(0.03f))
                            .clip(RoundedCornerShape(3.dp)).background(if (h == horaFav) Sol else CartaoBorda)
                    )
                }
            }
            Row(Modifier.fillMaxWidth()) {
                listOf("0h", "6h", "12h", "18h", "23h").forEach { Text(it, color = TextoSuave, fontSize = 10.sp, modifier = Modifier.weight(1f)) }
            }
            Text(
                horaFav?.let { "Seu horário favorito é por volta das ${it}h." } ?: "Leia um pouco pra descobrir seu horário favorito.",
                color = Color.White, fontSize = 13.5.sp
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Bloquinho("Ritmo", if (ritmo > 0) "${ritmo.toInt()} pág/h" else "--", Modifier.weight(1f))
            Bloquinho("Sessão média", formatarDuracao(media / 60), Modifier.weight(1f))
            Bloquinho("Mais longa", formatarDuracao(maisLonga / 60), Modifier.weight(1f))
        }
        livroTop?.let { (titulo, min) ->
            Bloco("Livro que mais te prendeu", null) {
                Text(titulo, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${formatarDuracao(min)} de leitura", color = Sol, fontSize = 14.sp)
            }
        }
        Text("O ritmo considera PDFs e livros físicos com a página marcada.", color = TextoSuave, fontSize = 12.sp)
        Spacer(Modifier.height(20.dp))
    }
}

// ======================= DESAFIO E CONQUISTAS =======================

data class Conquista(val emoji: String, val nome: String, val descricao: String, val ok: Boolean)

fun conquistas(ctx: Context): List<Conquista> {
    val s = Biblioteca.sessoes(ctx)
    val livros = Biblioteca.livros(ctx)
    val terminados = livros.count { it.terminado > 0 }
    val totalMin = s.sumOf { it.segundos } / 60
    val horas = s.map { dataDe(it.inicio).hour }
    val cidades = Passaporte.carimbos(ctx)
    return listOf(
        Conquista("📖", "Primeira página", "Salvar a primeira leitura", s.isNotEmpty()),
        Conquista("🏁", "Primeiro livro", "Terminar um livro", terminados >= 1),
        Conquista("📚", "Devorador", "Terminar 5 livros", terminados >= 5),
        Conquista("🏃", "Maratona", "Ler 1 hora seguida", s.any { it.segundos >= 3600 }),
        Conquista("🔥", "Constância", "7 dias seguidos lendo", Biblioteca.sequencia(ctx) >= 7),
        Conquista("⏳", "Dez horas", "10 horas de leitura no total", totalMin >= 600),
        Conquista("🦉", "Coruja", "Ler depois da meia-noite", horas.any { it in 0..3 }),
        Conquista("🌅", "Madrugador", "Ler antes das 7h", horas.any { it in 4..6 }),
        Conquista("🚌", "Primeira viagem", "Fazer uma viagem com o app", Passaporte.viagens(ctx) >= 1),
        Conquista("🗺️", "Colecionador", "Passar por 25 cidades", cidades.size >= 25),
        Conquista("🧭", "Desbravador", "Passar por 5 estados", cidades.map { it.uf }.toSet().size >= 5),
        Conquista("🛣️", "Estradeiro", "Rodar 1.000 km", Passaporte.km(ctx) >= 1000),
        Conquista("🤝", "Clube do livro", "Entrar num grupo de leitura", Grupos.grupos(ctx).isNotEmpty())
    )
}

@Composable
fun TelaConquistas(fechar: () -> Unit) {
    val ctx = LocalContext.current
    val plus = plusAtivo()
    val v by LeituraBus.versao.collectAsState()
    val sp = remember { ctx.getSharedPreferences("desafio", Context.MODE_PRIVATE) }
    var meta by remember { mutableIntStateOf(sp.getInt("meta", 12)) }
    val ano = LocalDate.now().year
    val lidosAno = remember(v) { Biblioteca.livros(ctx).count { it.terminado > 0 && dataDe(it.terminado).year == ano } }
    val lista = remember(v) { conquistas(ctx) }
    BackHandler { fechar() }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Cabecalho("Conquistas", "Desafio do ano e selos", fechar)
        if (!plus) ChamadaPlus("O desafio de leitura do ano e os selos são do Plus. Dá uma espiada:")

        Bloco("Desafio de $ano", null) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.alpha(if (plus) 1f else 0.5f)) {
                Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
                    AnelMeta(lidosAno / meta.toFloat(), Modifier.fillMaxSize())
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$lidosAno", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                        Text("de $meta", color = TextoSuave, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (lidosAno >= meta) "Desafio cumprido! 🎉" else "Faltam ${meta - lidosAno} livros",
                        color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold
                    )
                    val semanasRestantes = (52 - LocalDate.now().dayOfYear / 7).coerceAtLeast(1)
                    if (lidosAno < meta) Text("Cerca de 1 livro a cada ${(semanasRestantes / (meta - lidosAno).toFloat()).let { if (it < 1) "${(it * 7).toInt().coerceAtLeast(1)} dias" else "${it.toInt()} semanas" }}",
                        color = TextoSuave, fontSize = 12.5.sp)
                }
            }
            Chips(listOf(6, 12, 24, 36, 52).map { "$it livros" to (meta == it) }) { i ->
                if (!plus) Plus.pedir() else { meta = listOf(6, 12, 24, 36, 52)[i]; sp.edit().putInt("meta", meta).apply() }
            }
        }

        Text("Selos (${lista.count { it.ok }}/${lista.size})", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        lista.chunked(3).forEach { linha ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                linha.forEach { c ->
                    val aceso = c.ok && plus
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(18.dp))
                            .background(if (aceso) Sol.copy(alpha = 0.16f) else Cartao.copy(alpha = 0.7f)).padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(if (aceso) c.emoji else "🔒", fontSize = 28.sp, modifier = Modifier.alpha(if (aceso) 1f else 0.6f))
                        Text(c.nome, color = if (aceso) Color.White else TextoSuave, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Text(c.descricao, color = TextoSuave, fontSize = 10.sp, textAlign = TextAlign.Center, lineHeight = 13.sp)
                    }
                }
                repeat(3 - linha.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}
