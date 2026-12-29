package app.absentmotion.ui.cosmos

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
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
import app.absentmotion.model.Easing
import app.absentmotion.model.Layer
import app.absentmotion.model.PropRef
import app.absentmotion.model.ShapeCatalog
import app.absentmotion.model.ShapeParam
import app.absentmotion.model.ShapeParam.Kind
import app.absentmotion.model.formatFloats
import app.absentmotion.ui.editor.panels.HANDLE_KEY
import app.absentmotion.ui.editor.panels.capped
import app.absentmotion.ui.editor.panels.formatFixed
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosSide
import app.absentmotion.ui.theme.CosmosType
import kotlin.math.roundToInt

/**
 * Cosmos Shape panel inside [ValuePanel] (P24):
 * basic shape parameters as word tabs, advanced parameters toggled behind "Thêm",
 * diamond + `< / >` keyframe jump right, dot pad for size/point, ruler for numbers/angles/counts,
 * 4-curve strip when keyframed, check footer at the exact shared position.
 */
@Composable
internal fun CosmosShapePanel(
    state: EditorState,
    side: CosmosSide = CosmosSide.Effect,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layer = state.selected ?: return
    val all = ShapeCatalog.paramsFor(layer)
    if (all.isEmpty()) {
        ValuePanel(
            tabs = listOf(stringResource(R.string.cosmos_tool_shape)),
            selectedIndex = 0,
            side = side,
            onSelectTab = {},
            onDone = onDone,
            modifier = modifier,
        ) {
            Text(stringResource(R.string.cosmos_shape_empty), color = Am.side(side).second, style = CosmosType.Tab)
        }
        return
    }

    val basic = all.filter { !it.advanced }
    val extras = all.filter { it.advanced }
    var showAdvanced by remember(layer.id) { mutableStateOf(false) }
    val shownParams = if (showAdvanced) basic + extras else basic
    var selectedIdx by remember(layer.id) { mutableIntStateOf(0) }
    val safeIdx = selectedIdx.coerceIn(0, shownParams.lastIndex)
    val rawParam = shownParams[safeIdx]
    val param = rawParam.capped(layer)
    val target = param.takeIf { it.kind != Kind.Toggle }?.let {
        KeyTarget(PropRef.shape(it.prop), layer.propText(it.prop) ?: it.default, it.kind.type)
    }
    var curveHandlesOpen by remember(layer.id, safeIdx) { mutableStateOf(false) }

    SideEffect { state.keyTarget = target }

    val kf = target?.let { cosmosKeyframesOf(state, layer, it) }
    val curvesEnabled = kf != null && kf.count >= 2
    val tabLabels = shownParams.map { stringResource(it.label) } +
        if (extras.isNotEmpty()) listOf(stringResource(if (showAdvanced) R.string.cosmos_fx_less else R.string.cosmos_fx_more)) else emptyList()

    ValuePanel(
        tabs = tabLabels,
        selectedIndex = safeIdx,
        side = side,
        onSelectTab = { idx ->
            if (extras.isNotEmpty() && idx == shownParams.size) {
                showAdvanced = !showAdvanced
                if (!showAdvanced && selectedIdx >= basic.size) selectedIdx = 0
            } else {
                curveHandlesOpen = false
                selectedIdx = idx
            }
        },
        onDone = onDone,
        keyframes = kf,
        bottomStrip = if (curvesEnabled) {
            {
                CosmosCurveStrip(
                    current = layer.easing(target.ref),
                    enabled = true,
                    handlesOpen = curveHandlesOpen,
                    side = side,
                    onPick = { _, preset -> applyCurveSelection(state, layer, target, preset) },
                    onToggleHandles = { curveHandlesOpen = !curveHandlesOpen },
                )
            }
        } else null,
        modifier = modifier,
    ) {
        if (curveHandlesOpen && curvesEnabled) {
            CosmosCurveHandlesEditor(
                easing = layer.easing(target.ref) ?: Easing.Linear,
                side = side,
                onChange = { next -> state.editSelected(HANDLE_KEY) { it.withEasing(target.ref, next) } },
                onCommit = { state.endGesture() },
                height = 148.dp,
            )
        } else {
            val vals = shapeNumbers(layer, param)
            val label = stringResource(param.label)
            val padHeight = if (curvesEnabled) 148.dp else 158.dp
            when (param.kind) {
                Kind.Size, Kind.Point -> {
                    val xAxis = shapeAxis(param, vals[0], forPair = true)
                    val yAxis = shapeAxis(param, vals[1], forPair = true)
                    CosmosDotPad(
                        xLabel = "X",
                        yLabel = "Y",
                        xValue = vals[0],
                        yValue = vals[1],
                        xAxis = xAxis,
                        yAxis = yAxis,
                        side = side,
                        hapticsEnabled = state.settings.vibration,
                        height = padHeight,
                        formatX = { formatShapeValue(param, it) },
                        formatY = { formatShapeValue(param, it) },
                        onChange = { nx, ny ->
                            state.editSelected("cosmos-shape-${param.prop}") {
                                it.withProp(param.prop, param.kind.type, formatFloats(floatArrayOf(param.bounded(nx), param.bounded(ny))))
                            }
                        },
                        onCommit = { nx, ny ->
                            state.editSelected("cosmos-shape-${param.prop}") {
                                it.withProp(param.prop, param.kind.type, formatFloats(floatArrayOf(param.bounded(nx), param.bounded(ny))))
                            }
                            state.endGesture()
                        },
                    )
                }
                Kind.Toggle -> {
                    val on = (layer.propText(param.prop) ?: param.default).trim() == "true"
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            stringResource(if (on) R.string.cosmos_shape_on else R.string.cosmos_shape_off),
                            color = Am.side(side).text,
                            style = CosmosType.Value,
                        )
                        Spacer(Modifier.height(22.dp))
                        CosmosWordSelector(
                            items = listOf(stringResource(R.string.cosmos_shape_off), stringResource(R.string.cosmos_shape_on)),
                            selectedIndex = if (on) 1 else 0,
                            side = side,
                            onSelect = { idx ->
                                state.editSelected { it.withProp(param.prop, param.kind.type, (idx == 1).toString()) }
                            },
                        )
                    }
                }
                else -> {
                    val axis = shapeAxis(param, vals[0], forPair = false)
                    CosmosRulerControl(
                        label = label,
                        value = vals[0],
                        axis = axis,
                        format = { formatShapeValue(param, it) },
                        side = side,
                        hapticsEnabled = state.settings.vibration,
                        onChange = { v ->
                            state.editSelected("cosmos-shape-${param.prop}") {
                                it.withProp(param.prop, param.kind.type, formatFloats(floatArrayOf(param.bounded(v))))
                            }
                        },
                        onCommit = { v ->
                            state.editSelected("cosmos-shape-${param.prop}") {
                                it.withProp(param.prop, param.kind.type, formatFloats(floatArrayOf(param.bounded(v))))
                            }
                            state.endGesture()
                        },
                    )
                }
            }
        }
    }
}

