package com.tkwebse.neontimer

import android.content.Context

/**
 * タイマーの状態。
 * - totalMin: 設定した分数(1〜99)
 * - endAt: 動いているときの終了時刻(ms)。0 は止まっている。過去の時刻なら「時間切れ」
 * - pausedLeft: 一時停止中の残り時間(ms)。0 は一時停止していない
 * - skin: デザインの番号(SKINS の並び)
 * - ringFx: リングの光り方の番号(RingFx の並び。0 は流れる光)
 */
data class TimerData(
    val totalMin: Int = 3,
    val endAt: Long = 0L,
    val pausedLeft: Long = 0L,
    val skin: Int = 0,
    val ringFx: Int = 0,
)

/** 状態を端末内(SharedPreferences)に保存する。アプリを閉じても続きから動く。 */
object TimerStore {
    private const val FILE = "timer"

    /** 保存先。変更を見張るのにも使う。 */
    fun prefs(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun load(ctx: Context): TimerData {
        val p = prefs(ctx)
        return TimerData(
            totalMin = p.getInt("totalMin", 3),
            endAt = p.getLong("endAt", 0L),
            pausedLeft = p.getLong("pausedLeft", 0L),
            skin = p.getInt("skin", 0),
            ringFx = p.getInt("ringFx", 0),
        )
    }

    fun save(ctx: Context, d: TimerData) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putInt("totalMin", d.totalMin)
            .putLong("endAt", d.endAt)
            .putLong("pausedLeft", d.pausedLeft)
            .putInt("skin", d.skin)
            .putInt("ringFx", d.ringFx)
            .apply()
    }
}
