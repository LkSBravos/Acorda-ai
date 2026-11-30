package br.lucas.acordaai

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class Carimbo(val nome: String, val uf: String, val lat: Double, val lon: Double, val data: Long)

/** Guarda as cidades por onde a pessoa passou nas viagens. */
object Passaporte {
    val versao = MutableStateFlow(0)
    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("passaporte", Context.MODE_PRIVATE)

    fun carimbos(ctx: Context): List<Carimbo> {
        val arr = JSONArray(sp(ctx).getString("lista", "[]"))
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Carimbo(o.getString("n"), o.getString("u"), o.getDouble("la"), o.getDouble("lo"), o.getLong("d"))
        }
    }

    /** rotulo no formato "Cidade - UF". */
    fun carimbar(ctx: Context, rotulo: String) {
        val partes = rotulo.split(" - ")
        if (partes.size != 2) return
        val (nome, uf) = partes
        val lista = carimbos(ctx)
        if (lista.any { it.nome == nome && it.uf == uf }) return
        val c = Cidades.todas(ctx).firstOrNull { it.nome == nome && it.uf == uf } ?: return
        val arr = JSONArray()
        (lista + Carimbo(nome, uf, c.lat, c.lon, System.currentTimeMillis())).forEach {
            arr.put(JSONObject().put("n", it.nome).put("u", it.uf).put("la", it.lat).put("lo", it.lon).put("d", it.data))
        }
        sp(ctx).edit().putString("lista", arr.toString()).apply()
        versao.value++
    }

    fun somarKm(ctx: Context, km: Double) {
        if (km <= 0 || km > 5) return // ignora saltos estranhos do GPS
        sp(ctx).edit().putFloat("km", (sp(ctx).getFloat("km", 0f) + km.toFloat())).apply()
    }

    fun km(ctx: Context) = sp(ctx).getFloat("km", 0f).toDouble()
    fun viagens(ctx: Context) = sp(ctx).getInt("viagens", 0)
    fun novaViagem(ctx: Context) { sp(ctx).edit().putInt("viagens", viagens(ctx) + 1).apply(); versao.value++ }
}

private val CORES_CARIMBO = listOf(Color(0xFFFF8566), Color(0xFF7C8CFF), Color(0xFF5EE6A8), Sol, Color(0xFFB57CFF), Color(0xFF4FC3F7))

@Composable
fun CartaoPassaporte(abrir: () -> Unit) {
    val ctx = LocalContext.current
    val v by Passaporte.versao.collectAsState()
    val lista = remember(v) { Passaporte.carimbos(ctx) }
    val estados = lista.map { it.uf }.toSet().size
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Cartao.copy(alpha = 0.9f))
            .border(1.dp, CartaoBorda, RoundedCornerShape(20.dp)).clickable(onClick = abrir).padding(14.dp)
    ) {
        Text("🗺️", fontSize = 28.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Passaporte de viagens", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(6.dp)); SeloPlus()
            }
            Text(
                if (lista.isEmpty()) "Suas cidades viram carimbos durante as viagens"
                else "${lista.size} ${if (lista.size == 1) "cidade" else "cidades"} · $estados ${if (estados == 1) "estado" else "estados"}",
                color = TextoSuave, fontSize = 12.5.sp
            )
        }
        Text("›", color = Sol, fontSize = 24.sp)
    }
}

@Composable
fun TelaPassaporte(fechar: () -> Unit) {
    val ctx = LocalContext.current
    val plus = plusAtivo()
    val v by Passaporte.versao.collectAsState()
    val lista = remember(v) { Passaporte.carimbos(ctx).sortedByDescending { it.data } }
    val todas = remember { Cidades.todas(ctx) }
    val estados = lista.map { it.uf }.toSet()
    val fmt = remember { SimpleDateFormat("dd MMM yy", Locale("pt", "BR")) }
    BackHandler { fechar() }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icones.Voltar, "Voltar", tint = Color.White, modifier = Modifier.clip(CircleShape).clickable { fechar() }.padding(8.dp))
            Text("Passaporte", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 4.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Bloquinho("Cidades", "${lista.size}", Modifier.weight(1f))
            Bloquinho("Estados", "${estados.size}/27", Modifier.weight(1f))
            Bloquinho("Rodados", "${Passaporte.km(ctx).toInt()} km", Modifier.weight(1f))
            Bloquinho("Viagens", "${Passaporte.viagens(ctx)}", Modifier.weight(1f))
        }

        // mapa: cada cidade do Brasil é um pontinho; as visitadas acendem
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(24.dp)).background(Color(0xFF0E1433))) {
            Canvas(
                Modifier.fillMaxSize().padding(14.dp).let { if (plus) it else it.blur(10.dp) }
            ) {
                fun ponto(lat: Double, lon: Double) = Offset(
                    ((lon + 74.5) / 40.5 * size.width).toFloat(),
                    ((5.8 - lat) / 40.0 * size.height).toFloat()
                )
                todas.forEach { drawCircle(Color.White.copy(alpha = 0.16f), 1.1f * density, ponto(it.lat, it.lon)) }
                lista.forEach {
                    val p = ponto(it.lat, it.lon)
                    drawCircle(Sol.copy(alpha = 0.25f), 9f * density, p)
                    drawCircle(Sol, 3.6f * density, p)
                }
            }
            if (!plus) Box(Modifier.align(Alignment.Center).padding(24.dp)) {
                ChamadaPlus("O mapa do Brasil acendendo com as suas cidades é do Plus")
            }
        }
        if (estados.isNotEmpty()) {
            Text("Estados: " + estados.sorted().joinToString("  "), color = TextoSuave, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }

        Text("Carimbos", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        if (lista.isEmpty()) {
            Text("Ligue uma viagem e deixe o aviso de cidade ativo: cada cidade por onde você passar vira um carimbo aqui.",
                color = TextoSuave, fontSize = 13.5.sp, lineHeight = 19.sp)
        }
        val visiveis = if (plus) lista else lista.take(3)
        visiveis.chunked(3).forEach { linha ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                linha.forEach { c -> Carimbo(c, fmt.format(Date(c.data)), Modifier.weight(1f)) }
                repeat(3 - linha.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (!plus && lista.size > 3) ChamadaPlus("Mais ${lista.size - 3} carimbos esperando por você no Plus")
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
fun Carimbo(c: Carimbo, data: String, modifier: Modifier) {
    val h = (c.nome + c.uf).hashCode()
    val cor = CORES_CARIMBO[(h and 0x7fffffff) % CORES_CARIMBO.size]
    val giro = ((h shr 4) % 14).toFloat()
    Box(modifier.aspectRatio(1f).padding(4.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxSize().rotate(giro).clip(CircleShape).border(2.5.dp, cor.copy(alpha = 0.85f), CircleShape).padding(5.dp)
                .border(1.dp, cor.copy(alpha = 0.6f), CircleShape).padding(6.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(c.uf, color = cor, fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text(c.nome.uppercase(), color = cor, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 11.sp, fontFamily = FontFamily.Serif)
                Text(data, color = cor.copy(alpha = 0.8f), fontSize = 8.5.sp)
            }
        }
    }
}
