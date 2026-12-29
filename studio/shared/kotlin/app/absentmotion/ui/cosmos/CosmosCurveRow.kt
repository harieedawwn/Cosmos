package app.absentmotion.ui.cosmos

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.absentmotion.R
import app.absentmotion.model.Easing
import app.absentmotion.model.EasingCatalog
import app.absentmotion.model.handles
import app.absentmotion.model.reversed
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosSide
import app.absentmotion.ui.theme.CosmosType
import kotlin.math.abs
import kotlin.math.hypot

/**
 * The four curve shapes matching docs/ref/mock/mock.html line 53:
 * 0 = EaseInOut (S-curve), 1 = Elastic/Overshoot, 2 = EaseIn, 3 = EaseOut.
 */
internal val CosmosCurvePresets: List<Pair<Int, Easing>> = listOf(
    R.string.cosmos_curve_smooth to Easing("cubicBezier", listOf(0.42f, 0f, 0.58f, 1f)),
    R.string.cosmos_curve_bounce to Easing("elastic", listOf(0.25f, 1f, 0.5f, 1f)),
    R.string.cosmos_curve_in to Easing("cubicBezier", listOf(0.42f, 0f, 1f, 1f)),
    R.string.cosmos_curve_out to Easing("cubicBezier", listOf(0f, 0f, 0.58f, 1f)),
)

internal fun cosmosCurvePresetIndex(easing: Easing?): Int {
    if (easing == null || easing.isLinear) return -1
    val base = easing.copy(prefixes = emptyList())
    val exact = CosmosCurvePresets.indexOfFirst { (_, preset) -> EasingCatalog.matches(preset, base) }
    if (exact >= 0) return exact
    return when (base.type) {
        "elastic", "bounce" -> 1
        "cubicBezier" -> {
            val x1 = base.p.getOrNull(0) ?: 0f
            val x2 = base.p.getOrNull(2) ?: 1f
            when {
                x1 > 0.2f && x2 < 0.8f -> 0
                x1 > 0.2f -> 2
                x2 < 0.8f -> 3
                else -> -1
            }
        }
        else -> -1
    }
}

/**
 * Minimal 4-shape curve strip from mock.html.
 * Tapping an unselected curve applies it; tapping the chosen curve toggles its handles in the same slot.
 */
@Composable
internal fun CosmosCurveStrip(
    current: Easing?,
    enabled: Boolean,
    handlesOpen: Boolean,
    side: CosmosSide,
    onPick: (Int, Easing) -> Unit,
    onToggleHandles: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = Am.side(side)
    val chosen = if (enabled) cosmosCurvePresetIndex(current) else -1
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .height(36.dp)
            .alpha(if (enabled) 1f else 0.35f),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CosmosCurvePresets.forEachIndexed { idx, (labelRes, preset) ->
            val active = idx == chosen
            val label = stringResource(labelRes)
            val source = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clickable(source, null, enabled = enabled, role = Role.Button) {
                        if (active) onToggleHandles() else onPick(idx, preset)
                    }
                    .semantics {
                        contentDescription = label
                        selected = active || (active && handlesOpen)
                    }
                    .testTag("cosmos-curve-$idx"),
                contentAlignment = Alignment.Center,
            ) {
                CosmosCurveGlyph(
                    index = idx,
                    color = if (active) palette.text else palette.second,
                    strokeWidth = if (active) 2.dp else 1.6.dp,
                )
            }
        }
    }
}

