package tech.idct.clipra.feature.editor.layers

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.model.CellRect
import tech.idct.clipra.core.model.Cells
import tech.idct.clipra.core.model.ClipGeometry
import tech.idct.clipra.core.model.Point
import tech.idct.clipra.core.model.Size
import tech.idct.clipra.core.model.Transform
import kotlin.math.roundToInt

/** What dragging on the preview changes. */
enum class OverlayMode { Transform, Crop }

/**
 * The selected clip's frame on the preview (Layers board, #19): a dashed outline with corner
 * handles that scale it and a handle above that turns it. Dragging the picture moves it, and two
 * fingers pinch and turn it. In [OverlayMode.Crop] the corners trim the picture instead.
 *
 * The overlay fills the whole preview area, so handles beyond the frame can still be reached;
 * the frame sits centred in it at its ratio. [frame] is the output size and [source] the clip's
 * picture size. [onChange] reports each step of a gesture, so the preview can follow it,
 * and [onCommit] the end of it, as one edit. [chip] (blend mode and opacity) shows under the clip.
 * A clip in a mosaic [cell] (#17) is laid out in it, as the compositor draws it.
 */
@Composable
fun TransformOverlay(
    transform: Transform,
    frame: Size,
    source: Size,
    onChange: (Transform) -> Unit,
    onCommit: (Transform) -> Unit,
    modifier: Modifier = Modifier,
    mode: OverlayMode = OverlayMode.Transform,
    chip: String? = null,
    cell: CellRect? = null,
    /** The part of the picture that shows something, in fractions; the handles go round it. */
    content: Rect? = null,
) {
    // The geometry works in the cell; the box puts the cell where it is in the frame.
    val area = Cells.size(frame, cell)
    val current by rememberUpdatedState(transform)
    val change by rememberUpdatedState(onChange)
    val commit by rememberUpdatedState(onCommit)
    Layout(
        content = {
            Handles(transform.around(content), frame, cell, source, mode)
            if (chip != null) Chip(chip)
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("transform-overlay")
            .pointerInput(frame, cell, source, mode, content) {
                transformGestures(
                    frame = frame,
                    cell = cell,
                    source = source,
                    mode = mode,
                    content = content,
                    current = { current },
                    onChange = { change(it) },
                    onCommit = { commit(it) },
                )
            },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val handles = measurables[0].measure(constraints)
        val chipPlaceable = measurables.getOrNull(1)
            ?.measure(constraints.copy(minWidth = 0, minHeight = 0))
        layout(width, height) {
            handles.place(0, 0)
            if (chipPlaceable != null) {
                // Centred under the clip's lowest corner, kept on the preview.
                val box = FrameBox.of(width.toFloat(), height.toFloat(), frame, cell)
                val corners = ClipGeometry.corners(transform, area, source).map(box::view)
                val bottom = corners.maxOf { it.y }
                val centre = corners.sumOf { it.x.toDouble() }.toFloat() / 4
                val gap = 12.dp.roundToPx()
                val x = (centre - chipPlaceable.width / 2f).roundToInt()
                    .coerceIn(0, maxOf(0, width - chipPlaceable.width))
                val y = (bottom.roundToInt() + gap)
                    .coerceIn(0, maxOf(0, height - chipPlaceable.height))
                chipPlaceable.place(x, y)
            }
        }
    }
}

@Composable
private fun Handles(
    transform: Transform,
    frame: Size,
    cell: CellRect?,
    source: Size,
    mode: OverlayMode,
) {
    val colors = ClipraTheme.colors
    val rotateIcon = rememberVectorPainter(ImageVector.vectorResource(ClipraIcons.Reset))
    val area = Cells.size(frame, cell)
    Canvas(modifier = Modifier.fillMaxSize()) {
        val box = FrameBox.of(size.width, size.height, frame, cell)
        fun view(point: Point) = box.view(point)
        val corners = ClipGeometry.corners(transform, area, source).map(::view)
        if (mode == OverlayMode.Crop) {
            val whole = ClipGeometry.uncroppedCorners(transform, area, source).map(::view)
            drawPolygon(whole, colors.textTertiary, dashed = true)
            drawPolygon(corners, colors.accent, dashed = false)
            corners.forEach {
                drawHandle(it, transform.rotation, colors.textPrimary, colors.accent)
            }
            return@Canvas
        }
        val expanded = expand(corners, 4.dp.toPx()).within(size.height, EDGE.toPx())
        drawPolygon(expanded, colors.textPrimary, dashed = false)
        expanded.forEach { drawCircle(colors.textPrimary, 5.dp.toPx(), it) }

        val (top, up) = knobSide(corners, transform.rotation, KNOB_DISTANCE.toPx(), size.height)
        drawLine(
            color = colors.textPrimary,
            start = top + up * 6.dp.toPx(),
            end = top + up * 24.dp.toPx(),
            strokeWidth = 1.5.dp.toPx(),
        )
        val knob = top + up * KNOB_DISTANCE.toPx()
        drawCircle(colors.textPrimary, 9.dp.toPx(), knob)
        val icon = 12.dp.toPx()
        translate(knob.x - icon / 2, knob.y - icon / 2) {
            with(rotateIcon) {
                draw(
                    androidx.compose.ui.geometry.Size(icon, icon),
                    colorFilter = ColorFilter.tint(colors.background),
                )
            }
        }
    }
}

@Composable
private fun Chip(text: String) {
    val colors = ClipraTheme.colors
    Text(
        text = text,
        style = ClipraTheme.typography.meta,
        color = colors.accent,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(colors.background.copy(alpha = 0.85f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .testTag("blend-chip"),
    )
}

/** The polygon through [corners] (source top-left, top-right, bottom-left, bottom-right). */
private fun DrawScope.drawPolygon(
    corners: List<Offset>,
    color: androidx.compose.ui.graphics.Color,
    dashed: Boolean,
) {
    val path = Path().apply {
        moveTo(corners[0].x, corners[0].y)
        lineTo(corners[1].x, corners[1].y)
        lineTo(corners[3].x, corners[3].y)
        lineTo(corners[2].x, corners[2].y)
        close()
    }
    val effect = if (dashed) {
        PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
    } else {
        null
    }
    drawPath(path, color, style = Stroke(width = 1.5.dp.toPx(), pathEffect = effect))
}

/** A 10 dp corner handle, turned with the clip. */
private fun DrawScope.drawHandle(
    at: Offset,
    rotation: Float,
    fill: androidx.compose.ui.graphics.Color,
    border: androidx.compose.ui.graphics.Color,
) {
    val half = 5.dp.toPx()
    val radius = CornerRadius(3.dp.toPx())
    rotate(rotation, pivot = at) {
        val topLeft = Offset(at.x - half, at.y - half)
        val size = androidx.compose.ui.geometry.Size(half * 2, half * 2)
        drawRoundRect(fill, topLeft, size, radius)
        drawRoundRect(border, topLeft, size, radius, style = Stroke(1.5.dp.toPx()))
    }
}
