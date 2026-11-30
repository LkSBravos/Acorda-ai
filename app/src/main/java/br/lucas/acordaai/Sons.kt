package br.lucas.acordaai

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

private const val TAXA = 22050

/** Sons ambientes pra ler, gerados no próprio celular (sem arquivos baixados). */
object Ambiente {
    val opcoes = listOf("chuva" to "🌧 Chuva", "trem" to "🚆 Trem", "lareira" to "🔥 Lareira", "cafe" to "☕ Café")
    private var track: AudioTrack? = null
    var tocando: String? = null
        private set
    private val cache = HashMap<String, ShortArray>()

    fun tocar(tipo: String?) {
        parar()
        if (tipo == null) return
        tocando = tipo
        Thread {
            try {
                val dados = cache.getOrPut(tipo) { gerar(tipo) }
                if (tocando != tipo) return@Thread
                val t = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(TAXA).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(dados.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                t.write(dados, 0, dados.size)
                t.setLoopPoints(0, dados.size, -1)
                synchronized(this) {
                    if (tocando == tipo) { track = t; t.play() } else t.release()
                }
            } catch (_: Exception) {}
        }.start()
    }

    fun parar() {
        tocando = null
        synchronized(this) {
            try { track?.stop() } catch (_: Exception) {}
            track?.release(); track = null
        }
    }

    private fun gerar(tipo: String): ShortArray {
        val n = TAXA * 8
        val s = DoubleArray(n)
        val r = Random(tipo.hashCode())
        var lp = 0.0; var lp2 = 0.0; var marrom = 0.0
        when (tipo) {
            "chuva" -> {
                for (i in 0 until n) {
                    val w = r.nextDouble() * 2 - 1
                    lp += 0.35 * (w - lp); lp2 += 0.06 * (w - lp2)
                    s[i] = (lp - lp2) * 0.9 + lp2 * 0.5
                }
                repeat(260) { // gotinhas
                    val p = r.nextInt(n - 400); val a = 0.15 + r.nextDouble() * 0.35; val f = 1500 + r.nextDouble() * 2500
                    for (k in 0 until 350) s[p + k] += a * sin(2 * PI * f * k / TAXA) * exp(-k / 40.0)
                }
            }
            "trem" -> {
                for (i in 0 until n) {
                    marrom = (marrom + (r.nextDouble() * 2 - 1) * 0.02) * 0.995
                    s[i] = marrom * 6 * (0.85 + 0.15 * sin(2 * PI * 0.4 * i / TAXA))
                }
                var t = 0.15
                while (t < 7.8) { // "tá-tá ... tá-tá" dos trilhos
                    for (dt in listOf(0.0, 0.16)) {
                        val p = ((t + dt) * TAXA).toInt()
                        for (k in 0 until 1800) if (p + k < n) {
                            lp += 0.2 * ((r.nextDouble() * 2 - 1) - lp)
                            s[p + k] += lp * 1.6 * exp(-k / 260.0) + 0.25 * sin(2 * PI * 95 * k / TAXA) * exp(-k / 500.0)
                        }
                    }
                    t += 1.0
                }
            }
            "lareira" -> {
                for (i in 0 until n) {
                    marrom = (marrom + (r.nextDouble() * 2 - 1) * 0.02) * 0.997
                    s[i] = marrom * 4
                }
                repeat(420) { // estalinhos
                    val p = r.nextInt(n - 300); val a = 0.1 + r.nextDouble() * (if (r.nextInt(12) == 0) 0.9 else 0.3)
                    val dur = 20 + r.nextInt(120)
                    for (k in 0 until dur) s[p + k] += (r.nextDouble() * 2 - 1) * a * exp(-k / (dur / 4.0))
                }
            }
            else -> { // café: burburinho + xícaras
                for (i in 0 until n) {
                    val w = r.nextDouble() * 2 - 1
                    lp += 0.08 * (w - lp); lp2 += 0.02 * (lp - lp2)
                    val falas = 0.6 + 0.4 * sin(2 * PI * 0.7 * i / TAXA + sin(2 * PI * 0.13 * i / TAXA) * 3)
                    s[i] = (lp - lp2) * 3.5 * falas
                }
                repeat(9) {
                    val p = r.nextInt(n - 6000); val f = 2400 + r.nextDouble() * 1500
                    for (k in 0 until 6000) s[p + k] += 0.18 * sin(2 * PI * f * k / TAXA) * exp(-k / 900.0) + 0.08 * sin(2 * PI * f * 2.7 * k / TAXA) * exp(-k / 400.0)
                }
            }
        }
        // emenda suave entre o fim e o começo (loop sem "clique")
        val fade = TAXA / 2
        for (k in 0 until fade) {
            val a = k / fade.toDouble()
            s[k] = s[k] * a + s[n - fade + k] * (1 - a)
        }
        val util = n - fade
        val pico = (0 until util).maxOf { abs(s[it]) }.coerceAtLeast(1e-6)
        return ShortArray(util) { (s[it] / pico * 0.6 * Short.MAX_VALUE).toInt().toShort() }
    }
}

/** Toques exclusivos de alarme, gerados como arquivo .wav na primeira vez. */
object Toques {
    val lista = listOf("passarinhos" to "Passarinhos ao amanhecer", "sino" to "Sino de estação", "marimba" to "Marimba suave")

