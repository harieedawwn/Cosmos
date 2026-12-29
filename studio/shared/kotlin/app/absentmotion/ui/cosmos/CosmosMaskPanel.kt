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
import app.absentmotion.editor.cutBrushMask
import app.absentmotion.editor.maskBrush
import app.absentmotion.editor.setCrop
import app.absentmotion.editor.switchBrushMask
import app.absentmotion.model.CROP_ID
import app.absentmotion.model.CropBox
import app.absentmotion.model.PropRef
import app.absentmotion.model.blend
import app.absentmotion.model.brushMaskOn
import app.absentmotion.model.cropBox
import app.absentmotion.model.cropIndex
import app.absentmotion.model.hasBrushMask
import app.absentmotion.model.maskable
import app.absentmotion.model.withBlend
import app.absentmotion.model.withNewCrop
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosSide
import app.absentmotion.ui.theme.CosmosType
import kotlin.math.roundToInt

private enum class MaskTab { Mode, Crop, Brush }

private val CropAxis = CosmosPadAxis(range = 0f..90f, default = 0f, unit = 1f, snaps = listOf(0f, 25f, 50f), step = 1f, unitsPerTick = 5f)
private val CropPropNames = listOf("left", "top", "right", "bottom")

/**
 * Cosmos Mask panel inside [ValuePanel] (P24):
 * tabs `Mask`, `Cắt khung`, and `Cọ` (when layer is maskable).
 * Uses the exact same header, ruler/words, diamond keyframe (for crop edges), and check footer.
 */
@Composable
internal fun CosmosMaskPanel(
    state: EditorState,
    side: CosmosSide = CosmosSide.Effect,
    initialTab: Int = 0,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layer = state.selected ?: return
    val tabs = buildList {
        add(MaskTab.Mode)
        add(MaskTab.Crop)
        if (layer.maskable) add(MaskTab.Brush)
    }
    var tabIdx by remember(layer.id, initialTab) { mutableIntStateOf(initialTab.coerceIn(0, tabs.lastIndex)) }
    val activeTab = tabs.getOrElse(tabIdx) { MaskTab.Mode }
    var cropSide by remember(layer.id) { mutableIntStateOf(0) }

    val cropIndex = layer.cropIndex
    val cropTarget = if (activeTab == MaskTab.Crop && cropIndex >= 0) {
        KeyTarget(PropRef.effect(cropIndex, CropPropNames[cropSide]), "0.000000")
    } else null

    SideEffect { state.keyTarget = cropTarget }

    val kf = cropTarget?.let { cosmosKeyframesOf(state, layer, it) }

    ValuePanel(
        tabs = tabs.map {
            when (it) {
                MaskTab.Mode -> stringResource(R.string.cosmos_tool_mask)
                MaskTab.Crop -> stringResource(R.string.cosmos_mask_crop)
                MaskTab.Brush -> stringResource(R.string.cosmos_mask_brush)
            }
        },
        selectedIndex = tabIdx,
        side = side,
        onSelectTab = { idx ->
            tabIdx = idx
            if (tabs[idx] == MaskTab.Crop && layer.cropIndex < 0) {
                state.engine.effects.value.find(CROP_ID)?.takeIf { it.available }?.let { def ->
                    state.editSelected { it.withNewCrop(def.instance()) }
                }
            }
        },
        onDone = onDone,
        keyframes = kf,
        modifier = modifier,
    ) {
        val palette = Am.side(side)
        when (activeTab) {
            MaskTab.Mode -> {
                val modes = listOf("normal", "mask", "exclude")
                val labels = listOf(
                    stringResource(R.string.cosmos_mask_none),
                    stringResource(R.string.cosmos_mask_on),
                    stringResource(R.string.cosmos_mask_exclude),
                )
                val current = modes.indexOf(layer.blend).coerceAtLeast(0)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(labels[current], color = palette.text, style = CosmosType.Value)
                    Spacer(Modifier.height(22.dp))
                    CosmosWordSelector(
                        items = labels,
                        selectedIndex = current,
                        side = side,
                        onSelect = { idx -> state.editSelected { it.withBlend(modes[idx]) } },
                    )
                }
            }
            MaskTab.Crop -> {
                val box = if (layer.cropIndex >= 0) layer.cropBox() else CropBox()
                val pct = (box.side(cropSide) * 100f).coerceIn(0f, 90f)
                val sideLabels = listOf(
                    stringResource(R.string.cosmos_mask_left),
                    stringResource(R.string.cosmos_mask_top),
                    stringResource(R.string.cosmos_mask_right),
                    stringResource(R.string.cosmos_mask_bottom),
                )
                fun writeSide(valuePct: Float, commit: Boolean) {
                    if (layer.cropIndex < 0) {
                        state.engine.effects.value.find(CROP_ID)?.takeIf { it.available }?.let { def ->
                            state.editSelected { it.withNewCrop(def.instance()) }
                        }
                    }
                    state.setCrop(box.withSide(cropSide, (valuePct / 100f).coerceIn(0f, 0.9f)), "cosmos-crop")
                    if (commit) state.endGesture()
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CosmosRulerControl(
                        label = sideLabels[cropSide],
                        value = pct,
                        axis = CropAxis,
                        format = { "${it.roundToInt()}%" },
                        side = side,
                        hapticsEnabled = state.settings.vibration,
                        onChange = { writeSide(it, commit = false) },
                        onCommit = { writeSide(it, commit = true) },
                    )
                    Spacer(Modifier.height(20.dp))
                    CosmosWordSelector(
                        items = sideLabels,
                        selectedIndex = cropSide,
                        side = side,
                        onSelect = { cropSide = it },
                    )
                }
            }
            MaskTab.Brush -> {
                val hasMask = layer.hasBrushMask
                val on = layer.brushMaskOn
                val options = buildList {
                    add(stringResource(R.string.cosmos_mask_brush))
                    if (hasMask) add(stringResource(if (on) R.string.audio_choice_on else R.string.audio_choice_off))
                    if (hasMask) add(stringResource(R.string.mask_cut_to_layer))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        stringResource(if (hasMask && on) R.string.cosmos_border_on else R.string.cosmos_mask_brush),
                        color = palette.text,
                        style = CosmosType.Value,
                    )
                    Spacer(Modifier.height(22.dp))
                    CosmosWordSelector(
                        items = options,
                        selectedIndex = if (hasMask && on) 1 else 0,
                        side = side,
                        onSelect = { idx ->
                            when (idx) {
                                0 -> state.maskBrush()
                                1 -> if (hasMask) state.switchBrushMask(layer.id)
                                2 -> if (hasMask) state.cutBrushMask(layer.id)
                            }
                        },
                    )
                }
            }
        }
    }
}
