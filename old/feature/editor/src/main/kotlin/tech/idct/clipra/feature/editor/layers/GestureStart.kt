package tech.idct.clipra.feature.editor.layers

import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import kotlin.math.PI
import kotlin.math.abs

/**
 * When a touch becomes a gesture: once the fingers have moved, pinched or turned by more than
 * [touchSlop] pixels. What they did up to there is left out, so nothing jumps when it begins.
 * Give it every event until then and after.
 */
internal class GestureStart(private val touchSlop: Float) {
    private var pan = Offset.Zero
    private var zoom = 1f
    private var turn = 0f
    private var begun = false

    /** Whether the last event is the one that began the gesture. */
    var justNow = false
        private set

    /** The way the fingers went before it began, and how far beyond it they are at that event. */
    var slop = Offset.Zero
        private set
    var over = Offset.Zero
        private set

    /** Whether the gesture is on. */
    fun on(event: PointerEvent): Boolean {
        justNow = false
        if (begun) return true
        pan += event.calculatePan()
        zoom *= event.calculateZoom()
        turn += event.calculateRotation()
        val size = event.calculateCentroidSize(useCurrent = false)
        val far = pan.getDistance()
        begun = far > touchSlop || abs(1 - zoom) * size > touchSlop ||
            abs(turn * PI.toFloat() * size / 180f) > touchSlop
        if (begun) {
            justNow = true
            slop = if (far > touchSlop) pan * (touchSlop / far) else pan
            over = pan - slop
        }
        return begun
    }

    /** Whether [part] of [over], one of its axes, is a real part of the way and not a wobble. */
    fun isAlong(part: Float) = abs(part) > over.getDistance() / 3
}

/**
 * Holds a value at 0 while it is within [reach] of it. One that is let go from there first has
 * to leave before it is held again.
 */
internal class Snap(private val reach: Float) {
    private var free = false

    fun start(value: Float, freed: Boolean) {
        free = freed && abs(value) < reach
    }

    fun at(value: Float): Float {
        val near = abs(value) < reach
        if (!near) free = false
        return if (near && !free) 0f else value
    }
}
