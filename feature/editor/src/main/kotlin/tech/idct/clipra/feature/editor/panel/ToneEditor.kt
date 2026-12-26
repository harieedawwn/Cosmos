package tech.idct.clipra.feature.editor.panel

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.model.ToneCurve
import tech.idct.clipra.feature.editor.R

/**
 * The tone curve: dark parts at the left, bright ones at the right. The point nearest to the
 * finger goes up and down with it; a double tap makes the line straight again.
 */
@Composable
internal fun ToneEditor(
    tone: List<Float>?,
    onLive: (List<Float>) -> Unit,
    onCommit: (List<Float>?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ClipraTheme.colors
    var moving by remember { mutableStateOf<List<Float>?>(null) }
    LaunchedEffect(tone) { moving = null }
    val current by rememberUpdatedState(tone ?: ToneCurve.Flat)
    val live by rememberUpdatedState(onLive)
    val commit by rememberUpdatedState(onCommit)
    val label = stringResource(R.string.editor_color_curves)
    val up = stringResource(R.string.editor_curve_up)
    val down = stringResource(R.string.editor_curve_down)
    val names = List(ToneCurve.POINTS) { stringResource(R.string.editor_tone_point, it + 1) }
    Canvas(
        modifier = modifier
            .clip(ClipraTheme.shapes.pad)
            .background(Color.Black.copy(alpha = 0.34f))
            .semantics {
                contentDescription = label
                customActions = names.flatMapIndexed { i, name ->
                    listOf(up to STEP, down to -STEP).map { (way, by) ->
                        CustomAccessibilityAction("$name: $way") {
                            commit(current.moved(i, by))
                            true
                        }
                    }
                }
            }
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { commit(null) }) }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val first = awaitFirstDown(requireUnconsumed = false)
                    val edge = EDGE.dp.toPx()
                    val gap = (size.width - 2 * edge) / (ToneCurve.POINTS - 1)
                    val point = ((first.position.x - edge) / gap + 0.5f).toInt()
                        .coerceIn(0, ToneCurve.POINTS - 1)
                    var next = moving ?: current
                    val from = next
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == first.id }
                            ?: break
                        if (!change.pressed) break
                        val by = -change.positionChange().y / (size.height - 2 * edge)
                        if (by == 0f) continue
                        change.consume()
                        next = next.moved(point, by)
                        moving = next
                        live(next)
                    }
                    if (next != from) commit(next)
                }
            }
            .testTag("tone"),
    ) {
        val shown = moving ?: tone ?: ToneCurve.Flat
        val edge = EDGE.dp.toPx()
        val wide = size.width - 2 * edge
        val high = size.height - 2 * edge
        val at = { x: Float, y: Float -> Offset(edge + x * wide, size.height - edge - y * high) }
        val faint = colors.textPrimary.copy(alpha = 0.1f)
        for (i in 0 until ToneCurve.POINTS) {
            val part = i / (ToneCurve.POINTS - 1f)
            drawLine(faint, at(part, 0f), at(part, 1f), 1.dp.toPx())
            drawLine(faint, at(0f, part), at(1f, part), 1.dp.toPx())
        }
        val path = Path()
        for (i in 0..LINE) {
            val x = i / LINE.toFloat()
            val point = at(x, ToneCurve.at(shown, x))
            if (i == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
        }
        drawPath(path, colors.accent, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        shown.forEachIndexed { i, y ->
            drawCircle(colors.textPrimary, 8.dp.toPx(), at(i / (ToneCurve.POINTS - 1f), y))
        }
    }
}

private fun List<Float>.moved(point: Int, by: Float): List<Float> =
    mapIndexed { i, y -> if (i == point) (y + by).coerceIn(0f, 1f) else y }

private const val EDGE = 14
private const val LINE = 60
private const val STEP = 0.05f
