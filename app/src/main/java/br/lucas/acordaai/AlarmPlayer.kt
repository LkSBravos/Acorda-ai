package br.lucas.acordaai

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Toca o som do alarme em loop e vibra.
 * - Modo normal: canal de ALARME (toca no alto-falante, mesmo no silencioso).
 * - Modo "só no fone": canal de MÍDIA direcionado ao fone, que pausa a música que estiver tocando
 *   e não sai som pelo celular.
 */
object AlarmPlayer {
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var volumeAnterior: Pair<Int, Int>? = null // stream, volume
    private var foco: AudioFocusRequest? = null
    private val handler = Handler(Looper.getMainLooper())

    private fun somPadrao(): Uri? =
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)

    /** Fone conectado agora (com fio, USB ou Bluetooth), ou null. */
    fun foneConectado(ctx: Context): AudioDeviceInfo? {
        val am = ctx.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val tipos = mutableSetOf(
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_USB_HEADSET
        )
        if (Build.VERSION.SDK_INT >= 31) tipos += AudioDeviceInfo.TYPE_BLE_HEADSET
        val saidas = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        // prefere Bluetooth/fio de música; deixa o SCO (ligação) de fora
        return saidas.firstOrNull { it.type in tipos }
    }

    private fun criar(ctx: Context, uri: Uri?, loop: Boolean, noFone: AudioDeviceInfo?): MediaPlayer? {
        val attrs = if (noFone != null) {
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
        } else {
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        }
        for (u in listOfNotNull(uri, somPadrao())) {
            try {
                return MediaPlayer().apply {
                    setAudioAttributes(attrs)
                    setDataSource(ctx, u)
                    isLooping = loop
                    if (noFone != null && Build.VERSION.SDK_INT >= 28) setPreferredDevice(noFone)
                    prepare()
                    start()
                }
            } catch (_: Exception) {
                // tenta o próximo (som padrão)
            }
        }
        return null
    }

    private fun ajustarVolume(am: AudioManager, stream: Int, fracao: Double) {
        val max = am.getStreamMaxVolume(stream)
        val atual = am.getStreamVolume(stream)
        val alvo = (max * fracao).toInt().coerceAtLeast(1)
        if (atual < alvo) {
            volumeAnterior = stream to atual
            try { am.setStreamVolume(stream, alvo, 0) } catch (_: Exception) {}
        }
    }

    private fun pedirFoco(am: AudioManager) {
        // Faz o app de música pausar enquanto o alarme toca
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setOnAudioFocusChangeListener { }
            .build()
        foco = req
        try { am.requestAudioFocus(req) } catch (_: Exception) {}
    }

    /**
     * @param soFone toca apenas no fone conectado.
     * @param semFoneTocaNoCelular se o modo é só no fone mas não tem fone conectado: true = toca no celular,
     *        false = só vibra.
     */
    fun tocar(
        ctx: Context, somUri: String, vibrar: Boolean, volumeAlto: Boolean,
        soFone: Boolean = false, semFoneTocaNoCelular: Boolean = true, suave: Boolean = false
    ) {
        parar(ctx)
        val app = ctx.applicationContext
        val am = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val fone = if (soFone) foneConectado(app) else null
        val uri = somUri.takeIf { it.isNotEmpty() }?.let(Uri::parse)

        when {
            fone != null -> {
                pedirFoco(am)
                // no fone, volume moderado pra não machucar o ouvido
                if (volumeAlto) ajustarVolume(am, AudioManager.STREAM_MUSIC, 0.6)
                player = criar(app, uri, loop = true, noFone = fone)
            }
            soFone && !semFoneTocaNoCelular -> {
                // sem fone e o usuário prefere silêncio: só vibra
            }
            else -> {
                if (volumeAlto) ajustarVolume(am, AudioManager.STREAM_ALARM, 0.9)
                player = criar(app, uri, loop = true, noFone = null)
            }
        }

        if (suave) {
            // despertar suave: começa baixinho e sobe em ~40 segundos
            val p = player
            if (p != null) {
                var passo = 0
                p.setVolume(0.06f, 0.06f)
                val subir = object : Runnable {
                    override fun run() {
                        val mp = player ?: return
                        passo++
                        val v = (0.06f + passo / 40f).coerceAtMost(1f)
                        try { mp.setVolume(v, v) } catch (_: Exception) {}
                        if (v < 1f) handler.postDelayed(this, 1000)
                    }
                }
                handler.postDelayed(subir, 1000)
            }
        }
        val deveVibrar = vibrar || (soFone && fone == null && !semFoneTocaNoCelular)
        if (deveVibrar && suave) {
            val v = if (Build.VERSION.SDK_INT >= 31) {
                (app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                app.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vibrator = v
            handler.postDelayed({
                if (vibrator == null) return@postDelayed
                if (v.hasAmplitudeControl()) {
                    // vibração que vai ficando mais forte
                    val tempos = LongArray(24) { if (it % 2 == 0) 400L else 600L }
                    val forcas = IntArray(24) { if (it % 2 == 0) (40 + it * 9).coerceAtMost(255) else 0 }
                    v.vibrate(VibrationEffect.createWaveform(tempos, forcas, 20))
                } else v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 900, 500), 0))
            }, 8000)
        } else if (deveVibrar) {
            val v = if (Build.VERSION.SDK_INT >= 31) {
                (app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                app.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vibrator = v
            v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 900, 500), 0))
        }
    }

    /** Toca só alguns segundos, pra testar o som escolhido (no fone, se for o modo escolhido). */
    fun testar(ctx: Context, somUri: String, soFone: Boolean): Boolean {
        parar(ctx)
        val app = ctx.applicationContext
        val fone = if (soFone) foneConectado(app) else null
        if (soFone && fone == null) return false
        if (fone != null) pedirFoco(app.getSystemService(Context.AUDIO_SERVICE) as AudioManager)
        player = criar(app, somUri.takeIf { it.isNotEmpty() }?.let(Uri::parse), loop = false, noFone = fone)
        handler.postDelayed({ parar(ctx) }, 5000)
        return true
    }

    fun parar(ctx: Context) {
        handler.removeCallbacksAndMessages(null)
        try { player?.stop() } catch (_: Exception) {}
        player?.release()
        player = null
        vibrator?.cancel()
        vibrator = null
        val am = ctx.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        volumeAnterior?.let { (stream, vol) ->
            try { am.setStreamVolume(stream, vol, 0) } catch (_: Exception) {}
        }
        volumeAnterior = null
        foco?.let { try { am.abandonAudioFocusRequest(it) } catch (_: Exception) {} }
        foco = null
    }
}
