package tech.idct.clipra.feature.editor.arrange

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import tech.idct.clipra.core.data.mine.Arranged
import tech.idct.clipra.core.data.mine.Arrangement
import kotlin.math.floor

/**
 * A bar and its drawer while the user moves tools between them. Both are grids of cells
 * [cell] wide and [row] high, the bar's from [barTop] on and the drawer's from [drawerTop]; the
 * dragged tool follows the finger and the others make room as it goes. All places are pixels in
 * the board.
 */
@Stable
internal class ArrangeState(start: Arranged<String>, private val onChange: (Arrangement) -> Unit) {
    var shown by mutableStateOf(start.shown)
        private set
    var hidden by mutableStateOf(start.hidden)
        private set

    /** The tool under the finger, and where the finger is. */
    var held by mutableStateOf<String?>(null)
        private set
    var finger by mutableStateOf(Offset.Zero)
        private set

    /** From the finger to the corner of what it holds. */
    var grip = Offset.Zero
        private set

    var columns by mutableStateOf(5)
    var cell by mutableStateOf(1f)
    var row by mutableStateOf(1f)
    var barTop = 0f

    /** Between the bar's last row and the drawer's first. */
    var between = 0f

    private fun rows(count: Int) = maxOf(1, (count + columns - 1) / columns)

    val drawerTop: Float get() = barTop + rows(shown.size) * row + between
    val height: Float get() = drawerTop + rows(hidden.size) * row

    /** The corner of a tool's cell. */
    fun place(id: String): Offset {
        val at = shown.indexOf(id)
        return if (at >= 0) corner(barTop, at) else corner(drawerTop, hidden.indexOf(id))
    }

    private fun corner(top: Float, at: Int) = Offset(at % columns * cell, top + at / columns * row)

    fun toolAt(at: Offset): String? = (shown + hidden).firstOrNull { id ->
        val from = at - place(id)
        from.x >= 0 && from.x < cell && from.y >= 0 && from.y < row
    }

    fun pickUp(id: String, at: Offset) {
        held = id
        finger = at
        grip = place(id) - at
    }

    /** The finger, holding a tool, is at [at]; true when the others made room for it. */
    fun move(at: Offset): Boolean {
        val id = held ?: return false
        finger = at
        // Its middle decides, so it lands where it is seen.
        val middle = at + grip + Offset(cell / 2, row / 2)
        val toBar = middle.y < drawerTop - between / 2
        // The bar keeps at least one tool, or there would be nothing left to hold.
        if (!toBar && shown == listOf(id)) return false
        val top = if (toBar) barTop else drawerTop
        val others = (if (toBar) shown else hidden) - id
        val line = floor((middle.y - top) / row).toInt().coerceAtLeast(0)
        val column = floor(middle.x / cell).toInt().coerceIn(0, columns - 1)
        val index = (line * columns + column).coerceIn(0, others.size)
        val next = others.toMutableList().apply { add(index, id) }
        if (next == (if (toBar) shown else hidden)) return false
        if (toBar) {
            hidden = hidden - id
            shown = next
        } else {
            shown = shown - id
            hidden = next
        }
        return true
    }

    fun drop() {
        if (held == null) return
        held = null
        keep()
    }

    /** Puts a tool away, or takes it out to the end of the bar. */
    fun flip(id: String) {
        if (id in shown) {
            if (shown.size == 1) return
            shown = shown - id
            hidden = listOf(id) + hidden
        } else {
            hidden = hidden - id
            shown = shown + id
        }
        keep()
    }

    /** Moves a tool one place on the bar. */
    fun step(id: String, by: Int) {
        val from = shown.indexOf(id)
        val to = from + by
        if (from < 0 || to !in shown.indices) return
        shown = shown.toMutableList().apply { add(to, removeAt(from)) }
        keep()
    }

    private fun keep() = onChange(Arrangement(shown, hidden))
}

/** [Arranged] places after [from] changed places with [to]; one of them may be in the drawer. */
internal fun Arranged<String>.swapped(from: String, to: String): Arrangement {
    val swap = { id: String ->
        when (id) {
            from -> to
            to -> from
            else -> id
        }
    }
    return Arrangement(shown.map(swap), hidden.map(swap))
}
