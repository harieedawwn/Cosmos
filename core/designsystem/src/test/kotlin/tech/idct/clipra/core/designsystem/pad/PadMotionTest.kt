package tech.idct.clipra.core.designsystem.pad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import tech.idct.clipra.core.designsystem.feel.PadFeel

/** docs/spec/product.md, Precision pad: how far a value goes for what the finger does. */
class PadMotionTest {
    private val feel = PadFeel()
    private val axis = PadAxis(0f..200f, 100f, snaps = listOf(0f, 100f, 200f))

    /** Drags [dp] at [speed] dp/s in frames of [frameMs], and says where the value ends. */
    private fun drag(from: Float, dp: Float, speed: Float, frameMs: Long = 16): Float {
        val motion = PadSpeed { feel }
        val drag = PadDrag(axis, from) { feel }
        val step = speed * frameMs / 1000
        var left = dp
        while (left > 0f) {
            val move = minOf(step, left)
            drag.move(move, motion.gain(move, 0f, frameMs))
            left -= move
        }
        return drag.value
    }

    @Test
    fun aSlowTenDpDragMovesAboutOneAndAHalf() {
        assertEquals(41.5f, drag(from = 40f, dp = 10f, speed = 30f), 0.05f)
    }

    @Test
    fun aFastDragCoversTheRange() {
        assertTrue(drag(from = 0f, dp = 90f, speed = 2000f) > 95f)
    }

    @Test
    fun theFrameRateDoesNotChangeTheResult() {
        val at60 = drag(from = 10f, dp = 60f, speed = 300f, frameMs = 16)
        val at120 = drag(from = 10f, dp = 60f, speed = 300f, frameMs = 8)
        assertEquals(at60, at120, 1.5f)
    }

    @Test
    fun aValueCatchesOnASnapAndLeavesItAfterALittleMore() {
        val drag = PadDrag(axis, 99f) { feel }
        assertTrue(drag.move(3f, 1f))
        assertEquals(100f, drag.value, 0f)
        assertFalse(drag.move(5f, 1f))
        assertEquals(100f, drag.value, 0f)
        drag.move(3f, 1f)
        assertEquals(102f, drag.value, 0.01f)
    }

    @Test
    fun aDragFromASnapIsFreeAtOnce() {
        val drag = PadDrag(axis, 100f) { feel }
        assertFalse(drag.move(1f, 1f))
        assertEquals(101f, drag.value, 0f)
    }

    @Test
    fun typedNumbersAreRead() {
        assertEquals(1.5f, readNumber("1,5"))
        assertEquals(1.5f, readNumber("1.5×"))
        assertEquals(-18f, readNumber("−18 %"))
        assertEquals(null, readNumber("abc"))
    }
}
