package tech.idct.clipra.core.designsystem.pad

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.feel.Feel
import tech.idct.clipra.core.designsystem.feel.rememberHaptics

/**
 * The precision pad for two values at once, such as a position. It feels as [PrecisionPad] does;
 * the dot shows where the pair lies in its ranges. [text] says the pair for TalkBack.
 */
@Composable
fun PrecisionPad2(
    label: String,
    value: Offset,
    x: PadAxis,
    y: PadAxis,
    text: (Offset) -> String,
    onCommit: (Offset) -> Unit,
    modifier: Modifier = Modifier,
    onChange: (Offset) -> Unit = {},
    /** The way the pair takes over time, as pairs; drawn under the dot. */
    trail: List<Offset> = emptyList(),
) {
    val colors = ClipraTheme.colors
    val haptics = rememberHaptics()
    var live by remember { mutableStateOf<Offset?>(null) }
    val current by rememberUpdatedState(value)
    val commit by rememberUpdatedState(onCommit)
    val change by rememberUpdatedState(onChange)
    LaunchedEffect(value) { live = null }
    val touch = remember(x, y) {
        object : PadTouch {
            private val speed = PadSpeed { Feel.pad }
            private var across: PadDrag? = null
            private var down: PadDrag? = null

            override fun start() {
                speed.reset()
                across = PadDrag(x, current.x) { Feel.pad }
                down = PadDrag(y, current.y) { Feel.pad }
            }

            override fun move(dx: Float, dy: Float, ms: Long) {
                val across = across ?: return
                val down = down ?: return
                val gain = speed.gain(dx, dy, ms)
                // Both axes move, whichever of them catches.
                val caughtX = across.move(dx, gain)
                val caughtY = down.move(dy, gain)
                if (caughtX || caughtY) haptics.tick()
                live = Offset(across.value, down.value)
                change(rounded(Offset(across.value, down.value)))
            }

            override fun end() {
                live?.let(::rounded)?.takeIf { it != rounded(current) }?.let(commit)
            }

            override fun doubleTap() {
                haptics.tick()
                Offset(x.default, y.default).takeIf { it != rounded(current) }?.let(commit)
            }

            private fun rounded(at: Offset) = Offset(x.rounded(at.x), y.rounded(at.y))
        }
    }
    Canvas(
        modifier = modifier
            .clip(ClipraTheme.shapes.pad)
            .background(Color.Black.copy(alpha = PAD_SHADE))
            .semantics {
                contentDescription = label
                stateDescription = text(live ?: value)
            }
            .padGestures(x to y) { touch }
            .testTag("pad2"),
    ) {
        val line = colors.textPrimary.copy(alpha = 0.07f)
        val gap = 20.dp.toPx()
        var at = center.x % gap
        while (at < size.width) {
            drawLine(line, Offset(at, 0f), Offset(at, size.height), 1.dp.toPx())
            at += gap
        }
        at = center.y % gap
        while (at < size.height) {
            drawLine(line, Offset(0f, at), Offset(size.width, at), 1.dp.toPx())
            at += gap
        }
        val shown = live ?: current
        val edge = 16.dp.toPx()
        val place = { pair: Offset ->
            Offset(
                edge + x.fraction(pair.x) * (size.width - 2 * edge),
                edge + y.fraction(pair.y) * (size.height - 2 * edge),
            )
        }
        for (i in 1 until trail.size) {
            drawLine(
                colors.accent,
                place(trail[i - 1]),
                place(trail[i]),
                3.dp.toPx(),
                StrokeCap.Round,
            )
        }
        val dot = place(shown)
        drawCircle(colors.accent.copy(alpha = 0.35f), 24.dp.toPx(), dot)
        drawCircle(colors.textPrimary, 10.dp.toPx(), dot)
    }
}

private fun PadAxis.fraction(value: Float): Float =
    ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
