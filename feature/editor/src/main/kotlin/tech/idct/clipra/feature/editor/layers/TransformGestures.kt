package tech.idct.clipra.feature.editor.layers

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.model.CellRect
import tech.idct.clipra.core.model.Cells
import tech.idct.clipra.core.model.ClipGeometry
import tech.idct.clipra.core.model.Point
import tech.idct.clipra.core.model.Size
import tech.idct.clipra.core.model.Transform
import tech.idct.clipra.feature.editor.mine.FingerTap
import kotlin.math.abs
import kotlin.math.roundToInt

/** What a gesture grabbed. */
private sealed interface Grab {
    data object Picture : Grab

    data object Rotate : Grab

    data class Corner(val index: Int) : Grab

    data class CropCorner(val index: Int) : Grab
}

internal suspend fun PointerInputScope.transformGestures(
    frame: Size,
    cell: CellRect?,
    source: Size,
    mode: OverlayMode,
    content: Rect?,
    current: () -> Transform,
    onChange: (Transform) -> Unit,
    onCommit: (Transform) -> Unit,
) {
    val area = Cells.size(frame, cell)
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val start = current()
        val box = FrameBox.of(size.width.toFloat(), size.height.toFloat(), frame, cell)
        val reaches = Reaches(
            handle = 22.dp.toPx(),
            margin = 4.dp.toPx(),
            knob = KNOB_DISTANCE.toPx(),
            height = size.height.toFloat(),
            edge = EDGE.toPx(),
        )
        var grab = grabAt(start.around(content), area, source, mode, box, down.position, reaches)
        if (grab != null) down.consume()

        val centre = box.view(ClipGeometry.centre(start, area))
        var x = start.x
        var y = start.y
        var scale = start.scale
        var rotation = start.rotation
        var result = start
        var changed = false
        // Two fingers that come and go undo; what they move meanwhile doesn't count.
        val tap = FingerTap(viewConfiguration.touchSlop, down.uptimeMillis)
        val begin = GestureStart(viewConfiguration.touchSlop)
        val snapX = Snap(SNAP.toPx())
        val snapY = Snap(SNAP.toPx())
        var ignored = false
        do {
            val event = awaitPointerEvent()
            // Resting on the picture turned into something else.
            ignored = ignored || tap.on(event) > 0 || event.changes.any { it.isConsumed }
            if (ignored) continue
            val pressed = event.changes.count { it.pressed }
            if (grab == null && pressed >= 2 && mode == OverlayMode.Transform) grab = Grab.Picture
            if (grab == null || !begin.on(event)) continue
            if (begin.justNow) {
                // A picture already in the middle leaves it along the finger's way at once.
                snapX.start(start.x * box.width, freed = begin.isAlong(begin.over.x))
                snapY.start(start.y * box.height, freed = begin.isAlong(begin.over.y))
            }
            // Where the finger would be had the gesture begun without the slop.
            val position = event.changes.first().position - begin.slop
            result = when (val held = grab) {
                Grab.Picture -> {
                    val pan = if (begin.justNow) begin.over else event.calculatePan()
                    x += pan.x / box.width
                    y += pan.y / box.height
                    if (!begin.justNow) {
                        scale = (scale * event.calculateZoom()).coerceIn(MIN_SCALE, MAX_SCALE)
                        rotation += event.calculateRotation()
                    }
                    start.copy(
                        x = snapX.at(x * box.width) / box.width,
                        y = snapY.at(y * box.height) / box.height,
                        scale = scale,
                        rotation = snapAngle(rotation),
                    )
                }

                Grab.Rotate -> {
                    val turn = angle(centre, position) - angle(centre, down.position)
                    start.copy(rotation = snapAngle(normalizeDegrees(start.rotation + turn)))
                }

                is Grab.Corner -> {
                    val from = (down.position - centre).getDistance()
                    val to = (position - centre).getDistance()
                    val factor = if (from > 0f) to / from else 1f
                    start.copy(scale = (start.scale * factor).coerceIn(MIN_SCALE, MAX_SCALE))
                }

                is Grab.CropCorner -> {
                    // The corner itself, however far beside it the finger came down.
                    val corner = box.view(ClipGeometry.corners(start, area, source)[held.index])
                    val at = box.frame(position + corner - down.position)
                    val to = ClipGeometry.toSource(start, area, source, at)
                    crop(start, held.index, to)
                }
            }
            event.changes.forEach { if (it.positionChanged()) it.consume() }
            if (changed || result != start) {
                changed = true
                onChange(result)
            }
        } while (event.changes.any { it.pressed })
        if (changed && !ignored) {
            onCommit(result)
        } else if (changed) {
            onChange(start)
        }
    }
}

/**
 * Touch distances in pixels: how far a handle reaches, the outline margin, the knob's offset, and
 * the height of the area they are in with the gap kept to its edges.
 */
private class Reaches(
    val handle: Float,
    val margin: Float,
    val knob: Float,
    val height: Float,
    val edge: Float,
)

private fun grabAt(
    transform: Transform,
    frame: Size,
    source: Size,
    mode: OverlayMode,
    box: FrameBox,
    at: Offset,
    reaches: Reaches,
): Grab? {
    val corners = ClipGeometry.corners(transform, frame, source).map(box::view)
    if (mode == OverlayMode.Crop) {
        val index = corners.indices.minBy { (corners[it] - at).getDistance() }
        val near = (corners[index] - at).getDistance() <= reaches.handle
        return if (near) Grab.CropCorner(index) else null
    }
    val (top, up) = knobSide(corners, transform.rotation, reaches.knob, reaches.height)
    val knob = top + up * reaches.knob
    if ((knob - at).getDistance() <= reaches.handle) return Grab.Rotate
    val expanded = expand(corners, reaches.margin).within(reaches.height, reaches.edge)
    val index = expanded.indices.minBy { (expanded[it] - at).getDistance() }
    if ((expanded[index] - at).getDistance() <= reaches.handle) return Grab.Corner(index)
    return if (ClipGeometry.contains(transform, frame, source, box.frame(at))) {
        Grab.Picture
    } else {
        null
    }
}

/** Moves the crop edges at source corner [index] to [to], keeping some picture. */
private fun crop(transform: Transform, index: Int, to: Point): Transform {
    val u = to.x.coerceIn(0f, 1f)
    val v = to.y.coerceIn(0f, 1f)
    var result = transform
    if (index == 0 || index == 2) {
        result = result.copy(cropLeft = u.coerceAtMost(1 - result.cropRight - MIN_KEPT))
    } else {
        result = result.copy(cropRight = (1 - u).coerceAtMost(1 - result.cropLeft - MIN_KEPT))
    }
    if (index == 0 || index == 1) {
        result = result.copy(cropTop = v.coerceAtMost(1 - result.cropBottom - MIN_KEPT))
    } else {
        result = result.copy(cropBottom = (1 - v).coerceAtMost(1 - result.cropTop - MIN_KEPT))
    }
    return result
}

private fun angle(centre: Offset, point: Offset): Float =
    ClipGeometry.angle(Point(centre.x, centre.y), Point(point.x, point.y))

/** Snaps to the nearest quarter turn within a few degrees. */
private fun snapAngle(degrees: Float): Float {
    val quarter = (degrees / 90f).roundToInt() * 90f
    return if (abs(degrees - quarter) < ANGLE_SNAP) quarter else degrees
}

private const val MIN_SCALE = 0.05f
private const val MAX_SCALE = 20f
private const val MIN_KEPT = 0.05f
private const val ANGLE_SNAP = 3f
private val SNAP = 8.dp
