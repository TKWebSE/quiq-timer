package com.tkwebse.neontimer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BeamTest {
    private val eps = 1e-3f

    @Test
    fun headRunsFromStartToTipAndWraps() {
        assertEquals(-90f, Beam.head(-90f, 200f, 0f), eps)
        assertEquals(10f, Beam.head(-90f, 200f, 0.5f), eps)
        assertEquals(10f, Beam.head(-90f, 200f, 1.5f), eps)
    }

    @Test
    fun tailFadesFromHeadBackwards() {
        val t = Beam.tail(-90f, 300f, 100f)
        assertEquals(Beam.SEGMENTS, t.size)
        assertEquals(1f, t.first().strength, eps)
        assertTrue(t.zipWithNext().all { (a, b) -> b.strength < a.strength })
        // 尾は頭から TAIL_DEG だけ伸びる
        assertEquals(100f - Beam.TAIL_DEG, t.last().start, eps)
        assertEquals(Beam.TAIL_DEG, t.sumOf { it.sweep.toDouble() }.toFloat(), eps)
    }

    @Test
    fun tailNeverLeavesTheArc() {
        val t = Beam.tail(-90f, 300f, -60f)
        assertTrue(t.all { it.start >= -90f })
        assertEquals(30f, t.sumOf { it.sweep.toDouble() }.toFloat(), eps)
    }

    @Test
    fun noBeamOnATinyArc() {
        assertTrue(Beam.tail(-90f, 3f, -88f).isEmpty())
    }

    @Test
    fun shortArcGetsAShortTail() {
        val t = Beam.tail(-90f, 20f, -70f)
        assertTrue(t.sumOf { it.sweep.toDouble() }.toFloat() <= 20f + eps)
    }

    @Test
    fun blockFollowsPhase() {
        assertEquals(-1, Beam.block(0, 0.3f))
        assertEquals(0, Beam.block(10, 0f))
        assertEquals(5, Beam.block(10, 0.55f))
        assertEquals(9, Beam.block(10, 0.999f))
        assertEquals(2, Beam.block(10, 1.25f))
    }
}
