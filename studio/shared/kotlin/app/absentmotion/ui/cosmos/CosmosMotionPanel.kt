package app.absentmotion.ui.cosmos

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.absentmotion.R
import app.absentmotion.editor.EditorState
import app.absentmotion.editor.KeyTarget
import app.absentmotion.editor.toggleKeyframe
import app.absentmotion.model.Easing
import app.absentmotion.model.Layer
import app.absentmotion.model.PropRef
import app.absentmotion.model.formatFloats
import app.absentmotion.model.formatNumber
import app.absentmotion.ui.editor.TransformTargets
import app.absentmotion.ui.editor.panels.HANDLE_KEY
import app.absentmotion.ui.theme.CosmosSide
import kotlin.math.roundToInt

private enum class MotionTab { Position, Turn, Size, Opacity }

private val PositionXAxis = CosmosPadAxis(range = -5000f..5000f, default = 540f, unit = 1f, snaps = listOf(540f), step = 1f, unitsPerTick = 20f)
private val PositionYAxis = CosmosPadAxis(range = -5000f..5000f, default = 960f, unit = 1f, snaps = listOf(960f), step = 1f, unitsPerTick = 20f)
private val RotationAxis = CosmosPadAxis(range = -1080f..1080f, default = 0f, unit = 0.5f, snaps = listOf(0f, 90f, 180f, -90f, -180f), step = 0.5f, unitsPerTick = 2f)
private val ScaleAxis = CosmosPadAxis(range = 0f..500f, default = 100f, unit = 1f, snaps = listOf(50f, 100f, 150f, 200f), step = 1f, unitsPerTick = 5f)
private val OpacityAxis = CosmosPadAxis(range = 0f..100f, default = 100f, unit = 1f, snaps = listOf(0f, 50f, 100f), step = 1f, unitsPerTick = 5f)

internal fun cosmosKeyframesOf(state: EditorState, layer: Layer, target: KeyTarget): ValuePanelKeyframes {
    val keys = layer.keyframes(target.ref)
    val frame = state.frame
    val prevFrame = keys.map { state.scene.frameAt(layer.timeOf(it.t)) }.filter { it < frame }.maxOrNull()
    val nextFrame = keys.map { state.scene.frameAt(layer.timeOf(it.t)) }.filter { it > frame }.minOrNull()
    return ValuePanelKeyframes(
        onKeyframe = layer.onKeyframe(target.ref),
        count = keys.size,
        canPrev = prevFrame != null,
        canNext = nextFrame != null,
        onToggle = {
            state.keyTarget = target
            state.toggleKeyframe()
        },
        onPrev = {
            state.playing = false
            prevFrame?.let { state.frame = it }
        },
        onNext = {
            state.playing = false
            nextFrame?.let { state.frame = it }
        },
    )
}

internal fun applyCurveSelection(state: EditorState, layer: Layer, target: KeyTarget, easing: Easing) {
    state.keyTarget = target
    if (layer.easing(target.ref) == null) {
        val middle = layer.nearestStretchMiddle(target.ref) ?: return
        state.frame = state.scene.frameAt(layer.timeOf(middle))
    }
    state.editSelected { it.withEasing(target.ref, easing) }
}

/**
 * Cosmos Motion panel inside [ValuePanel] (P24, matching docs/ref/ui-3-lua-hai-mat.png panel 4):
 * tabs `Vị trí`, `Xoay`, `Cỡ`, `Mờ`, diamond + `< / >` keyframe jump right,
 * dot-only pad (position), gain-curve ruler (turn, size, opacity), 4 curve shapes below
 * (tap chosen curve to edit handles in the same slot), fixed check footer.
 */
