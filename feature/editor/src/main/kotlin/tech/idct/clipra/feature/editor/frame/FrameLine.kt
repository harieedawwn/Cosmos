package tech.idct.clipra.feature.editor.frame

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs

/**
 * The line between the preview and the timeline. All places are pixels of the preview's side
 * along the way it can move, out of the [room] the two share. They are read while laying out
 * only, so dragging the line composes nothing.
 */
@Stable
class FrameLine {
    /** The preview's share while a finger moves the line; null while nobody does. */
    var live by mutableStateOf<Float?>(null)
        private set

    private var room = 1f
    private var usual = 0f
    private var least = 0f
    private var most = 0f
    private var at = 0f

    /** Where the finger would have the line, before it is kept in bounds and caught. */
    private var wanted = 0f

    /**
     * The preview's part of [room]: [share] of it or, with null, the [usual] part, never less
     * than [least] nor so much that the rest has less than [rest].
     */
    fun place(room: Int, share: Float?, usual: Float, least: Float, rest: Float): Int {
        this.room = room.toFloat().coerceAtLeast(1f)
        this.least = minOf(least, this.room)
        most = (room - rest).coerceAtLeast(this.least)
        this.usual = (this.room * usual).coerceIn(this.least, most)
        at = ((live ?: share)?.times(this.room) ?: this.usual).coerceIn(this.least, most)
        return at.toInt()
    }

    fun grab() {
        wanted = at
        live = at / room
    }

    /** Moves the line by [delta]; true when it just caught on its usual place, [near] by. */
    fun drag(delta: Float, near: Float): Boolean {
        wanted = wanted + delta
        val free = wanted.coerceIn(least, most)
        val before = at
        at = if (abs(free - usual) < near) usual else free
        live = at / room
        return at == usual && before != usual
    }

    /** Lets go; the share to keep, null for the usual place. */
    fun drop(): Float? {
        val kept = (at / room).takeIf { at != usual }
        live = null
        return kept
    }

    /** The share after a step of a tenth of the room, for who can't drag. */
    fun step(larger: Boolean): Float =
        ((at + (if (larger) 1 else -1) * room / 10).coerceIn(least, most)) / room
}
