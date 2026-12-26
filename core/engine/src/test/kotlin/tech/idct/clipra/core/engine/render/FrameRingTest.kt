package tech.idct.clipra.core.engine.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FrameRingTest {
    private val freed = mutableListOf<String>()
    private val ring = FrameRing<String>(3) { freed += it }

    @Test
    fun givesTheFrameThatShowsAtATime() {
        ring.add(0, "a", null)
        ring.add(33, "b", 0)
        ring.add(66, "c", 33)

        assertEquals(0L to "a", ring.at(32))
        assertEquals(33L to "b", ring.at(33))
        // What follows the last one isn't known yet.
        assertNull(ring.at(66))
        assertNull(ring.at(-1))
    }

    @Test
    fun aSeekBetweenFramesLeavesAGap() {
        ring.add(0, "a", null)
        ring.add(500, "b", null)
        ring.add(533, "c", 500)

        assertNull("Frames lie between", ring.at(100))
        assertEquals(500L to "b", ring.at(510))
    }

    @Test
    fun keepsTheNewestAndFreesEachOnce() {
        ring.add(0, "a", null)
        ring.add(33, "b", 0)
        ring.add(66, "c", 33)
        ring.add(100, "d", 66)
        ring.add(100, "e", 66)
        assertEquals(listOf("a", "d"), freed)

        ring.clear()
        assertEquals(listOf("a", "d", "b", "c", "e"), freed)
        assertNull(ring.at(40))
    }
}
