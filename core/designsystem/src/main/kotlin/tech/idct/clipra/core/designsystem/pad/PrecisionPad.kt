package tech.idct.clipra.core.designsystem.pad

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.feel.Feel
import tech.idct.clipra.core.designsystem.feel.rememberHaptics
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * The precision pad for one value (docs/spec/product.md): slide anywhere on it, slowly for a fine
 * change and fast for a coarse one, and the ruler runs under the line. [onChange] follows the
 * finger; [onCommit] comes once per drag, double tap or typed number, for one undo step. The
 * number above opens the keyboard. [text] writes a value, [read] understands what was typed.
 */
@Composable
fun PrecisionPad(
    label: String,
    value: Float,
    axis: PadAxis,
    text: (Float) -> String,
    onCommit: (Float) -> Unit,
    modifier: Modifier = Modifier,
    read: (String) -> Float? = ::readNumber,
    onChange: (Float) -> Unit = {},
    /** False where the number is shown somewhere else; the scale then lies in the middle. */
    number: Boolean = true,
) {
    val colors = ClipraTheme.colors
    val haptics = rememberHaptics()
    // What the finger has made of the value, until the edit it asked for has come back as [value].
    var live by remember { mutableStateOf<Float?>(null) }
    var resting by remember { mutableStateOf(true) }
    val current by rememberUpdatedState(value)
    val commit by rememberUpdatedState(onCommit)
    val change by rememberUpdatedState(onChange)
    LaunchedEffect(value) { if (resting) live = null }
    LaunchedEffect(resting, live) {
        if (resting && live != null) {
            // An edit that was refused leaves the value as it was.
            delay(REFUSED_AFTER_MS)
            live = null
        }
    }
    val set = { wanted: Float ->
        val rounded = axis.rounded(wanted)
        if (rounded != axis.rounded(current)) {
            live = rounded
            commit(rounded)
        }
    }
    val touch = remember(axis) {
        object : PadTouch {
            private val speed = PadSpeed { Feel.pad }
            private var drag: PadDrag? = null

            override fun start() {
                speed.reset()
                drag = PadDrag(axis, live ?: current) { Feel.pad }
                resting = false
            }

            override fun move(dx: Float, dy: Float, ms: Long) {
                val drag = drag ?: return
                if (drag.move(dx, speed.gain(dx, 0f, ms))) haptics.tick()
                live = drag.value
                change(axis.rounded(drag.value))
            }

            override fun end() {
                drag?.let { set(it.value) }
                drag = null
                resting = true
            }

            override fun doubleTap() {
                haptics.tick()
                set(axis.default)
            }
        }
    }
    Box(
        modifier = modifier
            .clip(ClipraTheme.shapes.pad)
            .background(Color.Black.copy(alpha = PAD_SHADE))
            .heightIn(min = 96.dp, max = 150.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .semantics {
                    contentDescription = label
                    stateDescription = text(axis.rounded(live ?: value))
                    progressBarRangeInfo = ProgressBarRangeInfo(live ?: value, axis.range)
                    setProgress { wanted ->
                        set(wanted)
                        true
                    }
                }
                .padGestures(axis) { touch }
                .testTag("pad"),
        ) {
            val low = size.height < LOW_DP * density
            val middle =
                if (number && !low) Offset(center.x, scaleY(size.height, density)) else center
            // In a low pad the number stands beside the marks.
            clipRect(left = if (number && low) NUMBER_ROOM_DP * density else 0f) {
                ruler(live ?: current, axis, colors.textPrimary, middle)
            }
            val half = minOf(size.height - middle.y - 4.dp.toPx(), 42.dp.toPx())
            drawLine(
                color = colors.accent,
                start = middle.copy(y = middle.y - half),
                end = middle.copy(y = middle.y + half),
                strokeWidth = 4.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        if (number) {
            PadNumber(
                label = label,
                text = text(axis.rounded(live ?: value)),
                onTyped = { typed -> read(typed)?.let(set) },
                modifier = Modifier.layout { measurable, constraints ->
                    val number = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                    if (constraints.maxHeight < LOW_DP * density) {
                        return@layout layout(constraints.maxWidth, constraints.maxHeight) {
                            val room = (NUMBER_ROOM_DP * density).roundToInt()
                            number.place(
                                ((room - number.width) / 2).coerceAtLeast(0),
                                (constraints.maxHeight - number.height) / 2,
                            )
                        }
                    }
                    layout(constraints.maxWidth, number.height) {
                        val over = scaleY(constraints.maxHeight.toFloat(), density) -
                            NUMBER_OVER_DP * density
                        val top = (over.roundToInt() - number.height / 2).coerceAtLeast(0)
                        number.place((constraints.maxWidth - number.width) / 2, top)
                    }
                },
            )
        }
    }
}

/** Where the scale lies in a pad [height] pixels high: a little below the middle. */
private fun scaleY(height: Float, density: Float): Float =
    maxOf(height * 0.59f, minOf(104 * density, height - 46 * density))

/** The marks of the ruler with [value] in the middle, fading towards both ends. */
private fun DrawScope.ruler(value: Float, axis: PadAxis, color: Color, middle: Offset) {
    val gap = TICK_GAP_DP.dp.toPx()
    val worth = axis.unit * UNITS_PER_TICK
    val at = value / worth
    val reach = center.x / gap
    val first = maxOf(ceil(at - reach), ceil(axis.range.start / worth - ROUNDING)).toInt()
    val last = minOf(floor(at + reach), floor(axis.range.endInclusive / worth + ROUNDING)).toInt()
    for (tick in first..last) {
        val x = center.x + (tick - at) * gap
        val long = tick % TICKS_PER_LONG == 0
        val half = (if (long) 21.dp else 12.dp).toPx()
        val fade = 1 - abs(x - center.x) / center.x
        val edge = (minOf(x, size.width - x) / density - EDGE_DP) / EDGE_FADE_DP
        val alpha = (if (long) 0.75f else 0.34f) * (0.15f + 0.85f * fade.coerceIn(0f, 1f)) *
            edge.coerceIn(0f, 1f)
        drawLine(
            color = color,
            start = Offset(x, middle.y - half),
            end = Offset(x, middle.y + half),
            strokeWidth = 1.5.dp.toPx(),
            cap = StrokeCap.Round,
            alpha = alpha,
        )
    }
}

/** "1,5", "1.5×" or "+18 %" as a number; null when there is none in it. */
fun readNumber(typed: String): Float? =
    NUMBER.find(typed.replace(',', '.').replace('\u2212', '-'))?.value?.toFloatOrNull()

private val NUMBER = Regex("""-?\d*\.?\d+""")

internal const val PAD_SHADE = 0.34f

/** A pad lower than this has no room for the number over the marks. */
private const val LOW_DP = 116
private const val NUMBER_ROOM_DP = 84

/** From the middle of the scale up to the middle of the number. */
private const val NUMBER_OVER_DP = 88

/** The marks end this far inside the pad, and fade out over the next few. */
private const val EDGE_DP = 10f
private const val EDGE_FADE_DP = 40f
private const val TICK_GAP_DP = 8f
private const val UNITS_PER_TICK = 2
private const val TICKS_PER_LONG = 5
private const val ROUNDING = 0.001f
private const val REFUSED_AFTER_MS = 600L
