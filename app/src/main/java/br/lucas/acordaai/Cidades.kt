package br.lucas.acordaai

import android.content.Context
import java.text.Normalizer
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class Cidade(val nome: String, val uf: String, val lat: Double, val lon: Double) {
    val rotulo: String get() = "$nome - $uf"
    val chave: String = Cidades.normalizar("$nome $uf")
}

object Geo {
    /** Distância em linha reta (km) entre dois pontos. */
    fun km(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * r * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }
}

object Cidades {
    @Volatile
    private var lista: List<Cidade>? = null

    val nomesUf = mapOf(
        "AC" to "Acre", "AL" to "Alagoas", "AP" to "Amapá", "AM" to "Amazonas", "BA" to "Bahia",
        "CE" to "Ceará", "DF" to "Distrito Federal", "ES" to "Espírito Santo", "GO" to "Goiás",
        "MA" to "Maranhão", "MT" to "Mato Grosso", "MS" to "Mato Grosso do Sul", "MG" to "Minas Gerais",
        "PA" to "Pará", "PB" to "Paraíba", "PR" to "Paraná", "PE" to "Pernambuco", "PI" to "Piauí",
        "RJ" to "Rio de Janeiro", "RN" to "Rio Grande do Norte", "RS" to "Rio Grande do Sul",
        "RO" to "Rondônia", "RR" to "Roraima", "SC" to "Santa Catarina", "SP" to "São Paulo",
        "SE" to "Sergipe", "TO" to "Tocantins"
    )

    fun normalizar(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace("-", " ")
            .lowercase()
            .replace(Regex("\\s+"), " ")
            .trim()

    fun todas(ctx: Context): List<Cidade> {
        lista?.let { return it }
        synchronized(this) {
            lista?.let { return it }
            val l = ctx.assets.open("municipios.csv").bufferedReader(Charsets.UTF_8).useLines { linhas ->
                linhas.drop(1).mapNotNull { linha ->
                    val p = linha.split(';')
                    if (p.size < 4) null
                    else Cidade(p[0], p[1], p[2].toDoubleOrNull() ?: return@mapNotNull null, p[3].toDoubleOrNull() ?: return@mapNotNull null)
                }.toList()
            }
            lista = l
            return l
        }
    }

    fun buscar(ctx: Context, consulta: String): List<Cidade> {
        val q = normalizar(consulta)
        if (q.length < 2) return emptyList()
        val todas = todas(ctx)
        val comeca = todas.filter { it.chave.startsWith(q) }
        val contem = todas.filter { !it.chave.startsWith(q) && it.chave.contains(q) }
        return (comeca.sortedBy { it.nome.length } + contem).take(8)
    }

    fun maisProxima(ctx: Context, lat: Double, lon: Double): Cidade? {
        val c = cos(Math.toRadians(lat))
        return todas(ctx).minByOrNull {
            val dx = (it.lon - lon) * c
            val dy = it.lat - lat
            dx * dx + dy * dy
        }
    }

    /** Procura no banco a cidade com esse nome mais perto do ponto (para descobrir a UF). */
    fun porNome(ctx: Context, nome: String, lat: Double, lon: Double): Cidade? {
        val n = normalizar(nome)
        return todas(ctx).filter { normalizar(it.nome) == n }
            .minByOrNull { Geo.km(lat, lon, it.lat, it.lon) }
    }
}
