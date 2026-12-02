package app.acordaai

import android.content.Context

class Prefs(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("acorda_ai", Context.MODE_PRIVATE)

    private fun s(k: String, d: String = "") = sp.getString(k, d) ?: d
    private fun b(k: String, d: Boolean) = sp.getBoolean(k, d)
    private fun i(k: String, d: Int) = sp.getInt(k, d)
    private fun dbl(k: String) = Double.fromBits(sp.getLong(k, 0L))

    var destNome: String get() = s("destNome"); set(v) = sp.edit().putString("destNome", v).apply()
    var destUf: String get() = s("destUf"); set(v) = sp.edit().putString("destUf", v).apply()
    var destLat: Double get() = dbl("destLat"); set(v) = sp.edit().putLong("destLat", v.toRawBits()).apply()
    var destLon: Double get() = dbl("destLon"); set(v) = sp.edit().putLong("destLon", v.toRawBits()).apply()

    var porTempo: Boolean get() = b("porTempo", true); set(v) = sp.edit().putBoolean("porTempo", v).apply()
    var minutos: Int get() = i("minutos", 10); set(v) = sp.edit().putInt("minutos", v).apply()
    var porDistancia: Boolean get() = b("porDistancia", false); set(v) = sp.edit().putBoolean("porDistancia", v).apply()
    var km: Int get() = i("km", 5); set(v) = sp.edit().putInt("km", v).apply()

    var somUri: String get() = s("somUri"); set(v) = sp.edit().putString("somUri", v).apply()
    var somNome: String get() = s("somNome", "Alarme padrão do celular"); set(v) = sp.edit().putString("somNome", v).apply()
    var vibrar: Boolean get() = b("vibrar", true); set(v) = sp.edit().putBoolean("vibrar", v).apply()
    var volumeAlto: Boolean get() = b("volumeAlto", true); set(v) = sp.edit().putBoolean("volumeAlto", v).apply()

    var soFone: Boolean get() = b("soFone", false); set(v) = sp.edit().putBoolean("soFone", v).apply()
    var semFoneTocaNoCelular: Boolean get() = b("semFoneCel", true); set(v) = sp.edit().putBoolean("semFoneCel", v).apply()

    var temaHorario: Boolean get() = b("temaHorario", true); set(v) { sp.edit().putBoolean("temaHorario", v).apply(); CeuBus.versao.value++ }
    var mostrarChuva: Boolean get() = b("mostrarChuva", true); set(v) { sp.edit().putBoolean("mostrarChuva", v).apply(); CeuBus.versao.value++ }

    var despertarSuave: Boolean get() = b("despertarSuave", false); set(v) = sp.edit().putBoolean("despertarSuave", v).apply()
    var ceuTema: String get() = s("ceuTema", "auto"); set(v) { sp.edit().putString("ceuTema", v).apply(); CeuBus.versao.value++ }

    var avisoDesvio: Boolean get() = b("avisoDesvio", true); set(v) = sp.edit().putBoolean("avisoDesvio", v).apply()
    var avisoCidade: Boolean get() = b("avisoCidade", true); set(v) = sp.edit().putBoolean("avisoCidade", v).apply()
    var falarCidade: Boolean get() = b("falarCidade", false); set(v) = sp.edit().putBoolean("falarCidade", v).apply()
    var alertaSinal: Boolean get() = b("alertaSinal", true); set(v) = sp.edit().putBoolean("alertaSinal", v).apply()

    fun destino(): Cidade? =
        if (destNome.isEmpty()) null else Cidade(destNome, destUf, destLat, destLon)

    /** Últimos destinos usados (mais recente primeiro). */
    fun recentes(): List<Cidade> =
        s("recentes").split(";;").mapNotNull { item ->
            val p = item.split("|")
            if (p.size != 4) null
            else Cidade(p[0], p[1], p[2].toDoubleOrNull() ?: return@mapNotNull null, p[3].toDoubleOrNull() ?: return@mapNotNull null)
        }

    fun adicionarRecente(c: Cidade) {
        val lista = (listOf(c) + recentes().filter { it.rotulo != c.rotulo }).take(5)
        sp.edit().putString("recentes", lista.joinToString(";;") { "${it.nome.replace("|", " ").replace(";;", ";")}|${it.uf}|${it.lat}|${it.lon}" }).apply()
    }

    fun salvarDestino(c: Cidade?) {
        destNome = c?.nome ?: ""
        destUf = c?.uf ?: ""
        destLat = c?.lat ?: 0.0
        destLon = c?.lon ?: 0.0
    }
}
