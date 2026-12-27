package com.tkwebse.neontimer

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RingGateTest {
    private val end = 1_000_000L

    private fun alarm(endAt: Long = end, firedFor: Long = end, rangFor: Long = 0L, now: Long = end) =
        RingGate.shouldRing(endAt, firedFor, rangFor, now, RingGate.ALARM_LATE_MS)

    private fun screen(endAt: Long = end, rangFor: Long = 0L, now: Long = end) =
        RingGate.shouldRing(endAt, endAt, rangFor, now, RingGate.SCREEN_LATE_MS)

    @Test
    fun ringsWhenTheAlarmArrivesOnTime() {
        assertTrue(alarm())
    }

    @Test
    fun ringsWhenTheAlarmArrivesLateWhileTheScreenIsOff() {
        // 省電力で数分遅れて届いても鳴らす
        assertTrue(alarm(now = end + 5 * 60_000L))
    }

    @Test
    fun doesNotRingAVeryOldEnd() {
        assertFalse(alarm(now = end + RingGate.ALARM_LATE_MS + 1))
    }

    @Test
    fun toleratesASlightlyEarlyAlarm() {
        assertTrue(alarm(now = end - 1_000L))
        assertFalse(alarm(now = end - RingGate.EARLY_MS - 1))
    }

    @Test
    fun doesNotRingTheSameEndTwice() {
        // OS のアラームと画面の両方が気づいても、鳴るのは 1 回
        assertFalse(alarm(rangFor = end))
        assertFalse(screen(rangFor = end))
    }

    @Test
    fun doesNotRingAfterReset() {
        // リセット・停止すると endAt は 0。残っていた予約が届いても鳴らさない
        assertFalse(alarm(endAt = 0L, firedFor = end))
    }

    @Test
    fun doesNotRingAStaleAlarmAfterPauseAndResume() {
        // 一時停止 → 再開で終了時刻が変わったら、古い時刻の予約では鳴らさない
        val resumed = end + 30_000L
        assertFalse(alarm(endAt = resumed, firedFor = end, now = end))
        // 新しい終了時刻になったら、前に鳴らしたかどうかに関係なく 1 回鳴る
        assertTrue(alarm(endAt = resumed, firedFor = resumed, rangFor = end, now = resumed))
    }

    @Test
    fun screenRingsOnlyRightAfterTheEnd() {
        assertTrue(screen(now = end + 1_000L))
        // 終わってからしばらくして開いたときは、もう鳴らさない
        assertFalse(screen(now = end + RingGate.SCREEN_LATE_MS + 1))
    }

    @Test
    fun neverRingsAStoppedTimer() {
        assertFalse(screen(endAt = 0L, now = end))
    }
}
