package tech.idct.clipra.feature.editor.panel

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.model.Curve

/**
 * How the value gets from one keyframe to the next, with its two handles. The nearer handle
 * follows the finger; the picture leaves room for a curve that goes past its ends.
 */
@Composable
internal fun CurveEditor(
    label: String,
    curve: Curve,
    enabled: Boolean,
    onCommit: (Curve) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ClipraTheme.colors
    var live by remember { mutableStateOf<Curve?>(null) }
    LaunchedEffect(curve) { live = null }
    val current by rememberUpdatedState(curve)
    val commit by rememberUpdatedState(onCommit)
    Canvas(
        modifier = modifier
            .clip(ClipraTheme.shapes.pad)
            .background(Color.Black.copy(alpha = 0.34f))
            .semantics { contentDescription = label }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val edge = EDGE.dp.toPx()
                    val whole = Size(size.width.toFloat(), size.height.toFloat())
                    val from = live ?: current
                    val box = CurveBox(from, whole, edge)
                    val first = (box.at(from.x1, from.y1) - down.position).getDistance() <=
                        (box.at(from.x2, from.y2) - down.position).getDistance()
                    down.consume()
                    var moved = from
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                            ?: break
                        val by = change.positionChange()
                        change.consume()
                        if (!change.pressed) break
                        val scale = CurveBox(moved, whole, edge)
                        moved = moved.handle(first, by.x / scale.width, -by.y / scale.height)
                        live = moved
                    }
                    if (moved != current) commit(moved)
                }
            }
            .testTag("curve"),
    ) {
        val shown = live ?: curve
        val box = CurveBox(shown, size, EDGE.dp.toPx())
        for (level in listOf(0f, 0.5f, 1f)) {
            drawLine(
                colors.textPrimary.copy(alpha = 0.1f),
                box.at(0f, level),
                box.at(1f, level),
                1.dp.toPx(),
            )
        }
        val start = box.at(0f, 0f)
        val end = box.at(1f, 1f)
        val one = box.at(shown.x1, shown.y1)
        val two = box.at(shown.x2, shown.y2)
        val ink = colors.textPrimary.copy(alpha = if (enabled) 1f else 0.35f)
        if (enabled) {
            drawLine(ink.copy(alpha = 0.5f), start, one, 1.5.dp.toPx())
            drawLine(ink.copy(alpha = 0.5f), end, two, 1.5.dp.toPx())
        }
        val path = Path().apply {
            moveTo(start.x, start.y)
            cubicTo(one.x, one.y, two.x, two.y, end.x, end.y)
        }
        val line = if (enabled) colors.accent else ink
        drawPath(path, line, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(ink, 5.dp.toPx(), start)
        drawCircle(ink, 5.dp.toPx(), end)
        if (enabled) {
            drawCircle(ink, 10.dp.toPx(), one)
            drawCircle(ink, 10.dp.toPx(), two)
        }
    }
}

/** A small drawing of [curve], for its name's button. */
internal fun DrawScope.drawCurveIcon(curve: Curve, color: Color) {
    val box = CurveBox(curve, size, 2.dp.toPx(), room = 0f)
    val path = Path()
    for (i in 0..ICON_STEPS) {
        val time = i / ICON_STEPS.toFloat()
        val at = box.at(time, curve.at(time))
        if (i == 0) path.moveTo(at.x, at.y) else path.lineTo(at.x, at.y)
    }
    drawPath(path, color, style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
}

/** Where a curve's points lie in [size]: from (0, 0) at the bottom left, handles included. */
private class CurveBox(curve: Curve, size: Size, private val edge: Float, room: Float = 0.08f) {
    private val low = minOf(0f, curve.y1, curve.y2) - room
    private val high = maxOf(1f, curve.y1, curve.y2) + room
    private val bottom = size.height - edge
    val width = size.width - 2 * edge
    val height = (size.height - 2 * edge) / (high - low)

    fun at(time: Float, value: Float) = Offset(edge + time * width, bottom - (value - low) * height)
}

private fun Curve.handle(first: Boolean, dx: Float, dy: Float): Curve {
    val values = -Curve.OVERSHOOT..1 + Curve.OVERSHOOT
    return if (first) {
        copy(x1 = (x1 + dx).coerceIn(0f, 1f), y1 = (y1 + dy).coerceIn(values))
    } else {
        copy(x2 = (x2 + dx).coerceIn(0f, 1f), y2 = (y2 + dy).coerceIn(values))
    }
}

private const val EDGE = 14
private const val ICON_STEPS = 16
