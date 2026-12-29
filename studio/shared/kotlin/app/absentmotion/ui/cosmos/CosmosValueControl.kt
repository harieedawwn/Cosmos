package app.absentmotion.ui.cosmos

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.absentmotion.R
import app.absentmotion.ui.AppDialog
import app.absentmotion.ui.home.DialogPill
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosSide
import app.absentmotion.ui.theme.CosmosType
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * Gain curve constants ported directly from old/core/designsystem/.../feel/Feel.kt:
 * slow finger is fine, fast finger is coarse.
 */
data class CosmosPadFeel(
    val slowGain: Float = 0.15f,
    val midGain: Float = 1.0f,
    val fastGain: Float = 2.5f,
    val slowSpeed: Float = 40f,
    val midSpeed: Float = 400f,
    val fastSpeed: Float = 1200f,
    val smoothingMs: Float = 50f,
    val snapReleaseDp: Float = 6f,
) {
    /** Value units per dp of finger movement at [speed] dp/s. */
    fun gainAt(speed: Float): Float = when {
        speed <= slowSpeed -> slowGain
        speed < midSpeed -> smoothStep(slowGain, midGain, (speed - slowSpeed) / (midSpeed - slowSpeed))
        speed < fastSpeed -> smoothStep(midGain, fastGain, (speed - midSpeed) / (fastSpeed - midSpeed))
        else -> fastGain
    }
}

private fun smoothStep(from: Float, to: Float, t: Float): Float =
    from + (to - from) * t * t * (3f - 2f * t)

data class CosmosPadAxis(
    val range: ClosedFloatingPointRange<Float>,
    val default: Float,
    val unit: Float = 1f,
    val snaps: List<Float> = listOf(default),
    val step: Float = unit,
    val unitsPerTick: Float = unit * 2f,
) {
    fun rounded(value: Float): Float =
        ((value / step).roundToInt() * step).coerceIn(range.start, range.endInclusive)
}

/** Smoothed finger velocity tracker in dp/s that always begins at rest. */
class CosmosPadSpeed(private val feel: () -> CosmosPadFeel = { CosmosPadFeel() }) {
    private var speed = 0f

    fun reset() { speed = 0f }

    fun gain(dxDp: Float, dyDp: Float, elapsedMs: Long): Float {
        val f = feel()
        val elapsed = elapsedMs.coerceAtLeast(1L).toFloat()
        val now = hypot(dxDp, dyDp) / elapsed * 1000f
        speed += (now - speed) * (1f - exp(-elapsed / f.smoothingMs))
        return f.gainAt(speed)
    }
}

/** Relative drag accumulator with snap resistance (ported from PadDrag). */
class CosmosPadDrag(
    private val axis: CosmosPadAxis,
    start: Float,
    private val feel: () -> CosmosPadFeel = { CosmosPadFeel() },
) {
    var value: Float = start.coerceIn(axis.range.start, axis.range.endInclusive)
        private set

    private var pull: Float? = null

    /** Advances by [dp] at [gain]; returns true on the event that catches a snap point. */
    fun move(dp: Float, gain: Float): Boolean {
        var free = dp
        pull?.let { before ->
            val pulled = before + dp
            val over = abs(pulled) - feel().snapReleaseDp
            if (over < 0f) {
                pull = pulled
                return false
            }
            pull = null
            free = over * sign(pulled)
        }
        val from = value
        val to = (from + free * gain * axis.unit).coerceIn(axis.range.start, axis.range.endInclusive)
        value = to
        for (i in axis.snaps.indices) {
            val snap = axis.snaps[i]
            if ((from < snap && to >= snap) || (from > snap && to <= snap)) {
                value = snap
                pull = 0f
                return true
            }
        }
        return false
    }
}

private val NumberRegex = Regex("""-?\d*\.?\d+""")

internal fun parseCosmosNumber(typed: String): Float? =
    NumberRegex.find(typed.replace(',', '.').replace('\u2212', '-'))?.value?.toFloatOrNull()

/**
 * Shared Cosmos value block matching docs/ref/mock/mock.html:
 * - Centered 30sp tabular value (tap to type exact number, double tap to reset)
 * - Horizontal tick ruler (40dp high, 10dp spacing, fading edges, 2dp accent center mark)
 * - Gain-curve relative drag (slow finger fine, fast finger coarse) with light haptic ticks.
 */