@Composable
internal fun CosmosMotionPanel(
    state: EditorState,
    side: CosmosSide = CosmosSide.Effect,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layer = state.selected ?: return
    val initialTab = remember {
        when (state.transformTab) {
            1 -> MotionTab.Turn
            2 -> MotionTab.Size
            else -> MotionTab.Position
        }
    }
    var tab by remember(layer.id) { mutableStateOf(initialTab) }
    var curveHandlesOpen by remember(layer.id, tab) { mutableStateOf(false) }
    var sizeMode by remember(layer.id) { mutableIntStateOf(0) } // 0 = Both (locked), 1 = Width, 2 = Height

    val target = when (tab) {
        MotionTab.Position -> TransformTargets[0]
        MotionTab.Turn -> TransformTargets[1]
        MotionTab.Size -> TransformTargets[2]
        MotionTab.Opacity -> KeyTarget(PropRef.Opacity, "1.000000")
    }
    SideEffect {
        state.keyTarget = target
        when (tab) {
            MotionTab.Position -> state.transformTab = 0
            MotionTab.Turn -> state.transformTab = 1
            MotionTab.Size -> state.transformTab = 2
            MotionTab.Opacity -> Unit
        }
    }

    val kf = cosmosKeyframesOf(state, layer, target)
    val curvesEnabled = kf.count >= 2
    val activeEasing = layer.easing(target.ref) ?: Easing.Linear
    val cx = state.scene.width / 2f
    val cy = state.scene.height / 2f
    val xAxis = remember(cx) { PositionXAxis.copy(default = cx, snaps = listOf(cx)) }
    val yAxis = remember(cy) { PositionYAxis.copy(default = cy, snaps = listOf(cy)) }

    ValuePanel(
        tabs = listOf(
            stringResource(R.string.cosmos_motion_pos),
            stringResource(R.string.cosmos_motion_rot),
            stringResource(R.string.cosmos_motion_size),
            stringResource(R.string.cosmos_motion_opacity),
        ),
        selectedIndex = tab.ordinal,
        side = side,
        onSelectTab = {
            curveHandlesOpen = false
            tab = MotionTab.entries[it]
        },
        onDone = onDone,
        keyframes = kf,
        bottomStrip = {
            CosmosCurveStrip(
                current = if (curvesEnabled) layer.easing(target.ref) else null,
                enabled = curvesEnabled,
                handlesOpen = curveHandlesOpen,
                side = side,
                onPick = { _, preset -> applyCurveSelection(state, layer, target, preset) },
                onToggleHandles = { if (curvesEnabled) curveHandlesOpen = !curveHandlesOpen },
            )
        },
        modifier = modifier,
    ) {
        if (curveHandlesOpen && curvesEnabled) {
            CosmosCurveHandlesEditor(
                easing = activeEasing,
                side = side,
                onChange = { next ->
                    state.editSelected(HANDLE_KEY) { it.withEasing(target.ref, next) }
                },
                onCommit = { state.endGesture() },
                height = 148.dp,
            )
        } else {
            when (tab) {
                MotionTab.Position -> {
                    val loc = layer.location
                    CosmosDotPad(
                        xLabel = "X",
                        yLabel = "Y",
                        xValue = loc[0],
                        yValue = loc[1],
                        xAxis = xAxis,
                        yAxis = yAxis,
                        side = side,
                        hapticsEnabled = state.settings.vibration,
                        height = 148.dp,
                        onChange = { nx, ny ->
                            state.editSelected("cosmos-move") {
                                it.withTransform("location", nx, ny, it.location[2])
                            }
                        },
                        onCommit = { nx, ny ->
                            state.editSelected("cosmos-move") {
                                it.withTransform("location", nx, ny, it.location[2])
                            }
                            state.endGesture()
                        },
                    )
                }
                MotionTab.Turn -> {
                    val deg = layer.rotation
                    androidx.compose.foundation.layout.Box(
                        Modifier.height(148.dp),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        CosmosRulerControl(
                            label = stringResource(R.string.cosmos_motion_rot),
                            value = deg,
                            axis = RotationAxis,
                            format = { "${formatTrimmed(it)}°" },
                            side = side,
                            hapticsEnabled = state.settings.vibration,
                            onChange = { v -> state.editSelected("cosmos-rot") { it.withRotation(v) } },
                            onCommit = { v -> state.editSelected("cosmos-rot") { it.withRotation(v) }; state.endGesture() },
                            modifier = Modifier.height(104.dp),
                        )
                    }
                }
                MotionTab.Size -> {
                    val linked = sizeMode == 0
                    val sx = layer.scale[0] * 100f
                    val sy = layer.scale[1] * 100f
                    val shown = if (sizeMode == 2) sy else sx
                    fun writeScale(pct: Float, commit: Boolean) {
                        val factor = (pct / 100f).coerceIn(0f, 5f)
                        state.editSelected("cosmos-scale") { l ->
                            val cur = l.scale
                            val base = when {
                                linked -> l.withTransform("scale", factor, factor)
                                sizeMode == 1 -> l.withTransform("scale", factor, cur[1])
                                else -> l.withTransform("scale", cur[0], factor)
                            }
                            if (commit) base.withScaleLinked(linked) else base
                        }
                        if (commit) state.endGesture()
                    }
                    Column(Modifier.height(148.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        CosmosRulerControl(
                            label = stringResource(R.string.cosmos_motion_size),
                            value = shown,
                            axis = ScaleAxis,
                            format = { "${it.roundToInt()}%" },
                            side = side,
                            hapticsEnabled = state.settings.vibration,
                            onChange = { v -> writeScale(v, commit = false) },
                            onCommit = { v -> writeScale(v, commit = true) },
                            modifier = Modifier.height(104.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        CosmosWordSelector(
                            items = listOf(
                                stringResource(R.string.cosmos_motion_both),
                                stringResource(R.string.cosmos_motion_scale_x),
                                stringResource(R.string.cosmos_motion_scale_y),
                            ),
                            selectedIndex = sizeMode,
                            side = side,
                            onSelect = { idx ->
                                sizeMode = idx
                                state.editSelected { it.withScaleLinked(idx == 0) }
                            },
                        )
                    }
                }
                MotionTab.Opacity -> {
                    val pct = (layer.opacity * 100f).coerceIn(0f, 100f)
                    androidx.compose.foundation.layout.Box(
                        Modifier.height(148.dp),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        CosmosRulerControl(
                            label = stringResource(R.string.cosmos_motion_opacity),
                            value = pct,
                            axis = OpacityAxis,
                            format = { "${it.roundToInt()}%" },
                            side = side,
                            hapticsEnabled = state.settings.vibration,
                            onChange = { v -> state.editSelected("cosmos-opacity") { it.withValue(PropRef.Opacity, formatNumber(v / 100f)) } },
                            onCommit = { v -> state.editSelected("cosmos-opacity") { it.withValue(PropRef.Opacity, formatNumber(v / 100f)) }; state.endGesture() },
                            modifier = Modifier.height(104.dp),
                        )
                    }
                }
            }
        }
    }
}

internal fun formatTrimmed(value: Float): String {
    val rounded = (value * 10f).roundToInt() / 10f
    return if (rounded == rounded.toInt().toFloat()) "${rounded.toInt()}" else "$rounded"
}