private fun shapeNumbers(layer: Layer, param: ShapeParam): FloatArray {
    val raw = (layer.propText(param.prop) ?: param.default).split(',').map { it.trim().toFloatOrNull() ?: 0f }
    val size = if (param.kind == Kind.Size || param.kind == Kind.Point) 2 else 1
    return FloatArray(size) { raw.getOrElse(it) { 0f } }
}

private fun shapeAxis(param: ShapeParam, current: Float, forPair: Boolean): CosmosPadAxis {
    val defaultParts = param.default.split(',').map { it.trim().toFloatOrNull() ?: 0f }
    val def = defaultParts.firstOrNull() ?: 0f
    val min = param.min ?: when (param.kind) {
        Kind.Size -> 0f
        Kind.Percent -> 0f
        Kind.Count -> 1f
        Kind.Angle -> -720f
        else -> minOf(-1000f, current - 500f)
    }
    val max = param.max ?: when (param.kind) {
        Kind.Percent -> 100f
        Kind.Count -> 64f
        Kind.Angle -> 720f
        Kind.Size -> maxOf(1000f, current + 500f)
        else -> maxOf(1000f, current + 500f)
    }
    val step = when (param.kind) {
        Kind.Count -> 1f
        Kind.Angle -> 1f
        Kind.Percent -> 1f
        else -> if (param.decimals > 0) 0.5f else 1f
    }
    val unit = if (forPair) 2f else step
    return CosmosPadAxis(
        range = min..maxOf(min + step, max),
        default = def.coerceIn(min, maxOf(min + step, max)),
        unit = unit,
        snaps = listOf(def.coerceIn(min, maxOf(min + step, max))),
        step = step,
        unitsPerTick = if (param.kind == Kind.Count) 1f else maxOf(step * 2f, (max - min) / 60f),
    )
}

private fun formatShapeValue(param: ShapeParam, value: Float): String = when (param.kind) {
    Kind.Angle -> "${formatTrimmed(value)}°"
    Kind.Percent -> "${value.roundToInt()}%"
    Kind.Count -> "${value.roundToInt()}"
    else -> formatFixed(value, param.decimals)
}