@Composable
internal fun CosmosRulerControl(
    label: String,
    value: Float,
    axis: CosmosPadAxis,
    format: (Float) -> String,
    side: CosmosSide,
    hapticsEnabled: Boolean,
    onChange: (Float) -> Unit,
    onCommit: (Float) -> Unit,
    modifier: Modifier = Modifier,
    feel: CosmosPadFeel = CosmosPadFeel(),
) {
    val palette = Am.side(side)
    val tickColor = if (side == CosmosSide.Effect) Am.CosmosRulerTickEffect else Am.CosmosRulerTickEdit
    val haptics = LocalHapticFeedback.current
    var live by remember(axis) { mutableStateOf<Float?>(null) }
    var typing by remember { mutableStateOf(false) }

    val currentValue by rememberUpdatedState(value)
    val currentOnChange by rememberUpdatedState(onChange)
    val currentOnCommit by rememberUpdatedState(onCommit)
    val currentFeel by rememberUpdatedState(feel)
    val shown = axis.rounded(live ?: value)

    if (typing) {
        CosmosNumberEntryDialog(
            title = label,
            initial = format(shown).replace(Regex("[^0-9.,\\-\u2212]"), ""),
            side = side,
            onDismiss = { typing = false },
            onConfirm = { raw ->
                typing = false
                parseCosmosNumber(raw)?.let { parsed ->
                    val next = axis.rounded(parsed)
                    live = null
                    currentOnCommit(next)
                }
            },
        )
    }

    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        val numberSource = remember { MutableInteractionSource() }
        Text(
            text = format(shown),
            color = palette.text,
            style = CosmosType.Value,
            maxLines = 1,
            modifier = Modifier
                .clickable(numberSource, null, role = Role.Button) { typing = true }
                .padding(horizontal = 16.dp, vertical = 2.dp)
                .testTag("cosmos-ruler-value"),
        )
        Spacer(Modifier.height(10.dp))
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .padding(horizontal = 18.dp)
                .semantics {
                    contentDescription = label
                    stateDescription = format(shown)
                    progressBarRangeInfo = ProgressBarRangeInfo(shown, axis.range)
                    setProgress { wanted ->
                        val next = axis.rounded(wanted)
                        currentOnCommit(next)
                        true
                    }
                }
                .pointerInput(axis) {
                    detectTapGestures(onDoubleTap = {
                        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                        live = null
                        currentOnCommit(axis.default)
                    })
                }
                .pointerInput(axis) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val speed = CosmosPadSpeed { currentFeel }
                        val drag = CosmosPadDrag(axis, live ?: currentValue) { currentFeel }
                        var lastTime = down.uptimeMillis
                        var lastX = down.position.x
                        var moved = false
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                val dxPx = change.position.x - lastX
                                val dt = (change.uptimeMillis - lastTime).coerceAtLeast(1L)
                                lastX = change.position.x
                                lastTime = change.uptimeMillis
                                if (abs(dxPx) < 0.1f) continue
                                change.consume()
                                moved = true
                                val dxDp = dxPx / density
                                val gain = speed.gain(dxDp, 0f, dt)
                                if (drag.move(dxDp, gain) && hapticsEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                                }
                                val next = axis.rounded(drag.value)
                                live = next
                                currentOnChange(next)
                            }
                        } finally {
                            if (moved) {
                                val finalValue = axis.rounded(drag.value)
                                live = null
                                currentOnCommit(finalValue)
                            }
                        }
                    }
                }
                .testTag("cosmos-ruler"),
        ) {
            val midX = size.width / 2f
            val midY = size.height / 2f
            val gap = 10.dp.toPx()
            val worth = axis.unitsPerTick.coerceAtLeast(axis.step * 0.1f)
            val at = shown / worth
            val reach = midX / gap
            val first = maxOf(floor(at - reach - 1f), ceil(axis.range.start / worth - 0.001f)).toInt()
            val last = minOf(ceil(at + reach + 1f), floor(axis.range.endInclusive / worth + 0.001f)).toInt()
            val tickStroke = 1.1.dp.toPx()
            val edgeFadePx = 42.dp.toPx()
            for (tick in first..last) {
                val x = midX + (tick - at) * gap
                if (x <= 0f || x >= size.width) continue
                val distTicks = abs(x - midX) / gap
                if (distTicks < 0.65f) continue
                val major = Math.floorMod(tick, 5) == 0
                val tickH = (if (major) 18.dp else 8.dp).toPx()
                val centerFade = (0.72f - distTicks * 0.04f).coerceIn(0.08f, 0.72f)
                val edgeFade = (minOf(x, size.width - x) / edgeFadePx).coerceIn(0f, 1f)
                drawLine(
                    color = tickColor,
                    start = Offset(x, midY - tickH / 2f),
                    end = Offset(x, midY + tickH / 2f),
                    strokeWidth = tickStroke,
                    cap = StrokeCap.Round,
                    alpha = centerFade * edgeFade,
                )
            }
            // Crisp 2dp rounded accent line at center matching mock.html (32dp tall).
            val lineHalf = 16.dp.toPx()
            drawLine(
                color = palette.accent,
                start = Offset(midX, midY - lineHalf),
                end = Offset(midX, midY + lineHalf),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
internal fun CosmosNumberEntryDialog(
    title: String,
    initial: String,
    side: CosmosSide,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val palette = Am.side(side)
    var text by remember(initial) { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AppDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, color = palette.text, style = CosmosType.Section) },
        text = {
            Box(Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(16) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onConfirm(text) }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = palette.text,
                        unfocusedTextColor = palette.text,
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.second,
                        cursorColor = palette.accent,
                    ),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }
        },
        confirmButton = { DialogPill(stringResource(R.string.ok)) { onConfirm(text) } },
        dismissButton = { DialogPill(stringResource(R.string.cancel), primary = false, editor = true) { onDismiss() } },
        containerColor = palette.trayTint,
        titleContentColor = palette.text,
        textContentColor = palette.text,
    )
}
