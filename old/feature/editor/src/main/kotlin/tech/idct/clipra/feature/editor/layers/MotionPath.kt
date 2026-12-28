package tech.idct.clipra.feature.editor.layers

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.engine.render.TextRenderer
import tech.idct.clipra.core.model.Cells
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.Format
import tech.idct.clipra.core.model.Size
import tech.idct.clipra.core.model.transformAt

/** The way the clip's middle goes between its keyframes, as dots over the preview. */
@Composable
internal fun MotionPath(clip: Clip, format: Format) {
    val points = remember(clip.transform) {
        val times = clip.transform.keyframes.map { it.timeUs }
        if (times.size < 2) return@remember emptyList()
        val from = times.min()
        val length = times.max() - from
        List(STEPS + 1) {
            val at = clip.transformAt(from + length * it / STEPS)
            Offset(at.x + 0.5f, at.y + 0.5f)
        }
    }
    if (points.isEmpty() || points.all { it == points[0] }) return
    val color = ClipraTheme.colors.textPrimary
    val frame = format.outputSize
    val cell = Cells.rect(format, clip.cell)
    Canvas(Modifier.fillMaxSize()) {
        val scale = minOf(size.width / frame.width, size.height / frame.height)
        val wide = frame.width * scale
        val high = frame.height * scale
        val corner = Offset((size.width - wide) / 2, (size.height - high) / 2)
        val gap = 6.dp.toPx()
        var last: Offset? = null
        for (point in points) {
            val x = cell?.let { it.left + point.x * it.width } ?: point.x
            val y = cell?.let { it.top + point.y * it.height } ?: point.y
            val at = corner + Offset(x * wide, y * high)
            val before = last
            if (before != null && (at - before).getDistance() < gap) continue
            drawCircle(color.copy(alpha = 0.8f), 1.5.dp.toPx(), at)
            last = at
        }
    }
}

/** The part of the whole frame that a text's words or a shape take up; null for a picture. */
@Composable
internal fun rememberDrawnPart(clip: Clip, frame: Size): Rect? {
    val context = LocalContext.current
    return remember(clip.text, clip.shape, frame) {
        clip.shape?.let { shape ->
            val drawn = shape.drawnIn(frame.width.toFloat(), frame.height.toFloat())
            val half = if (shape.stroke != null) drawn.strokeWidth / 2 else 0f
            return@remember Rect(
                (drawn.left - half) / frame.width,
                (drawn.top - half) / frame.height,
                (drawn.right + half) / frame.width,
                (drawn.bottom + half) / frame.height,
            )
        }
        clip.text?.let { TextRenderer.box(context, it, frame.width, frame.height) }
            ?.let { Rect(it.left, it.top, it.right, it.bottom) }
    }
}

private const val STEPS = 240
