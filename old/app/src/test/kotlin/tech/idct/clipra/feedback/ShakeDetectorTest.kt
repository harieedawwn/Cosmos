package tech.idct.clipra.feedback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShakeDetectorTest {
    private val detector = ShakeDetector()

    /** Swings [g] to one side and the other every [everyMs]; true when it counted as a shake. */
    private fun swing(g: Float, everyMs: Long, times: Int): Boolean =
        (0 until times).any { detector.push(if (it % 2 == 0) g else -g, 0f, 1f, it * everyMs) }

    @Test
    fun aHardShakeIsOne() = assertTrue(swing(g = 3f, everyMs = 120, times = 6))

    @Test
    fun walkingIsNot() = assertFalse(swing(g = 1.4f, everyMs = 250, times = 40))

    @Test
    fun slowTurnsAreNot() = assertFalse(swing(g = 3f, everyMs = 700, times = 20))

    @Test
    fun puttingItDownHardIsNot() {
        // One knock, felt over several samples in the same direction.
        assertFalse((0L..10L).any { detector.push(0f, 0f, 4f, it * 20) })
    }
}
