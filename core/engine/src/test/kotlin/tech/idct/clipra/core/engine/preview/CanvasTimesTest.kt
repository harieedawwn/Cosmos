package tech.idct.clipra.core.engine.preview

import org.junit.Assert.assertEquals
import org.junit.Test

class CanvasTimesTest {
    @Test
    fun aSeekShowsTheNextFrameOfTheCanvas() {
        assertEquals(0, CanvasTimes.shownAt(0, 30, 1_000_000))
        assertEquals(33_333, CanvasTimes.shownAt(1, 30, 1_000_000))
        // 33.333 ms, as the player's milliseconds cut it.
        assertEquals(33_333, CanvasTimes.shownAt(33, 30, 1_000_000))
        assertEquals(500_000, CanvasTimes.shownAt(500, 30, 1_000_000))
    }

    @Test
    fun theEndShowsTheLastFrame() {
        assertEquals(966_666, CanvasTimes.shownAt(1_000, 30, 1_000_000))
        assertEquals(0, CanvasTimes.shownAt(5, 30, 0))
    }
}
