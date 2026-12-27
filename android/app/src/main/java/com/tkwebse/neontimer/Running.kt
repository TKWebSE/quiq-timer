package com.tkwebse.neontimer

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.text.DateFormat
import java.util.Date

/**
 * 動いている間・一時停止中に、通知欄に出しておく表示。
 * - 動作中: 残り時間がカウントダウンし、「一時停止」「停止」ボタンがある
 * - 一時停止中: 残り時間と「再開」「停止」ボタン
 * - タップするとアプリのタイマー画面が開く
 * 音も振動もしない(静かな通知チャンネル)。
 */
object Running {
    private const val CHANNEL = "running"
    private const val ID = 2

    /** 通知をタップしたときに、タイマー画面を開くための印。 */
    const val EXTRA_OPEN_TIMER = "open_timer"

    fun ensureChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) != null) return
        val channel = NotificationChannel(CHANNEL, "動作中のタイマー", NotificationManager.IMPORTANCE_LOW).apply {
            description = "タイマーが動いている間の表示(一時停止・停止ができます)"
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }
        nm.createNotificationChannel(channel)
    }

    /** 今の状態に合わせて、通知を出す・書き換える・消す。 */
    fun sync(ctx: Context, d: TimerData) {
        val now = System.currentTimeMillis()
        when {
            d.endAt > now -> show(ctx, d, running = true)
            d.endAt == 0L && d.pausedLeft > 0 -> show(ctx, d, running = false)
            else -> cancel(ctx)
        }
    }

    fun cancel(ctx: Context) {
        NotificationManagerCompat.from(ctx).cancel(ID)
    }

    private fun action(ctx: Context, what: String, code: Int): PendingIntent = PendingIntent.getBroadcast(
        ctx, code,
        Intent(ctx, RunningReceiver::class.java).setAction(what),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** アプリを開いて、タイマー画面を出す。 */
    fun openTimer(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx, 10,
        Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(EXTRA_OPEN_TIMER, true),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    @SuppressLint("MissingPermission")
    private fun show(ctx: Context, d: TimerData, running: Boolean) {
        // Android 13 以降は通知の許可がないと出せない
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        ensureChannel(ctx)
        val b = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle("Neon Timer · ${d.totalMin}分")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openTimer(ctx))
        if (running) {
            // 通知欄の時刻がそのまま残り時間のカウントダウンになる
            val ends = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(d.endAt))
            b.setWhen(d.endAt)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setContentText("動作中 · $ends に終了")
                .addAction(0, "一時停止", action(ctx, RunningReceiver.PAUSE, 11))
                .addAction(0, "停止", action(ctx, RunningReceiver.STOP, 12))
        } else {
            b.setShowWhen(false)
                .setContentText("一時停止中 · 残り ${clock(d.pausedLeft)}")
                .addAction(0, "再開", action(ctx, RunningReceiver.RESUME, 13))
                .addAction(0, "停止", action(ctx, RunningReceiver.STOP, 12))
        }
        NotificationManagerCompat.from(ctx).notify(ID, b.build())
    }

    private fun clock(ms: Long): String {
        val s = (ms + 999) / 1000
        return "%d:%02d".format(s / 60, s % 60)
    }
}

/** 通知のボタン(一時停止・再開・停止・アラームを止める)。アプリを開かずにタイマーを操作する。 */
class RunningReceiver : BroadcastReceiver() {
    companion object {
        const val PAUSE = "com.tkwebse.neontimer.PAUSE"
        const val RESUME = "com.tkwebse.neontimer.RESUME"
        const val STOP = "com.tkwebse.neontimer.STOP"

        /** 鳴っているアラームを止める(「時間です」の通知のボタン)。 */
        const val DISMISS = "com.tkwebse.neontimer.DISMISS"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == DISMISS) {
            AlarmService.stop(context)
            return
        }
        val d = TimerStore.load(context)
        val now = System.currentTimeMillis()
        val next = when (intent.action) {
            PAUSE -> if (d.endAt > now) {
                Alarm.cancel(context)
                d.copy(endAt = 0L, pausedLeft = d.endAt - now)
            } else d
            RESUME -> if (d.endAt == 0L && d.pausedLeft > 0) {
                val e = now + d.pausedLeft
                Alarm.schedule(context, e)
                d.copy(endAt = e, pausedLeft = 0L)
            } else d
            STOP -> {
                AlarmService.stop(context)
                Alarm.cancel(context)
                d.copy(endAt = 0L, pausedLeft = 0L)
            }
            else -> d
        }
        // 保存するとアプリ側(開いていれば)も変更に気づいて画面を合わせる
        TimerStore.save(context, next)
        Running.sync(context, next)
    }
}
