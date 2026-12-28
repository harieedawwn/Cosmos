package tech.idct.clipra.feature.editor.frame

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.data.mine.Hold
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.feel.Feel
import tech.idct.clipra.core.designsystem.feel.rememberHaptics
import tech.idct.clipra.feature.editor.R
import tech.idct.clipra.feature.editor.mine.LocalMine

/**
 * Where the parts of the editor lie. Upright: the header, the preview, the transport and the
 * bench under each other. Sideways, where that would leave the tracks no room: the preview at the
 * left, the transport and the bench at the right. The user's line divides the preview from the
 * rest; only [FrameLine] moves it, never a panel or the keyboard.
 */
@Composable
internal fun EditorFrame(
    line: FrameLine,
    header: @Composable () -> Unit,
    preview: @Composable () -> Unit,
    transport: @Composable () -> Unit,
    bench: @Composable () -> Unit,
    onShare: (Hold, Float?) -> Unit,
    modifier: Modifier = Modifier,
    sideways: Boolean,
) {
    val hold = if (sideways) Hold.Sideways else Hold.Upright
    val share by rememberUpdatedState(LocalMine.current.shares[hold])
    val density = LocalDensity.current
    val under = WindowInsets.navigationBars.getBottom(density)
    val moves = Modifier.movesLine(line, sideways) { onShare(hold, it) }
    // One layout for both ways, so turning the phone keeps the preview's surface.
    Layout(
        contents = listOf(
            header,
            preview,
            { Box(if (sideways) Modifier else moves) { transport() } },
            bench,
            { LineGrip(sideways, if (sideways) moves else Modifier) },
        ),
        modifier = modifier,
    ) { (headers, previews, transports, benches, grips), constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val wide = Constraints(minWidth = width, maxWidth = width, maxHeight = height)
        val top = headers.map { it.measure(wide) }
        val from = top.maxOfOrNull { it.height } ?: 0
        val left = (height - from).coerceAtLeast(0)
        if (sideways) {
            val gap = GAP.dp.roundToPx()
            val part = line.place(
                (width - gap).coerceAtLeast(0),
                share,
                SIDEWAYS_SHARE,
                LEAST_WIDE.dp.toPx(),
                LEAST_BENCH_WIDE.dp.toPx(),
            )
            val rest = (width - gap - part).coerceAtLeast(0)
            val picture = previews.map { it.measure(Constraints.fixed(part, left)) }
            val controls = transports.map {
                it.measure(Constraints(minWidth = rest, maxWidth = rest, maxHeight = left))
            }
            val high = controls.maxOfOrNull { it.height } ?: 0
            val tracks = benches.map {
                it.measure(Constraints.fixed(rest, (left - high).coerceAtLeast(0)))
            }
            val band = 44.dp.roundToPx()
            val grip = grips.map { it.measure(Constraints.fixed(band, left)) }
            layout(width, height) {
                top.forEach { it.place(0, 0) }
                picture.forEach { it.place(0, from) }
                controls.forEach { it.place(part + gap, from) }
                tracks.forEach { it.place(part + gap, from + high) }
                // It reaches over the preview, not over the clips.
                grip.forEach { it.place(part + gap - band, from) }
            }
        } else {
            // As high with every panel, also one with a strip of its own for the transport.
            val row = TRANSPORT.dp.roundToPx()
            val room = (left - row).coerceAtLeast(1)
            // On a low phone the timeline starts with a little more, to show its usual tracks.
            val fits = 1 - (USUAL_BENCH_HIGH.dp.toPx() + under) / room
            val part = line.place(
                room,
                share,
                minOf(UPRIGHT_SHARE, fits),
                LEAST_HIGH.dp.toPx(),
                LEAST_BENCH_HIGH.dp.toPx() + under,
            )
            val picture = previews.map { it.measure(Constraints.fixed(width, part)) }
            val controls = transports.map { it.measure(wide) }
            val high = controls.maxOfOrNull { it.height } ?: 0
            val rest = (left - part - high).coerceAtLeast(0)
            val tracks = benches.map { it.measure(Constraints.fixed(width, rest)) }
            val grip = grips.map { it.measure(Constraints(maxWidth = width)) }
            layout(width, height) {
                top.forEach { it.place(0, 0) }
                picture.forEach { it.place(0, from) }
                controls.forEach { it.place(0, from + part) }
                tracks.forEach { it.place(0, from + part + high) }
                if (high > 0) {
                    grip.forEach { it.place((width - it.width) / 2, from + part) }
                }
            }
        }
    }
}

