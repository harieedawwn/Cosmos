package tech.idct.clipra.feature.editor.arrange

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.unit.sp
import tech.idct.clipra.core.designsystem.feel.Feel

/** Two lines of a tool's name. */
internal val LINES = 36.sp

private enum class Began { Tap, Rest, Scroll }

/**
 * A tap on a tool, or a finger that rests on it a moment and carries it; a finger that moves at
 * once scrolls what the board lies in.
 */
internal suspend fun PointerInputScope.boardGestures(
    toolAt: (Offset) -> String?,
    onTap: (String) -> Unit,
    onPickUp: (String, Offset) -> Unit,
    onMove: (Offset) -> Unit,
    onDrop: () -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown()
    val id = toolAt(down.position) ?: return@awaitEachGesture
    val began = withTimeoutOrNull(Feel.PICK_UP_MS) {
        var result: Began? = null
        while (result == null) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
            result = when {
                change == null || change.isConsumed -> Began.Scroll

                change.changedToUp() -> {
                    change.consume()
                    Began.Tap
                }

                (change.position - down.position).getDistance() > viewConfiguration.touchSlop ->
                    Began.Scroll

                else -> null
            }
        }
        result
    } ?: Began.Rest
    when (began) {
        Began.Scroll -> Unit

        Began.Tap -> onTap(id)

        Began.Rest -> {
            var moved = false
            onPickUp(id, down.position)
            try {
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                        ?: break
                    val far = (change.position - down.position).getDistance()
                    moved = moved || far > viewConfiguration.touchSlop
                    val up = change.changedToUp()
                    change.consume()
                    if (moved) onMove(change.position)
                    if (up || !change.pressed) break
                }
            } finally {
                onDrop()
            }
            // Put down where it was: a slow tap.
            if (!moved) onTap(id)
        }
    }
}
