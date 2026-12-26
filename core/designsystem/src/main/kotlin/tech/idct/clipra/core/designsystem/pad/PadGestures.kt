package tech.idct.clipra.core.designsystem.pad

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange

/** What a finger does on a pad. Distances are in dp. */
internal interface PadTouch {
    fun start()

    fun move(dx: Float, dy: Float, ms: Long)

    /** The finger lifted, or something took the gesture over, after it had moved. */
    fun end()

    fun doubleTap()
}

/**
 * One finger on a pad. Touching changes nothing: a drag starts once the finger has moved
 * [DRAG_SLOP_DP], and from there the whole way counts. Two taps in a row are a double tap.
 */
internal fun Modifier.padGestures(key: Any?, touch: () -> PadTouch): Modifier = pointerInput(key) {
    var lastTap = Long.MIN_VALUE / 2
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        val pad = touch()
        var waiting = Offset.Zero
        var since = down.uptimeMillis
        var dragging = false
        try {
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (change.changedToUp()) {
                    change.consume()
                    if (!dragging) {
                        if (change.uptimeMillis - lastTap <
                            viewConfiguration.doubleTapTimeoutMillis
                        ) {
                            pad.doubleTap()
                            lastTap = Long.MIN_VALUE / 2
                        } else {
                            lastTap = change.uptimeMillis
                        }
                    }
                    break
                }
                if (!change.pressed) break
                waiting += change.positionChange() / density
                change.consume()
                if (!dragging && waiting.getDistance() < DRAG_SLOP_DP) continue
                if (waiting == Offset.Zero) continue
                if (!dragging) {
                    dragging = true
                    pad.start()
                }
                pad.move(waiting.x, waiting.y, change.uptimeMillis - since)
                waiting = Offset.Zero
                since = change.uptimeMillis
            }
        } finally {
            if (dragging) pad.end()
        }
    }
}

/** Less than this is a tap that shook, not a drag. */
private const val DRAG_SLOP_DP = 2f
