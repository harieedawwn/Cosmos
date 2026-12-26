package tech.idct.clipra.core.designsystem.pad

import tech.idct.clipra.core.designsystem.feel.PadFeel
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sign

/** Value units per dp of finger movement at [speed] dp/s. */
fun PadFeel.gainAt(speed: Float): Float = when {
    speed <= slowSpeed -> slowGain
    speed < midSpeed -> ease(slowGain, midGain, (speed - slowSpeed) / (midSpeed - slowSpeed))
    speed < fastSpeed -> ease(midGain, fastGain, (speed - midSpeed) / (fastSpeed - midSpeed))
    else -> fastGain
}

private fun ease(from: Float, to: Float, t: Float) = from + (to - from) * t * t * (3 - 2 * t)

/**
 * What one axis of a pad changes: a value in [range], where one pad unit is worth [unit]. It
 * catches lightly on the [snaps], and a double tap brings back [default].
 */
data class PadAxis(
    val range: ClosedFloatingPointRange<Float>,
    val default: Float,
    val unit: Float = 1f,
    val snaps: List<Float> = emptyList(),
    /** The finest value shown and kept. */
    val step: Float = unit,
) {
    fun rounded(value: Float): Float =
        ((value / step).roundToInt() * step).coerceIn(range.start, range.endInclusive)
}

/** The finger's speed in dp/s, smoothed; it starts each drag at rest, so nothing ever jumps. */
class PadSpeed(private val feel: () -> PadFeel) {
    private var speed = 0f

    fun reset() {
        speed = 0f
    }

    /** The gain for a move of [dx], [dy] dp that took [ms]. */
    fun gain(dx: Float, dy: Float, ms: Long): Float {
        val feel = feel()
        val elapsed = ms.coerceAtLeast(1).toFloat()
        val now = hypot(dx, dy) / elapsed * 1000
        speed += (now - speed) * (1 - exp(-elapsed / feel.smoothingMs))
        return feel.gainAt(speed)
    }
}

/** Moves one value by finger movement times gain, and holds it a moment on each snap point. */
class PadDrag(private val axis: PadAxis, start: Float, private val feel: () -> PadFeel) {
    var value = start.coerceIn(axis.range.start, axis.range.endInclusive)
        private set

    /** How far the finger has pulled at the snap point the value rests on, or null when free. */
    private var pull: Float? = null

    /** Moves by [dp] at [gain]; true when the value has just caught on a snap point. */
    fun move(dp: Float, gain: Float): Boolean {
        var free = dp
        pull?.let { before ->
            val pulled = before + dp
            val over = abs(pulled) - feel().snapReleaseDp
            if (over < 0) {
                pull = pulled
                return false
            }
            pull = null
            free = over * sign(pulled)
        }
        val from = value
        val to = (from + free * gain * axis.unit)
            .coerceIn(axis.range.start, axis.range.endInclusive)
        value = to
        for (i in axis.snaps.indices) {
            val snap = axis.snaps[i]
            if ((from < snap && to >= snap) || (from > snap && to <= snap)) {
                value = snap
                pull = 0f
                return true
            }
        }
        return false
    }
}
