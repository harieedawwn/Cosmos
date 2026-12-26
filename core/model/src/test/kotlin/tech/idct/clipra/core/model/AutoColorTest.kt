package tech.idct.clipra.core.model

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Auto colour on synthetic frames, judged on what the grade does to their pixels. */
class AutoColorTest {
    /** A ramp of near-greys from [from] to [to], each channel scaled by [cast]. */
    private fun frame(from: Float, to: Float, cast: FloatArray = floatArrayOf(1f, 1f, 1f)) =
        IntArray(1000) { i ->
            val v = from + (to - from) * i / 999
            val (r, g, b) = FloatArray(3) {
                (v * cast[it]).coerceIn(0f, 1f)
            }.map { (it * 255).toInt() }
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }

    private fun graded(pixels: IntArray): IntArray {
        val grade = AutoColor.grade(ColorStats.of(pixels))
        return IntArray(pixels.size) { i ->
            val rgb = FloatArray(3) { (pixels[i] shr (16 - 8 * it) and 0xFF) / 255f }
            val (r, g, b) = ColorMath.apply(rgb, 0.5f, 0.5f, grade, null).map { (it * 255).toInt() }
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
    }

    @Test
    fun aDarkFrameGetsBrighter() {
        val dark = frame(0.01f, 0.35f)
        val before = ColorStats.of(dark)
        val after = ColorStats.of(graded(dark))
        assertTrue("${after.median}", after.median > before.median + 0.04f)
        assertTrue(after.high > before.high + 0.08f)
    }

    @Test
    fun aBrightFrameComesDown() {
        val bright = frame(0.45f, 1f)
        val before = ColorStats.of(bright)
        val after = ColorStats.of(graded(bright))
        assertTrue("${after.median}", after.median < before.median - 0.05f)
        assertTrue(after.low < before.low - 0.1f)
    }

    @Test
    fun aYellowCastIsReduced() {
        val yellow = frame(0.05f, 0.85f, floatArrayOf(1.1f, 1.05f, 0.75f))
        val before = ColorStats.of(yellow)
        val after = ColorStats.of(graded(yellow))
        assertTrue((after.red - after.blue) < (before.red - before.blue) * 0.75f)
    }

    @Test
    fun aGoodFrameBarelyChanges() {
        val good = frame(0.03f, 0.95f)
        val after = graded(good)
        val change = good.indices.map { abs((after[it] and 0xFF) - (good[it] and 0xFF)) }.average()
        assertTrue("$change", change / 255 < 0.03)
    }

    @Test
    fun skinIsNotTakenForACast() {
        val skin = IntArray(100) { 0xFFC68A6E.toInt() }
        val grade = AutoColor.grade(ColorStats.of(skin))
        assertTrue("${grade.temperature}", abs(grade.temperature) < 20f)
        assertTrue(grade.saturation == 0f)
    }
}
