package tech.idct.clipra.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CurveTest {
    @Test
    fun everyCurveStartsAtTheOneKeyframeAndEndsAtTheOther() {
        for (curve in NamedCurve.entries.map { it.curve } + Curve.Linear) {
            assertEquals(0f, curve.at(0f), 0f)
            assertEquals(1f, curve.at(1f), 0f)
            assertEquals(0f, curve.at(-1f), 0f)
            assertEquals(1f, curve.at(2f), 0f)
        }
    }

    /** What CSS draws for cubic-bezier(0.25, 0.1, 0.25, 1), its "ease". */
    @Test
    fun aKnownCurveHasItsKnownValues() {
        val ease = Curve(0.25f, 0.1f, 0.25f, 1f)
        assertEquals(0.0948f, ease.at(0.1f), 5e-4f)
        assertEquals(0.4085f, ease.at(0.25f), 5e-4f)
        assertEquals(0.8024f, ease.at(0.5f), 5e-4f)
        assertEquals(0.9605f, ease.at(0.75f), 5e-4f)
    }

    @Test
    fun theOldEasingsMoveAsTheyDid() {
        for (easing in Easing.entries) {
            for (i in 0..100) {
                assertEquals(Transitions.ease(easing, i / 100f), easing.curve.at(i / 100f), 1e-6f)
            }
        }
    }

    @Test
    fun theNamedShapesMoveAsTheyAreCalled() {
        fun peak(curve: Curve) = (0..100).maxOf { curve.at(it / 100f) }
        assertTrue(peak(Curve.Bounce) > 1.05f)
        for (still in listOf(Curve.Smooth, Curve.Rush, Curve.Gentle)) {
            assertTrue(peak(still) <= 1f)
        }
        assertTrue("rush starts late", Curve.Rush.at(0.5f) < 0.25f)
        assertTrue("gentle lands early", Curve.Gentle.at(0.5f) > 0.9f)
    }

    /** Handles straight up and down, and beyond their range, still give one value per time. */
    @Test
    fun steepHandlesDontBreakIt() {
        for (curve in listOf(
            Curve(1f, 0f, 0f, 1f),
            Curve(0f, 1f, 1f, 0f),
            Curve(5f, 0f, -3f, 1f),
        )) {
            var before = 0f
            for (i in 0..1000) {
                val now = curve.at(i / 1000f)
                assertTrue(now.isFinite() && now in -0.01f..1.01f)
                if (curve.x1 != 0f) assertTrue(now >= before - 1e-4f)
                before = now
            }
        }
    }

    @Test
    fun aToneCurveGoesThroughItsPointsAndAFlatOneChangesNothing() {
        val points = listOf(0.1f, 0.2f, 0.6f, 0.8f, 0.9f)
        points.forEachIndexed { i, y -> assertEquals(y, ToneCurve.at(points, i / 4f), 1e-6f) }
        for (i in 0..100) assertEquals(i / 100f, ToneCurve.at(ToneCurve.Flat, i / 100f), 1e-6f)
    }

    /** Shadows and highlights keep black, white and the order of the tones between them. */
    @Test
    fun shadowsAndHighlightsMoveTheirOwnTones() {
        fun grey(x: Float, grade: ColorGrade) =
            ColorMath.apply(floatArrayOf(x, x, x), 0.5f, 0.5f, grade, null)[0]
        val lifted = ColorGrade(shadows = 100f)
        assertTrue(grey(0.25f, lifted) - 0.25f > 3 * (grey(0.8f, lifted) - 0.8f))
        for (low in listOf(-100f, 0f, 100f)) {
            for (high in listOf(-100f, 0f, 100f)) {
                val grade = ColorGrade(shadows = low, highlights = high)
                assertEquals(0f, grey(0f, grade), 1e-6f)
                assertEquals(1f, grey(1f, grade), 1e-5f)
                val tones = (0..100).map { grey(it / 100f, grade) }
                assertTrue("$low $high", tones.zipWithNext().all { (a, b) -> b >= a - 1e-5f })
            }
        }
    }
}
