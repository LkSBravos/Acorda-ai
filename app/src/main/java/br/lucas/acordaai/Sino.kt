package br.lucas.acordaai

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/** O "plinn" do sininho de máquina de escrever, sintetizado (sem arquivo de som). */
object Sino {
    private const val TAXA = 44100
    private const val DURACAO = 1.4

    private val amostras: ShortArray by lazy {
        val n = (TAXA * DURACAO).toInt()
        val som = DoubleArray(n)
        val rnd = java.util.Random(3)
        // "tac" da tecla
        val clique = (0.014 * TAXA).toInt()
        for (i in 0 until clique) {
            val e = exp(-i / (0.0025 * TAXA))
            som[i] += rnd.nextGaussian() * 0.45 * e
        }
        // sininho (parciais levemente inarmônicos, como um sino de metal)
        val ini = (0.045 * TAXA).toInt()
        val parciais = listOf(
            Triple(2093.0, 0.50, 0.55),
            Triple(4186.0 * 1.003, 0.20, 0.28),
            Triple(5767.0, 0.14, 0.14),
            Triple(3136.0, 0.12, 0.35),
            Triple(8372.0, 0.05, 0.06)
        )
        for (i in ini until n) {
            val t = (i - ini).toDouble() / TAXA
            val ataque = min(1.0, t / 0.0015)
            var v = 0.0
            for ((f, a, tau) in parciais) v += a * sin(2 * PI * f * t) * exp(-t / tau)
            som[i] += v * ataque
        }
        ShortArray(n) { (som[it] * 0.85 * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort() }
    }

    fun tocar() {
        Thread {
            try {
                val dados = amostras
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(TAXA)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(dados.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(dados, 0, dados.size)
                track.play()
                Thread.sleep((DURACAO * 1000).toLong() + 150)
                track.release()
            } catch (_: Exception) {}
        }.start()
    }
}
