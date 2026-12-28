package tech.idct.clipra.core.designsystem.petal

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** The flower's sizes in dp, and which petal a finger is on. Petals run clockwise from the top. */
object PetalGeometry {
    const val COUNT = 6
    const val HEART_RADIUS = 33f

    /** From the middle of the flower to the tip and to the far end of a petal. */
    const val TIP = 39f
    const val REACH = 156f

    /** Half of a petal's width at its widest. */
    const val HALF_WIDTH = 57f

    /** From the middle of the flower to where a petal's icon and name are centred. */
    const val LABEL_AT = 107f

    /** A finger further out than this has left the flower. */
    const val LEAVE = 210f

    /** Kept free between the flower and the edges of the screen. */
    const val MARGIN = 6f

    /** Which way petal [index] points, as a unit vector. */
    fun direction(index: Int): Offset {
        val angle = index * 2 * PI / COUNT
        return Offset(sin(angle).toFloat(), -cos(angle).toFloat())
    }

    /** The petal under [from], a finger's place seen from the middle of the flower, in dp. */
    fun petalAt(from: Offset): Int? {
        val distance = from.getDistance()
        if (distance < HEART_RADIUS || distance > LEAVE) return null
        val turn = atan2(from.x.toDouble(), -from.y.toDouble()) / (2 * PI) * COUNT
        return Math.floorMod(turn.roundToInt(), COUNT)
    }

    /** The flower's middle for a hold at [at], moved so that the whole of it is inside [area]. */
    fun place(at: Offset, area: Size): Offset {
        // The widest petals point 60 degrees off the vertical.
        val across = REACH_ACROSS + MARGIN
        val up = REACH + MARGIN
        return Offset(within(at.x, across, area.width), within(at.y, up, area.height))
    }

    private fun within(at: Float, room: Float, length: Float) =
        if (length < 2 * room) length / 2 else at.coerceIn(room, length - room)

    /** How far a petal beside the vertical ones reaches to the side. */
    const val REACH_ACROSS = 154f

    /** The top petal, around the flower's middle at 0,0, with [px] pixels to a dp. */
    fun petal(px: Float): Path = Path().apply {
        val w = HALF_WIDTH * px
        // The tip is rounded: the sides end a little above it.
        moveTo(-7f * px, -49f * px)
        cubicTo(-0.36f * w, -62f * px, -w, -82f * px, -w, -108f * px)
        cubicTo(-w, -140f * px, -0.62f * w, -REACH * px, 0f, -REACH * px)
        cubicTo(0.62f * w, -REACH * px, w, -140f * px, w, -108f * px)
        cubicTo(w, -82f * px, 0.36f * w, -62f * px, 7f * px, -49f * px)
        quadraticTo(0f, -(TIP - 3) * px, -7f * px, -49f * px)
        close()
    }
}
