package dev.aicon.studio.ui.studio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The activity line must never draw outside the card it sits in. These tests
 * hold that as a rule, at every width from a hairline to a tablet, so a bar
 * that escapes the card fails the build instead of reaching a phone.
 */
class WaitGeometryTest {

    private val widths = listOf(1f, 12f, 30f, 120f, 300f, 1080f)
    private val speeds = listOf(0.0, 7.4, 42.0, 240.0)
    private val pulses = listOf(0, 1, 7, 512)

    @Test
    fun writingBarsStayInsideTheLine() {
        for (w in widths) {
            for (speed in speeds) {
                for (pulse in pulses) {
                    for (reduced in listOf(false, true)) {
                        val bars = WaitGeometry.bars(w, 4f, speed, pulse, reduced)
                        assertEquals(24, bars.size)
                        for (bar in bars) {
                            assertTrue("left " + bar + " escaped 0.." + w, bar.left >= 0f && bar.left <= w)
                            assertTrue("right " + bar + " escaped 0.." + w, bar.right >= 0f && bar.right <= w)
                            assertTrue("bar " + bar + " is inverted", bar.left <= bar.right)
                            assertTrue("bar " + bar + " height", bar.height >= 1.5f && bar.height <= 4f)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun writingBarsStayInsideAShortLine() {
        val bars = WaitGeometry.bars(18f, 3f, 9.0, 64, reduced = false)
        for (bar in bars) {
            assertTrue("right " + bar + " escaped 18", bar.right <= 18f)
            assertTrue("left " + bar + " negative", bar.left >= 0f)
        }
    }

    @Test
    fun sweepNeverLeavesTheLine() {
        for (w in widths) {
            for (phase in listOf(-0.5f, 0f, 0.01f, 0.5f, 0.99f, 1f, 2f)) {
                val (from, to) = WaitGeometry.sweep(w, w * 0.3f, phase)
                assertTrue("sweep start " + from + " escaped 0.." + w, from >= 0f && from <= w)
                assertTrue("sweep end " + to + " escaped 0.." + w, to >= 0f && to <= w)
                assertTrue("sweep inverted " + from + ".." + to, from <= to)
            }
        }
    }

    @Test
    fun sweepIsEmptyWhenThereIsNoRoom() {
        assertEquals(0f to 0f, WaitGeometry.sweep(0f, 10f, 0.5f))
    }

    @Test
    fun filledIsClampedToTheLine() {
        assertEquals(0f, WaitGeometry.filled(300f, -1f), 0.001f)
        assertEquals(300f, WaitGeometry.filled(300f, 4f), 0.001f)
        assertEquals(126f, WaitGeometry.filled(300f, 0.42f), 0.001f)
        assertEquals(0f, WaitGeometry.filled(0f, 0.5f), 0.001f)
    }

    @Test
    fun aZeroWidthLineDrawsNothing() {
        assertTrue(WaitGeometry.bars(0f, 4f, 7.0, 3, false).isEmpty())
        assertTrue(WaitGeometry.bars(300f, 0f, 7.0, 3, false).isEmpty())
    }
}
