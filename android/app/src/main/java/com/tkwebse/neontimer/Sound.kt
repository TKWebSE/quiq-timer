package com.tkwebse.neontimer

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** 効果音。その場で波形を作って鳴らす(音のファイルは使わない)。 */
object Sfx {
    private const val RATE = 44_100

    /** f0 から f1 へ音程が動く短い音。square で四角い波(ゲームっぽい音)。 */
    private fun sweep(f0: Double, f1: Double, ms: Int, vol: Double, square: Boolean = false): ShortArray {
        val n = RATE * ms / 1000
        var phase = 0.0
        return ShortArray(n) { i ->
            val p = i.toDouble() / n
            phase += 2 * PI * (f0 * (f1 / f0).pow(p)) / RATE
            val env = min(1.0, i / (RATE * 0.005)) * (1 - p).pow(2)
            val s = if (square) (if (sin(phase) >= 0) 1.0 else -1.0) else sin(phase)
            (s * env * vol * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun play(samples: ShortArray) {
        thread {
            try {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(samples.size * 2)
                    .build()
                track.write(samples, 0, samples.size)
                track.play()
                Thread.sleep(samples.size * 1000L / RATE + 50)
                track.release()
            } catch (_: Exception) {
            }
        }
    }

    /** ± の「ポン」。+ は高め、− は低め。 */
    fun pon(up: Boolean) = play(if (up) sweep(880.0, 1320.0, 200, 0.5) else sweep(587.0, 880.0, 200, 0.5))

    /** スタート時の、上がっていく起動音。 */
    fun boot() = play(sweep(220.0, 1400.0, 320, 0.22, square = true))

    // ボタンを押したときの「カチッ」。毎回作らないよう 1 度だけ作っておく
    private val tickSamples by lazy { sweep(2000.0, 1300.0, 40, 0.35) }

    /** ボタンを押したときの短い音。 */
    fun tick() = play(tickSamples)
}

/** ボタンを押したときの手ごたえ(振動と音)。 */
object Feedback {
    /** ブルッと振動し、sound が true なら「カチッ」と鳴らす。 */
    fun tap(ctx: Context, sound: Boolean = true) {
        Haptics.tap(ctx)
        if (sound) Sfx.tick()
    }
}

/** 振動。 */
object Haptics {
    fun vibrator(ctx: Context): Vibrator =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ctx.getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

    /**
     * ボタン用の短くはっきりした振動。
     * 端末の「タップ時の振動」設定に左右されないよう、振動モーターを直接動かす。
     */
    fun tap(ctx: Context) {
        try {
            val effect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
            } else {
                VibrationEffect.createOneShot(30, VibrationEffect.DEFAULT_AMPLITUDE)
            }
            vibrator(ctx).vibrate(effect)
        } catch (_: Exception) {
        }
    }

    /** 一度だけの振動パターン(待ち, 振動, 待ち, 振動…)。 */
    fun pattern(ctx: Context, timings: LongArray) {
        try {
            vibrator(ctx).vibrate(VibrationEffect.createWaveform(timings, -1))
        } catch (_: Exception) {
        }
    }
}

/** 時間切れのアラーム。止めるまでアラーム音と振動をくり返す。 */
object Ringer {
    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null

    fun start(ctx: Context) {
        stop()
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ringtone = RingtoneManager.getRingtone(ctx, uri)?.apply {
                audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) isLooping = true
                play()
            }
        } catch (_: Exception) {
        }
        try {
            vibrator = Haptics.vibrator(ctx).also {
                it.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 400, 200, 400, 200, 400, 600), 0))
            }
        } catch (_: Exception) {
        }
    }

    fun stop() {
        try {
            ringtone?.stop()
        } catch (_: Exception) {
        }
        ringtone = null
        try {
            vibrator?.cancel()
        } catch (_: Exception) {
        }
        vibrator = null
    }
}
