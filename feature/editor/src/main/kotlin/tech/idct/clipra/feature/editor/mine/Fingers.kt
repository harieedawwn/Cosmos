package tech.idct.clipra.feature.editor.mine

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import tech.idct.clipra.core.designsystem.feel.Feel

/**
 * Tells a tap with two or three fingers from a pinch, a drag and a rest. Give it every event of
 * one gesture. Once any finger has moved more than [slop] pixels it is no tap ([over]).
 */
internal class FingerTap(private val slop: Float, private val fromMs: Long) {
    private var most = 0
    private val moved = HashMap<PointerId, Offset>()

    /** It can't be a tap any more. */
    var over = false
        private set

    /** How many fingers tapped, once the last has lifted; 0 for anything else. */
    fun on(event: PointerEvent): Int {
        most = maxOf(most, event.changes.count { it.pressed || it.previousPressed })
        event.changes.forEach { change ->
            val way = (moved[change.id] ?: Offset.Zero) + change.positionChangeIgnoreConsumed()
            moved[change.id] = way
            if (way.getDistance() > slop) over = true
            if (change.uptimeMillis - fromMs > Feel.FINGERS_TAP_MS) over = true
        }
        return if (!over && event.changes.none { it.pressed } && most in 2..3) most else 0
    }
}

/** Calls [onTap] for a tap with two or three fingers here; it takes no touch from anything. */
internal fun Modifier.fingerTaps(key: Any?, onTap: (fingers: Int) -> Unit): Modifier =
    pointerInput(key) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, PointerEventPass.Initial)
            val tap = FingerTap(viewConfiguration.touchSlop, down.uptimeMillis)
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val fingers = tap.on(event)
                if (fingers > 0) onTap(fingers)
            } while (event.changes.any { it.pressed })
        }
    }

/**
 * Calls [onHold] when one finger has rested here for [ms], also on a button inside, and [onEnd]
 * when it lifts. From the hold on nothing else gets the finger, so the button isn't tapped.
 */
internal fun Modifier.holding(
    key: Any?,
    ms: Long? = null,
    onEnd: () -> Unit = {},
    onHold: () -> Unit,
): Modifier = pointerInput(key) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, PointerEventPass.Initial)
        var way = Offset.Zero
        val rested = withTimeoutOrNull(ms ?: viewConfiguration.longPressTimeoutMillis) {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id }
                way += change?.positionChangeIgnoreConsumed() ?: Offset.Zero
                if (event.changes.size > 1 || change?.pressed != true ||
                    way.getDistance() > viewConfiguration.touchSlop
                ) {
                    break
                }
            }
        } == null
        if (!rested) return@awaitEachGesture
        onHold()
        try {
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
        } finally {
            onEnd()
        }
    }
}
