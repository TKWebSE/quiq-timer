package com.tkwebse.neontimer

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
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

/**
 * 終了時刻にアラームを予約する。アプリを閉じていても、画面が消えていても、その時刻に AlarmReceiver が呼ばれる。
 * 目覚まし時計と同じ setAlarmClock を使う(省電力中でも遅らせられにくい。ステータスバーに目覚ましの印が出る)。
 */
object Alarm {
    /** 予約したときの終了時刻。古い予約が届いても鳴らさないように、受け取った側で照らし合わせる。 */
    const val EXTRA_END_AT = "end_at"

    private fun pending(ctx: Context, at: Long = 0L): PendingIntent = PendingIntent.getBroadcast(
        ctx, 1, Intent(ctx, AlarmReceiver::class.java).putExtra(EXTRA_END_AT, at),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun schedule(ctx: Context, at: Long) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        // Android 12 以降で正確なアラームが許可されていないときは、少しずれてもよい予約にする
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(ctx, at))
        } else {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(at, Running.openTimer(ctx)), pending(ctx, at))
        }
    }

    fun cancel(ctx: Context) {
        ctx.getSystemService(AlarmManager::class.java).cancel(pending(ctx))
    }
}

/** 最後に鳴らした終了時刻を覚えておく(同じ終了を二重に鳴らさない)。 */
object AlarmMemo {
    private const val FILE = "alarm"
    private const val KEY = "rangFor"

    fun rangFor(ctx: Context): Long =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getLong(KEY, 0L)

    fun markRang(ctx: Context, endAt: Long) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putLong(KEY, endAt).apply()
    }
}

/**
 * アラームの時刻が来たら、鳴らす係(AlarmService)を呼ぶ。
 * 画面が点いているか、アプリが前に出ているか、通知が許可されているかに関係なく鳴らす。
 */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val d = TimerStore.load(context)
        val firedFor = intent.getLongExtra(Alarm.EXTRA_END_AT, d.endAt)
        val ok = RingGate.shouldRing(
            d.endAt, firedFor, AlarmMemo.rangFor(context), System.currentTimeMillis(), RingGate.ALARM_LATE_MS,
        )
        if (!ok) return
        Running.cancel(context)
        AlarmService.ring(context, d.endAt)
    }
}

/** 「時間です」の通知。音と振動は Ringer が鳴らすので、通知そのものは静か(二重に鳴らさない)。 */
object Notifier {
    private const val CHANNEL = "ringing"

    /** 以前の、音つきのチャンネル。新しい作りでは使わないので消す。 */
    private const val OLD_CHANNEL = "time_up"

    /** 鳴っている間の通知(前面サービスの通知)。 */
    const val ID = 1

    /** 鳴り終わったあとに残す通知。 */
    private const val ENDED_ID = 3

    fun ensureChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(OLD_CHANNEL) != null) nm.deleteNotificationChannel(OLD_CHANNEL)
        if (nm.getNotificationChannel(CHANNEL) != null) return
        val channel = NotificationChannel(CHANNEL, "時間切れ", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "タイマーが終わったときのお知らせ(音と振動はアプリが鳴らします)"
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(channel)
    }

    private fun allowed(ctx: Context) =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** 鳴っている間の通知。「止める」ボタンつき。押すとタイマー画面が開く。 */
    fun ringing(ctx: Context): Notification {
        ensureChannel(ctx)
        val dismiss = PendingIntent.getBroadcast(
            ctx, 14,
            Intent(ctx, RunningReceiver::class.java).setAction(RunningReceiver.DISMISS),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle("時間です")
            .setContentText("タイマーが終わりました")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(Running.openTimer(ctx))
            .addAction(0, "止める", dismiss)
            .build()
    }

    /** 前面サービスが使えなかったときに、自分で「鳴っている」通知を出す。 */
    @SuppressLint("MissingPermission")
    fun showRinging(ctx: Context) {
        if (allowed(ctx)) NotificationManagerCompat.from(ctx).notify(ID, ringing(ctx))
    }

    /** 止めずに 1 分たって鳴り終わったとき、終わったことだけを静かに残す。 */
    @SuppressLint("MissingPermission")
    fun ended(ctx: Context) {
        if (!allowed(ctx)) return
        ensureChannel(ctx)
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle("時間です")
            .setContentText("タイマーが終わりました")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setSilent(true)
            .setAutoCancel(true)
            .setContentIntent(Running.openTimer(ctx))
            .build()
        NotificationManagerCompat.from(ctx).notify(ENDED_ID, n)
    }

    fun cancel(ctx: Context) {
        NotificationManagerCompat.from(ctx).cancel(ID)
        NotificationManagerCompat.from(ctx).cancel(ENDED_ID)
    }
}