/** The mark that says the line can be moved; upright the whole transport moves it. */
@Composable
private fun LineGrip(sideways: Boolean, modifier: Modifier) {
    Box(modifier, contentAlignment = if (sideways) Alignment.CenterEnd else Alignment.TopCenter) {
        val long = 32.dp
        val thin = 4.dp
        Box(
            Modifier
                .size(if (sideways) 16.dp else long, if (sideways) long else thin),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(if (sideways) thin else long, if (sideways) long else thin)
                    .background(ClipraTheme.colors.textSecondary.copy(alpha = 0.6f), CircleShape),
            )
        }
    }
}

/** Where the thing that moves the line is right now. */
private class Here {
    var coordinates: LayoutCoordinates? = null

    /** The place [at] in it, along the way the line moves, in the window's root. */
    fun along(at: Offset, sideways: Boolean): Float {
        val root = coordinates?.takeIf { it.isAttached }?.localToRoot(at) ?: at
        return if (sideways) root.x else root.y
    }
}

private fun Modifier.movesLine(
    line: FrameLine,
    sideways: Boolean,
    onShare: (Float?) -> Unit,
): Modifier = composed {
    val haptics = rememberHaptics()
    val keep by rememberUpdatedState(onShare)
    val near = with(LocalDensity.current) { Feel.LINE_SNAP_DP.dp.toPx() }
    // The line goes with the finger, and so does this: places are taken in the window's root.
    val here = remember { Here() }
    val name = stringResource(R.string.editor_line)
    val larger = stringResource(R.string.editor_line_larger)
    val smaller = stringResource(R.string.editor_line_smaller)
    val back = stringResource(R.string.editor_line_back)
    val actions = remember(line, larger, smaller, back) {
        listOf(
            CustomAccessibilityAction(larger) { keep(line.step(true)).let { true } },
            CustomAccessibilityAction(smaller) { keep(line.step(false)).let { true } },
            CustomAccessibilityAction(back) { keep(null).let { true } },
        )
    }
    this
        .pointerInput(line) {
            detectTapGestures(
                onDoubleTap = {
                    haptics.tick()
                    keep(null)
                },
            )
        }
        .onPlaced { here.coordinates = it }
        .pointerInput(line, sideways) {
            var last = 0f
            val start = { at: Offset ->
                last = here.along(at, sideways)
                line.grab()
            }
            val move = { change: PointerInputChange, _: Float ->
                change.consume()
                val now = here.along(change.position, sideways)
                if (line.drag(now - last, near)) haptics.tick()
                last = now
            }
            val end = { keep(line.drop()) }
            if (sideways) {
                detectHorizontalDragGestures(start, end, end, move)
            } else {
                detectVerticalDragGestures(start, end, end, move)
            }
        }
        .semantics {
            contentDescription = name
            customActions = actions
        }
        .testTag("line")
}

/** The preview's share of what it divides with the timeline, until the user moves the line. */
private const val UPRIGHT_SHARE = 0.48f
private const val SIDEWAYS_SHARE = 0.4f

/** What the preview and the bench always keep, in dp: the ruler, the main track and the tools. */
private const val LEAST_HIGH = 64
private const val LEAST_BENCH_HIGH = 190
private const val USUAL_BENCH_HIGH = 252
private const val LEAST_WIDE = 96
private const val LEAST_BENCH_WIDE = 300

private const val TRANSPORT = 48
private const val GAP = 16