@Composable
private fun CosmosCurveGlyph(index: Int, color: Color, strokeWidth: Dp) {
    Canvas(Modifier.fillMaxWidth().height(24.dp).padding(horizontal = 18.dp)) {
        val w = size.width
        val h = size.height
        val yLo = h * 0.85f
        val yHi = h * 0.15f
        val p = Path().apply {
            moveTo(0f, yLo)
            when (index) {
                // Smooth S-curve matching mock.html: M22 34 C39 34 44 12 61 12
                0 -> cubicTo(w * 0.44f, yLo, w * 0.56f, yHi, w, yHi)
                // Overshoot / Elastic matching mock.html: M103 34 C115 34 118 6 127 12 C133 15 137 13 143 12
                1 -> {
                    cubicTo(w * 0.30f, yLo, w * 0.38f, h * -0.10f, w * 0.60f, yHi)
                    cubicTo(w * 0.75f, h * 0.32f, w * 0.85f, h * 0.19f, w, yHi)
                }
                // Ease-in matching mock.html: M184 34 C208 34 218 28 224 12
                2 -> cubicTo(w * 0.60f, yLo, w * 0.85f, h * 0.62f, w, yHi)
                // Ease-out matching mock.html: M265 34 C271 17 281 12 304 12
                else -> cubicTo(w * 0.15f, h * 0.38f, w * 0.40f, yHi, w, yHi)
            }
        }
        drawPath(
            path = p,
            color = color,
            style = Stroke(strokeWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

private val HandleBoxShape = RoundedCornerShape(18.dp)

private fun sampleCurveSafely(easing: Easing, count: Int): FloatArray {
    val xs = FloatArray(count) { it / (count - 1f) }
    if (easing.isLinear) return xs
    if (easing.type == "cubicBezier") return FloatArray(count) { easing.at(xs[it]) }
    return try {
        app.absentmotion.engine.NativeEngine.ease(easing.toString(), xs)
    } catch (_: LinkageError) {
        FloatArray(count) { i ->
            val u = xs[i]
            when (easing.type) {
                "elastic" -> if (u <= 0f) 0f else if (u >= 1f) 1f else {
                    (1.0 + Math.pow(2.0, -10.0 * u) * kotlin.math.sin((u * 10.0 - 0.75) * (2.0 * Math.PI / 3.0))).toFloat()
                }
                else -> u
            }
        }
    }
}

/**
 * Inline easing curve handle editor shown in the exact same 148..158dp slot as [CosmosDotPad].
 * Keeps only the curve, two draggable handles, and quiet Linear/Reverse words — no noisy grid.
 */
@Composable
internal fun CosmosCurveHandlesEditor(
    easing: Easing,
    side: CosmosSide,
    onChange: (Easing) -> Unit,
    onCommit: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 148.dp,
) {
    val palette = Am.side(side)
    val latestEasing by rememberUpdatedState(easing)
    val latestOnChange by rememberUpdatedState(onChange)
    val latestOnCommit by rememberUpdatedState(onCommit)
    val samples = remember(easing) { sampleCurveSafely(easing, 65) }
    val handles = remember(easing) { easing.handles() }
    val reversed = easing.reversed()

    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .height(height)
            .clip(HandleBoxShape)
            .background(palette.padBg)
            .testTag("cosmos-curve-handles"),
    ) {
        Canvas(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 36.dp, vertical = 22.dp)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val hs = latestEasing.handles()
                        if (hs.isEmpty()) return@awaitEachGesture
                        val padW = size.width.toFloat().coerceAtLeast(1f)
                        val padH = size.height.toFloat().coerceAtLeast(1f)
                        fun gx(u: Float) = u * padW
                        fun gy(v: Float) = padH - v * padH
                        val grabbed = hs.indices.minByOrNull {
                            hypot(down.position.x - gx(hs[it].x), down.position.y - gy(hs[it].y))
                        } ?: return@awaitEachGesture
                        down.consume()
                        val startPos = Offset(hs[grabbed].x, hs[grabbed].y)
                        val damping = hs[grabbed].dampingFactor
                        val allowOver = hs[grabbed].allowOvershoot || hs[grabbed].y < 0f || hs[grabbed].y > 1f
                        drag(down.id) { change ->
                            change.consume()
                            val live = latestEasing.handles()
                            if (grabbed >= live.size) return@drag
                            val delta = (change.position - down.position) * damping
                            val u = (startPos.x + delta.x / padW).coerceIn(0f, 1f)
                            val rawV = startPos.y - delta.y / padH
                            val v = if (allowOver) rawV.coerceIn(-0.45f, 1.45f) else rawV.coerceIn(0f, 1f)
                            latestOnChange(live[grabbed].moved(u, v))
                        }
                        latestOnCommit()
                    }
                },
        ) {
            val w = size.width
            val h = size.height
            fun gx(u: Float) = u * w
            fun gy(v: Float) = h - v * h

            // Quiet baseline endpoints only — no grid clutter.
            val path = Path().apply {
                for (i in samples.indices) {
                    val px = gx(i / (samples.size - 1f))
                    val py = gy(samples[i].coerceIn(-0.5f, 1.5f))
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
            }
            for (handle in handles) {
                val fx = handle.fromX ?: continue
                val fy = handle.fromY ?: continue
                drawLine(
                    color = palette.second.copy(alpha = 0.7f),
                    start = Offset(gx(fx), gy(fy)),
                    end = Offset(gx(handle.x), gy(handle.y)),
                    strokeWidth = 1.4.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            drawPath(
                path = path,
                color = palette.accent,
                style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawCircle(palette.accent, 3.dp.toPx(), Offset(gx(0f), gy(0f)))
            drawCircle(palette.accent, 3.dp.toPx(), Offset(gx(1f), gy(1f)))
            for (handle in handles) {
                drawCircle(palette.text, 6.dp.toPx(), Offset(gx(handle.x), gy(handle.y)))
            }
        }

        // Minimal Linear and Reverse actions at top corners inside the handle box.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp).align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                stringResource(R.string.cosmos_curve_linear),
                color = if (easing.isLinear) palette.text else palette.second,
                style = CosmosType.Detail,
                modifier = Modifier
                    .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) {
                        onChange(Easing.Linear)
                        onCommit()
                    }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            )
            if (reversed != null) {
                Text(
                    stringResource(R.string.cosmos_curve_reverse),
                    color = palette.second,
                    style = CosmosType.Detail,
                    modifier = Modifier
                        .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) {
                            onChange(reversed)
                            onCommit()
                        }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }
        }
    }
}
