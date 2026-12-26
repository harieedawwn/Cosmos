package tech.idct.clipra.core.model

import kotlinx.serialization.Serializable
import kotlin.math.abs

/**
 * How a value gets from one keyframe to the next: a cubic curve from (0, 0) to (1, 1) with two
 * handles, time across and progress up. A handle stays between the two moments ([x1] and [x2]
 * are held to 0..1), but may go above or below them ([y1], [y2]), which overshoots.
 */
@Serializable
data class Curve(val x1: Float, val y1: Float, val x2: Float, val y2: Float) {
    /** Progress at [time], both 0 to 1; progress may leave that range on the way. */
    fun at(time: Float): Float {
        if (time <= 0f) return 0f
        if (time >= 1f) return 1f
        val a = x1.coerceIn(0f, 1f).toDouble()
        val b = x2.coerceIn(0f, 1f).toDouble()
        return point(y1.toDouble(), y2.toDouble(), solve(a, b, time.toDouble())).toFloat()
    }

    companion object {
        private const val THIRD = 1f / 3f

        /** The same speed all the way. */
        val Linear = Curve(THIRD, THIRD, 2 * THIRD, 2 * THIRD)

        /** Slow at both ends. A new keyframe has this one. */
        val Smooth = Curve(THIRD, 0f, 2 * THIRD, 1f)

        /** Goes past the end and comes back. */
        val Bounce = Curve(0.34f, 1.56f, 0.64f, 1f)

        /** Gathers speed and arrives at full speed. */
        val Rush = Curve(0.7f, 0f, 0.84f, 0.2f)

        /** Off at once, then a long soft landing. */
        val Gentle = Curve(0.16f, 1f, 0.3f, 1f)

        /** Handles may reach this far above and below the two values. */
        const val OVERSHOOT = 0.75f

        /** Where along the curve its time is [time]; time never runs back, so halving finds it. */
        private fun solve(a: Double, b: Double, time: Double): Double {
            var s = time
            repeat(NEWTON) {
                val miss = point(a, b, s) - time
                if (abs(miss) < CLOSE) return s
                val slope = slope(a, b, s)
                if (abs(slope) < FLAT) return@repeat
                s -= miss / slope
            }
            var low = 0.0
            var high = 1.0
            s = time
            repeat(HALVINGS) {
                if (point(a, b, s) < time) low = s else high = s
                s = (low + high) / 2
            }
            return s
        }

        private fun point(a: Double, b: Double, s: Double): Double {
            val rest = 1 - s
            return 3 * rest * rest * s * a + 3 * rest * s * s * b + s * s * s
        }

        private fun slope(a: Double, b: Double, s: Double): Double {
            val rest = 1 - s
            return 3 * rest * rest * a + 6 * rest * s * (b - a) + 3 * s * s * (1 - b)
        }

        private const val NEWTON = 6
        private const val HALVINGS = 30
        private const val CLOSE = 1e-7
        private const val FLAT = 1e-4
    }
}

/** The named shapes of the curve editor, in the order it shows them. */
enum class NamedCurve(val curve: Curve) {
    Smooth(Curve.Smooth),
    Bounce(Curve.Bounce),
    Rush(Curve.Rush),
    Gentle(Curve.Gentle),
}

/** The curve that moves exactly as this easing does. */
val Easing.curve: Curve
    get() = when (this) {
        Easing.Linear -> Curve.Linear
        Easing.EaseInOut -> Curve.Smooth
        Easing.EaseOut -> Curve(1f / 3f, 2f / 3f, 2f / 3f, 1f)
    }
