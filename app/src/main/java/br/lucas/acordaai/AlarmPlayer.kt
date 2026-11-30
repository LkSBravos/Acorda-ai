package br.lucas.acordaai

import android.content.Context
import android.media.AudioAttributes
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

/** Toca o som do alarme em loop (no canal de ALARME, que toca mesmo no silencioso) e vibra. */
object AlarmPlayer {
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var volumeAnterior: Int? = null
    private val handler = Handler(Looper.getMainLooper())

    private fun somPadrao(): Uri? =
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)

    private fun criar(ctx: Context, uri: Uri?, loop: Boolean): MediaPlayer? {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        for (u in listOfNotNull(uri, somPadrao())) {
            try {
                return MediaPlayer().apply {
                    setAudioAttributes(attrs)
                    setDataSource(ctx, u)
                    isLooping = loop
                    prepare()
                    start()
                }
            } catch (_: Exception) {
                // tenta o próximo (som padrão)
            }
        }
        return null
    }

    fun tocar(ctx: Context, somUri: String, vibrar: Boolean, volumeAlto: Boolean) {
        parar(ctx)
        val app = ctx.applicationContext
        if (volumeAlto) {
            val am = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            val atual = am.getStreamVolume(AudioManager.STREAM_ALARM)
            val alvo = (max * 0.9).toInt().coerceAtLeast(1)
            if (atual < alvo) {
                volumeAnterior = atual
                try { am.setStreamVolume(AudioManager.STREAM_ALARM, alvo, 0) } catch (_: Exception) {}
            }
        }
        player = criar(app, somUri.takeIf { it.isNotEmpty() }?.let(Uri::parse), loop = true)
        if (vibrar) {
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

    /** Toca só alguns segundos, pra testar o som escolhido. */
    fun testar(ctx: Context, somUri: String) {
        parar(ctx)
        player = criar(ctx.applicationContext, somUri.takeIf { it.isNotEmpty() }?.let(Uri::parse), loop = false)
        handler.postDelayed({ parar(ctx) }, 5000)
    }

    val tocando: Boolean get() = player?.isPlaying == true

    fun parar(ctx: Context) {
        handler.removeCallbacksAndMessages(null)
        try { player?.stop() } catch (_: Exception) {}
        player?.release()
        player = null
        vibrator?.cancel()
        vibrator = null
        volumeAnterior?.let {
            val am = ctx.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            try { am.setStreamVolume(AudioManager.STREAM_ALARM, it, 0) } catch (_: Exception) {}
        }
        volumeAnterior = null
    }
}
