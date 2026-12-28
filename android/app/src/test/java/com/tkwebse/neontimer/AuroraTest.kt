package com.tkwebse.neontimer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuroraTest {
    @Test
    fun ringFxCyclesThroughAllAndBack() {
        assertEquals(RingFx.AURORA, RingFx.BEAM.next())
        assertEquals(RingFx.BOTH, RingFx.AURORA.next())
        assertEquals(RingFx.BEAM, RingFx.BOTH.next())
    }

    @Test
    fun unknownSavedValueFallsBackToBeam() {
        assertEquals(RingFx.BEAM, RingFx.of(0))
        assertEquals(RingFx.BOTH, RingFx.of(2))
        assertEquals(RingFx.BEAM, RingFx.of(7))
        assertEquals(RingFx.BEAM, RingFx.of(-1))
    }

    @Test
    fun whichLayersEachModeDraws() {
        assertTrue(RingFx.BEAM.beam); assertFalse(RingFx.BEAM.aurora)
        assertFalse(RingFx.AURORA.beam); assertTrue(RingFx.AURORA.aurora)
        assertTrue(RingFx.BOTH.beam); assertTrue(RingFx.BOTH.aurora)
    }

    @Test
    fun haloGetsFainterOutward() {
        val w = Aurora.HALO.map { it.first }
        val al = Aurora.HALO.map { it.second }
        assertTrue(w.zipWithNext().all { (a, b) -> a > b })
        assertTrue(al.zipWithNext().all { (a, b) -> a < b })
    }

    private fun near(a: androidx.compose.ui.graphics.Color, b: androidx.compose.ui.graphics.Color) {
        assertEquals(a.red, b.red, 0.02f)
        assertEquals(a.green, b.green, 0.02f)
        assertEquals(a.blue, b.blue, 0.02f)
    }

    @Test
    fun rainbowLoopsWithoutASeam() {
        assertEquals(Aurora.HUES.first(), Aurora.HUES.last())
        near(Aurora.HUES.first(), Aurora.blockHue(0, 28, 0f))
        // 1 周ずらすと同じ色に戻る
        near(Aurora.blockHue(3, 28, 0.25f), Aurora.blockHue(3, 28, 1.25f))
        // 半周ずらすと別の色になる
        val x = Aurora.blockHue(0, 28, 0f)
        val y = Aurora.blockHue(0, 28, 0.5f)
        assertTrue(kotlin.math.abs(x.red - y.red) + kotlin.math.abs(x.green - y.green) + kotlin.math.abs(x.blue - y.blue) > 0.3f)
    }
}
