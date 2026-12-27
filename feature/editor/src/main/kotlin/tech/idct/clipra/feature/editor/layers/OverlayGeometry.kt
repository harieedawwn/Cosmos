package tech.idct.clipra.feature.editor.layers

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.model.CellRect
import tech.idct.clipra.core.model.Point
import tech.idct.clipra.core.model.Size
import tech.idct.clipra.core.model.Transform
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** The transform with its crop at the edges of [content], to draw and catch the handles by. */
internal fun Transform.around(content: Rect?): Transform = if (content == null) {
    this
} else {
    copy(
        cropLeft = content.left,
        cropTop = content.top,
        cropRight = 1 - content.right,
        cropBottom = 1 - content.bottom,
    )
}

internal val KNOB_DISTANCE = 29.dp
internal val EDGE = 6.dp

/** An upright box from edge to edge of the area, or beyond, with all of its corners in it. */
internal fun List<Offset>.within(height: Float, edge: Float): List<Offset> {
    val upright = abs(this[0].y - this[1].y) < 1f
    if (!upright || minOf { it.y } > edge || maxOf { it.y } < height - edge) return this
    return map { it.copy(y = it.y.coerceIn(edge, height - edge)) }
}

/** [corners] pushed out by [margin] along the picture's own edges. */
internal fun expand(corners: List<Offset>, margin: Float): List<Offset> {
    val across = unit(corners[1] - corners[0])
    val down = unit(corners[2] - corners[0])
    return listOf(
        corners[0] - across * margin - down * margin,
        corners[1] + across * margin - down * margin,
        corners[2] - across * margin + down * margin,
        corners[3] + across * margin + down * margin,
    )
}

/**
 * The middle of the edge the turning knob is at, and the way out from there: the upper edge, or
 * the lower one where the knob would be off the area above but not below.
 */
internal fun knobSide(
    corners: List<Offset>,
    rotation: Float,
    knob: Float,
    height: Float,
): Pair<Offset, Offset> {
    val angle = Math.toRadians(rotation.toDouble())
    val up = Offset(sin(angle).toFloat(), -cos(angle).toFloat())
    val centre = Offset(
        corners.sumOf { it.x.toDouble() }.toFloat() / 4,
        corners.sumOf { it.y.toDouble() }.toFloat() / 4,
    )
    val extent = corners.maxOf { (it - centre).x * up.x + (it - centre).y * up.y }
    val inside = { way: Offset ->
        (centre + way * (extent + knob)).y in knob / 3..height - knob / 3
    }
    val out = if (!inside(up) && inside(-up)) -up else up
    return centre + out * extent to out
}

private fun unit(offset: Offset): Offset {
    val length = offset.getDistance()
    return if (length == 0f) Offset.Zero else offset / length
}

/**
 * Where the frame sits in the overlay: centred, [width] × [height] view pixels, [scale] view
 * pixels per frame pixel.
 */
internal class FrameBox(
    val left: Float,
    val top: Float,
    val scale: Float,
    val width: Float,
    val height: Float,
) {
    fun view(point: Point) = Offset(left + point.x * scale, top + point.y * scale)

    fun frame(offset: Offset) = Point((offset.x - left) / scale, (offset.y - top) / scale)

    companion object {
        /** The frame centred in the view; for a mosaic [cell] (#17), the cell within it. */
        fun of(viewWidth: Float, viewHeight: Float, frame: Size, cell: CellRect? = null): FrameBox {
            val scale = minOf(viewWidth / frame.width, viewHeight / frame.height)
            val width = frame.width * scale
            val height = frame.height * scale
            val left = (viewWidth - width) / 2
            val top = (viewHeight - height) / 2
            if (cell == null) return FrameBox(left, top, scale, width, height)
            return FrameBox(
                left + cell.left * width,
                top + cell.top * height,
                scale,
                cell.width * width,
                cell.height * height,
            )
        }
    }
}
