package app.absentmotion.ui.cosmos

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosMotion
import app.absentmotion.ui.theme.CosmosSide
import app.absentmotion.ui.theme.CosmosType
import app.absentmotion.ui.theme.cosmosAnimationsEnabled
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val PadShape = RoundedCornerShape(18.dp)
private val PadDotRadius = 9.dp
private val PadEdgeClearX = 22.dp
private val PadEdgeClearY = 30.dp

/**
 * Cosmos 2D touch pad matching docs/DESIGN.md and docs/ref/mock/mock.html:
 * - Black at 60% (`palette.padBg`), radius 18dp.
 * - **Only the white dot. No trail, no grid, no cross lines.**
 * - Relative gain-curve drag (slow finger fine, fast finger coarse); updates value in the same frame.
 * - Returns to the middle when let go. Tap X/Y label to type; double-tap pad to reset.
 */
@Composable
internal fun CosmosDotPad(
    xLabel: String,
    yLabel: String,
    xValue: Float,
    yValue: Float,
    xAxis: CosmosPadAxis,
    yAxis: CosmosPadAxis,
    side: CosmosSide,
    hapticsEnabled: Boolean,
    onChange: (Float, Float) -> Unit,
    onCommit: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 158.dp,
    formatX: (Float) -> String = { "${it.roundToInt()}" },
    formatY: (Float) -> String = { "${it.roundToInt()}" },
    animate: Boolean = cosmosAnimationsEnabled(),
    feel: CosmosPadFeel = CosmosPadFeel(),
) {
    val palette = Am.side(side)
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val dotOffset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var livePair by remember(xAxis, yAxis) { mutableStateOf<Pair<Float, Float>?>(null) }
    var editingAxis by remember { mutableStateOf<Int?>(null) }

    val currentX by rememberUpdatedState(xValue)
    val currentY by rememberUpdatedState(yValue)
    val currentOnChange by rememberUpdatedState(onChange)
    val currentOnCommit by rememberUpdatedState(onCommit)
    val currentFeel by rememberUpdatedState(feel)
    val currentAnimate by rememberUpdatedState(animate)

    val shownX = xAxis.rounded(livePair?.first ?: xValue)
    val shownY = yAxis.rounded(livePair?.second ?: yValue)

    editingAxis?.let { which ->
        val axis = if (which == 0) xAxis else yAxis
        val label = if (which == 0) xLabel else yLabel
        val current = if (which == 0) shownX else shownY
        val format = if (which == 0) formatX else formatY
        CosmosNumberEntryDialog(
            title = label,
            initial = format(current).replace(Regex("[^0-9.,\\-\u2212]"), ""),
            side = side,
            onDismiss = { editingAxis = null },
            onConfirm = { raw ->
                editingAxis = null
                parseCosmosNumber(raw)?.let { parsed ->
                    val next = axis.rounded(parsed)
                    livePair = null
                    if (which == 0) currentOnCommit(next, currentY)
                    else currentOnCommit(currentX, next)
                }
            },
        )
    }

    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .height(height)
            .clip(PadShape)
            .background(palette.padBg)
            .semantics {
                contentDescription = "$xLabel, $yLabel"
                stateDescription = "$xLabel ${formatX(shownX)}, $yLabel ${formatY(shownY)}"
            }
            .pointerInput(xAxis, yAxis) {
                detectTapGestures(onDoubleTap = {
                    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                    livePair = null
                    currentOnCommit(xAxis.default, yAxis.default)
                })
            }
            .pointerInput(xAxis, yAxis) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val speed = CosmosPadSpeed { currentFeel }
                    val dragX = CosmosPadDrag(xAxis, livePair?.first ?: currentX) { currentFeel }
                    val dragY = CosmosPadDrag(yAxis, livePair?.second ?: currentY) { currentFeel }
                    var lastTime = down.uptimeMillis
                    var lastPos = down.position
                    var moved = false
                    var dotDx = 0f
                    var dotDy = 0f
                    val maxX = (size.width / 2f - PadEdgeClearX.toPx()).coerceAtLeast(16f)
                    val maxY = (size.height / 2f - PadEdgeClearY.toPx()).coerceAtLeast(16f)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val dxPx = change.position.x - lastPos.x
                            val dyPx = change.position.y - lastPos.y
                            val dt = (change.uptimeMillis - lastTime).coerceAtLeast(1L)
                            lastPos = change.position
                            lastTime = change.uptimeMillis
                            if (abs(dxPx) < 0.1f && abs(dyPx) < 0.1f) continue
                            change.consume()
                            moved = true
                            val dxDp = dxPx / density
                            val dyDp = dyPx / density
                            val gain = speed.gain(dxDp, dyDp, dt)
                            val snapX = dragX.move(dxDp, gain)
                            val snapY = dragY.move(dyDp, gain)
                            if ((snapX || snapY) && hapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                            }
                            dotDx = (dotDx + dxPx * 0.7f).coerceIn(-maxX, maxX)
                            dotDy = (dotDy + dyPx * 0.7f).coerceIn(-maxY, maxY)
                            scope.launch { dotOffset.snapTo(Offset(dotDx, dotDy)) }
                            val nx = xAxis.rounded(dragX.value)
                            val ny = yAxis.rounded(dragY.value)
                            livePair = nx to ny
                            currentOnChange(nx, ny)
                        }
                    } finally {
                        if (moved) {
                            val fx = xAxis.rounded(dragX.value)
                            val fy = yAxis.rounded(dragY.value)
                            livePair = null
                            currentOnCommit(fx, fy)
                        }
                        scope.launch {
                            if (currentAnimate) {
                                dotOffset.animateTo(Offset.Zero, CosmosMotion.silk(CosmosMotion.TrayCloseMs))
                            } else {
                                dotOffset.snapTo(Offset.Zero)
                            }
                        }
                    }
                }
            }
            .testTag("cosmos-dot-pad"),
    ) {
        // Only the white dot. No trail, no grid, no cross lines.
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f) + dotOffset.value
            drawCircle(
                color = palette.text,
                radius = PadDotRadius.toPx(),
                center = center,
            )
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PadAxisLabel(xLabel, formatX(shownX), side, "cosmos-dot-pad-x") { editingAxis = 0 }
            PadAxisLabel(yLabel, formatY(shownY), side, "cosmos-dot-pad-y") { editingAxis = 1 }
        }
    }
}

@Composable
private fun PadAxisLabel(
    axis: String,
    value: String,
    side: CosmosSide,
    tag: String,
    onClick: () -> Unit,
) {
    val palette = Am.side(side)
    val source = remember { MutableInteractionSource() }
    Row(
        Modifier
            .clickable(source, null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 2.dp)
            .testTag(tag),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(axis, color = palette.second, style = CosmosType.Caption, maxLines = 1)
        Text(
            value,
            color = palette.text,
            style = CosmosType.Caption.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
            maxLines = 1,
        )
    }
}
