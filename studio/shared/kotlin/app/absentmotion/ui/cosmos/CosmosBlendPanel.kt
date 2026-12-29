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
import app.absentmotion.model.PropRef
import app.absentmotion.model.blend
import app.absentmotion.model.formatNumber
import app.absentmotion.model.withBlend
import app.absentmotion.ui.editor.panels.Categories
import app.absentmotion.ui.editor.panels.HANDLE_KEY
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosSide
import app.absentmotion.ui.theme.CosmosType
import kotlin.math.roundToInt

private val BlendOpacityAxis = CosmosPadAxis(range = 0f..100f, default = 100f, unit = 1f, snaps = listOf(0f, 50f, 100f), step = 1f, unitsPerTick = 5f)

private val BlendGroupNames = listOf(
    R.string.cosmos_blend_opacity,
    R.string.cosmos_blend_normal,
    R.string.cosmos_blend_darken,
    R.string.cosmos_blend_lighten,
    R.string.cosmos_blend_contrast,
    R.string.cosmos_blend_diff,
    R.string.cosmos_blend_color,
)

/**
 * Cosmos Blend panel inside [ValuePanel] (P24):
 * opacity ruler with diamond keyframe + 4-curve strip first, then blend mode groups as word tabs.
 */
@Composable
internal fun CosmosBlendPanel(
    state: EditorState,
    side: CosmosSide = CosmosSide.Effect,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layer = state.selected ?: return
    val blendCategories = remember { Categories.filterNot { it.first == R.string.blend_cat_mask } }
    var tab by remember(layer.id) { mutableIntStateOf(0) } // 0 = Opacity, 1..6 = blend categories
    var curveHandlesOpen by remember(layer.id, tab) { mutableStateOf(false) }

    val opacityTarget = KeyTarget(PropRef.Opacity, "1.000000")
    SideEffect { state.keyTarget = if (tab == 0) opacityTarget else null }
    val kf = if (tab == 0) cosmosKeyframesOf(state, layer, opacityTarget) else null
    val curvesEnabled = kf != null && kf.count >= 2

    ValuePanel(
        tabs = BlendGroupNames.map { stringResource(it) },
        selectedIndex = tab,
        side = side,
        onSelectTab = {
            curveHandlesOpen = false
            tab = it
        },
        onDone = onDone,
        keyframes = kf,
        bottomStrip = if (curvesEnabled) {
            {
                CosmosCurveStrip(
                    current = layer.easing(opacityTarget.ref),
                    enabled = true,
                    handlesOpen = curveHandlesOpen,
                    side = side,
                    onPick = { _, preset -> applyCurveSelection(state, layer, opacityTarget, preset) },
                    onToggleHandles = { curveHandlesOpen = !curveHandlesOpen },
                )
            }
        } else null,
        modifier = modifier,
    ) {
        if (tab == 0) {
            if (curveHandlesOpen && curvesEnabled) {
                CosmosCurveHandlesEditor(
                    easing = layer.easing(opacityTarget.ref) ?: Easing.Linear,
                    side = side,
                    onChange = { next -> state.editSelected(HANDLE_KEY) { it.withEasing(opacityTarget.ref, next) } },
                    onCommit = { state.endGesture() },
                    height = 148.dp,
                )
            } else {
                val pct = (layer.opacity * 100f).coerceIn(0f, 100f)
                CosmosRulerControl(
                    label = stringResource(R.string.cosmos_blend_opacity),
                    value = pct,
                    axis = BlendOpacityAxis,
                    format = { "${it.roundToInt()}%" },
                    side = side,
                    hapticsEnabled = state.settings.vibration,
                    onChange = { v -> state.editSelected("cosmos-opacity") { it.withValue(PropRef.Opacity, formatNumber(v / 100f)) } },
                    onCommit = { v -> state.editSelected("cosmos-opacity") { it.withValue(PropRef.Opacity, formatNumber(v / 100f)) }; state.endGesture() },
                )
            }
        } else {
            val category = blendCategories.getOrNull(tab - 1) ?: return@ValuePanel
            val modes = category.second
            val activeIdx = modes.indexOfFirst { it.id == layer.blend }
            val shownName = modes.getOrNull(activeIdx)?.let { stringResource(it.name) }
                ?: blendCategories.flatMap { it.second }.firstOrNull { it.id == layer.blend }?.let { stringResource(it.name) }
                ?: stringResource(R.string.cosmos_blend_normal)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(shownName, color = Am.side(side).text, style = CosmosType.Value, maxLines = 1)
                Spacer(Modifier.height(22.dp))
                CosmosWordSelector(
                    items = modes.map { stringResource(it.name) },
                    selectedIndex = activeIdx,
                    side = side,
                    onSelect = { idx ->
                        val chosen = modes[idx]
                        state.editSelected { it.withBlend(chosen.id) }
                    },
                )
            }
        }
    }
}