    fun arquivo(ctx: Context, id: String): File {
        val f = File(File(ctx.filesDir, "toques").apply { mkdirs() }, "$id.wav")
        if (!f.exists()) escreverWav(f, gerar(id))
        return f
    }

    private fun nota(s: DoubleArray, ini: Int, f: Double, dur: Double, amp: Double, parciais: List<Pair<Double, Double>>) {
        val taxa = 44100
        val n = (dur * taxa).toInt()
        for (k in 0 until n) {
            if (ini + k >= s.size) break
            val t = k.toDouble() / taxa
            var v = 0.0
            for ((m, a) in parciais) v += a * sin(2 * PI * f * m * t) * exp(-t * (3.0 + m))
            s[ini + k] += amp * v * minOf(1.0, t / 0.004)
        }
    }

    private fun gerar(id: String): ShortArray {
        val taxa = 44100
        val s = DoubleArray(taxa * 5)
        val r = Random(id.hashCode())
        when (id) {
            "passarinhos" -> {
                var t = 0.1
                while (t < 4.6) {
                    val base = 2800 + r.nextDouble() * 1800
                    val canto = 2 + r.nextInt(4)
                    repeat(canto) { c ->
                        val ini = ((t + c * 0.09) * taxa).toInt(); val dur = (0.06 * taxa).toInt()
                        var fase = 0.0
                        for (k in 0 until dur) if (ini + k < s.size) {
                            val p = k / dur.toDouble()
                            val f = base + 1200 * sin(PI * p) * (if (c % 2 == 0) 1 else -1)
                            fase += 2 * PI * f / taxa
                            s[ini + k] += 0.5 * sin(fase) * sin(PI * p)
                        }
                    }
                    t += 0.35 + r.nextDouble() * 0.5
                }
            }
            "sino" -> {
                val bell = listOf(1.0 to 1.0, 2.0 to 0.35, 2.76 to 0.2, 5.4 to 0.08)
                nota(s, (0.05 * taxa).toInt(), 659.25, 2.5, 0.5, bell)
                nota(s, (0.75 * taxa).toInt(), 523.25, 3.0, 0.5, bell)
                nota(s, (2.3 * taxa).toInt(), 659.25, 2.5, 0.4, bell)
                nota(s, (3.0 * taxa).toInt(), 523.25, 2.0, 0.4, bell)
            }
            else -> {
                val mar = listOf(1.0 to 1.0, 4.0 to 0.25, 10.0 to 0.05)
                val notas = listOf(523.25, 659.25, 783.99, 1046.5, 783.99, 659.25)
                notas.forEachIndexed { i, f -> nota(s, ((0.05 + i * 0.32) * taxa).toInt(), f, 1.2, 0.45, mar) }
                notas.forEachIndexed { i, f -> nota(s, ((2.4 + i * 0.32) * taxa).toInt(), f, 1.2, 0.4, mar) }
            }
        }
        val pico = s.maxOf { abs(it) }.coerceAtLeast(1e-6)
        return ShortArray(s.size) { (s[it] / pico * 0.85 * Short.MAX_VALUE).toInt().toShort() }
    }

    private fun escreverWav(f: File, dados: ShortArray) {
        val taxa = 44100
        val bytes = dados.size * 2
        val b = ByteBuffer.allocate(44 + bytes).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()); b.putInt(36 + bytes); b.put("WAVE".toByteArray())
        b.put("fmt ".toByteArray()); b.putInt(16); b.putShort(1); b.putShort(1); b.putInt(taxa); b.putInt(taxa * 2); b.putShort(2); b.putShort(16)
        b.put("data".toByteArray()); b.putInt(bytes)
        dados.forEach { b.putShort(it) }
        FileOutputStream(f).use { it.write(b.array()) }
    }
}

@Suppress("unused")
private fun limitar(v: Double) = max(-1.0, minOf(1.0, v))
