package com.tkwebse.neontimer

/**
 * 時間切れの音を鳴らしてよいかの判断。
 * Android に頼らない計算だけなので、単体テスト(RingGateTest)で確かめている。
 *
 * - endAt: いま保存されている終了時刻(0 は止まっている)
 * - firedFor: 鳴らそうとしている終了時刻(OS のアラームなら予約したときの時刻)
 * - rangFor: 最後に鳴らした終了時刻。同じ終了を 2 回鳴らさないために使う
 * - lateLimit: 終了時刻からどれだけ遅れても鳴らすか
 */
object RingGate {
    /** アラームが終了時刻より少し早く届いても鳴らす幅。 */
    const val EARLY_MS = 2_000L

    /** OS のアラームが遅れて届いたときに、まだ鳴らす上限。 */
    const val ALARM_LATE_MS = 30 * 60_000L

    /** 画面を開いていて 0 になったのに気づいたときの上限(開き直したときに、古い終了を鳴らさない)。 */
    const val SCREEN_LATE_MS = 5_000L

    fun shouldRing(endAt: Long, firedFor: Long, rangFor: Long, now: Long, lateLimit: Long): Boolean =
        endAt > 0L &&
            firedFor == endAt &&
            endAt != rangFor &&
            now >= endAt - EARLY_MS &&
            now - endAt <= lateLimit
}
