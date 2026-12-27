package com.tkwebse.neontimer

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 時間切れのアラームを鳴らす係。
 * 前面サービスとして動くので、画面が消えていても、アプリが裏にいても、止めるまで(最長 1 分)鳴り続ける。
 * 鳴らすのはここだけ(アプリの画面も通知も自分では鳴らさない)なので、二重には鳴らない。
 */
class AlarmService : Service() {
    companion object {
        private const val EXTRA_END_AT = "end_at"

        /** endAt の時間切れを鳴らす。同じ終了をすでに鳴らしていれば何もしない。 */
        fun ring(ctx: Context, endAt: Long) {
            if (Ringing.isRingingFor(endAt) || AlarmMemo.rangFor(ctx) == endAt) return
            val intent = Intent(ctx, AlarmService::class.java).putExtra(EXTRA_END_AT, endAt)
            try {
                ContextCompat.startForegroundService(ctx, intent)
            } catch (_: Exception) {
                // 裏から前面サービスを始められなかった(正確なアラームが許可されていないときなど)。
                // それでも音だけは鳴らし、通知を出す
                if (Ringing.begin(ctx, endAt)) Notifier.showRinging(ctx)
            }
        }

        fun stop(ctx: Context) = Ringing.stop(ctx)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // startForegroundService で呼ばれたら、すぐに前面に出す(出さないと OS に止められる)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        ServiceCompat.startForeground(this, Notifier.ID, Notifier.ringing(this), type)
        val endAt = intent?.getLongExtra(EXTRA_END_AT, 0L) ?: 0L
        Ringing.begin(this, endAt)
        if (!Ringing.on.value) stopSelf()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}

/** 鳴っているかどうかと、音・振動・画面を起こしておく仕組みをまとめて持つ。すべてメインスレッドで使う。 */
object Ringing {
    /** 止めないときに鳴らし続ける長さ。 */
    const val MAX_MS = 60_000L

    private val state = MutableStateFlow(false)

    /** 鳴っている間 true。画面はこれを見て「鳴っている」表示にする。 */
    val on: StateFlow<Boolean> = state.asStateFlow()

    private var forEnd = 0L
    private var wake: PowerManager.WakeLock? = null
    private var app: Context? = null
    private val main = Handler(Looper.getMainLooper())
    private val timeout = Runnable {
        app?.let {
            stop(it)
            Notifier.ended(it)
        }
    }

    fun isRingingFor(endAt: Long) = state.value && forEnd == endAt

    /** 鳴らし始める。同じ終了をもう鳴らした・鳴らしているなら false。 */
    fun begin(ctx: Context, endAt: Long): Boolean {
        val c = ctx.applicationContext
        if (endAt <= 0L || isRingingFor(endAt) || AlarmMemo.rangFor(c) == endAt) return false
        AlarmMemo.markRang(c, endAt)
        app = c
        forEnd = endAt
        // 画面が消えていても CPU を止めず、最後まで鳴らす
        wake?.let { if (it.isHeld) it.release() }
        wake = c.getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "NeonTimer:ringing")
            .apply { acquire(MAX_MS + 5_000L) }
        Ringer.start(c)
        state.value = true
        main.removeCallbacks(timeout)
        main.postDelayed(timeout, MAX_MS)
        return true
    }

    /** 止める(リングに触れる・ボタン・通知の「止める」・1 分たったとき)。 */
    fun stop(ctx: Context) {
        val c = ctx.applicationContext
        main.removeCallbacks(timeout)
        Ringer.stop()
        wake?.let { if (it.isHeld) it.release() }
        wake = null
        forEnd = 0L
        state.value = false
        Notifier.cancel(c)
        c.stopService(Intent(c, AlarmService::class.java))
    }
}
