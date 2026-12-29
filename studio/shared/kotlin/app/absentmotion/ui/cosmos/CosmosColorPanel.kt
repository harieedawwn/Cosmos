package app.absentmotion.ui.cosmos

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.absentmotion.R
import app.absentmotion.editor.EditorState
import app.absentmotion.ui.cosmos.CosmosColorEffects.AdjustParam
import app.absentmotion.ui.cosmos.CosmosColorEffects.CurveParam
import app.absentmotion.ui.cosmos.CosmosColorEffects.HslBand
import app.absentmotion.ui.cosmos.CosmosColorEffects.HslChannel
import app.absentmotion.ui.cosmos.CosmosColorEffects.LutPreset
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosSide
import app.absentmotion.ui.theme.CosmosType
import kotlin.math.roundToInt

private enum class ColorTab { Adjust, Hsl, Curves, Lut }

private val SignedAxis = CosmosPadAxis(range = -100f..100f, default = 0f, unit = 1f, snaps = listOf(0f), step = 1f, unitsPerTick = 2f)
private val BlacksAxis = CosmosPadAxis(range = 0f..90f, default = 0f, unit = 1f, snaps = listOf(0f), step = 1f, unitsPerTick = 2f)
private val MidsAxis = CosmosPadAxis(range = -100f..80f, default = 0f, unit = 1f, snaps = listOf(0f), step = 1f, unitsPerTick = 2f)
private val WhitesAxis = CosmosPadAxis(range = 10f..100f, default = 100f, unit = 1f, snaps = listOf(100f), step = 1f, unitsPerTick = 2f)

private val HslBandDots = listOf(
    Color(0xFFE5484D), Color(0xFFFF8A2B), Color(0xFFF5C542), Color(0xFF45C46A),
    Color(0xFF5FD0C2), Color(0xFF4A90E2), Color(0xFF8B6BFF), Color(0xFFEC5FC2),
)

/**
 * Cosmos Colour panel matching docs/ref/ui-3-lua-hai-mat.png and mock.html (300dp silk tray):
 * Top word tabs (`Chỉnh`, `HSL`, `Curves`, `LUT`) + `Tự động` right,
 * centered 30sp value, gain-curve tick ruler, property words below, centered check icon.
 */
@Composable
internal fun CosmosColorPanel(
    state: EditorState,
    side: CosmosSide = CosmosSide.Edit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layer = state.selected ?: return
    val palette = Am.side(side)
    var tab by remember { mutableStateOf(ColorTab.Adjust) }
    var adjustParam by remember { mutableStateOf(AdjustParam.Contrast) }
    var hslBand by remember { mutableStateOf(HslBand.Red) }
    var hslChannel by remember { mutableStateOf(HslChannel.Saturation) }
    var curveParam by remember { mutableStateOf(CurveParam.Mids) }

    Column(modifier.fillMaxSize()) {
        Spacer(Modifier.height(10.dp))
        CosmosPanelTabRow(
            tabs = listOf(
                stringResource(R.string.cosmos_color_adjust),
                stringResource(R.string.cosmos_color_hsl),
                stringResource(R.string.cosmos_color_curves),
                stringResource(R.string.cosmos_color_lut),
            ),
            selectedIndex = tab.ordinal,
            side = side,
            trailingLabel = stringResource(R.string.cosmos_color_auto),
            trailingActive = CosmosColorEffects.isAutoEnhanced(layer),
            onSelect = { tab = ColorTab.entries[it] },
            onTrailingClick = { state.editSelected { CosmosColorEffects.toggleAutoEnhance(it) } },
        )

        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            when (tab) {
                ColorTab.Adjust -> {
                    val value = CosmosColorEffects.readAdjust(layer, adjustParam)
                    val label = stringResource(adjustLabel(adjustParam))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CosmosRulerControl(
                            label = label,
                            value = value,
                            axis = SignedAxis,
                            format = ::formatSignedInt,
                            side = side,
                            hapticsEnabled = state.settings.vibration,
                            onChange = { v -> state.editSelected("cosmos-color") { CosmosColorEffects.writeAdjust(it, adjustParam, v) } },
                            onCommit = { v -> state.editSelected("cosmos-color") { CosmosColorEffects.writeAdjust(it, adjustParam, v) }; state.endGesture() },
                        )
                        Spacer(Modifier.height(22.dp))
                        CosmosWordSelector(
                            items = AdjustParam.entries.map { stringResource(adjustLabel(it)) },
                            selectedIndex = adjustParam.ordinal,
                            side = side,
                            onSelect = { adjustParam = AdjustParam.entries[it] },
                        )
                    }
                }
                ColorTab.Hsl -> {
                    val value = CosmosColorEffects.readHsl(layer, hslBand, hslChannel)
                    val label = stringResource(hslChannelLabel(hslChannel))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(bottom = 6.dp),
                        ) {
                            HslBand.entries.forEachIndexed { idx, band ->
                                val active = band == hslBand
                                Box(
                                    Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(HslBandDots[idx])
                                        .then(if (active) Modifier.border(2.dp, palette.text, CircleShape) else Modifier)
                                        .clickable(remember { MutableInteractionSource() }, null, role = Role.Tab) { hslBand = band },
                                )
                            }
                        }
                        CosmosRulerControl(
                            label = label,
                            value = value,
                            axis = SignedAxis,
                            format = ::formatSignedInt,
                            side = side,
                            hapticsEnabled = state.settings.vibration,
                            onChange = { v -> state.editSelected("cosmos-hsl") { CosmosColorEffects.writeHsl(it, hslBand, hslChannel, v) } },
                            onCommit = { v -> state.editSelected("cosmos-hsl") { CosmosColorEffects.writeHsl(it, hslBand, hslChannel, v) }; state.endGesture() },
                        )
                        Spacer(Modifier.height(14.dp))
                        CosmosWordSelector(
                            items = HslChannel.entries.map { stringResource(hslChannelLabel(it)) },
                            selectedIndex = hslChannel.ordinal,
                            side = side,
                            onSelect = { hslChannel = HslChannel.entries[it] },
                        )
                    }
                }
                ColorTab.Curves -> {
                    val value = CosmosColorEffects.readCurve(layer, curveParam)
                    val axis = when (curveParam) {
                        CurveParam.Blacks -> BlacksAxis
                        CurveParam.Mids -> MidsAxis
                        CurveParam.Whites -> WhitesAxis
                    }
                    val label = stringResource(curveLabel(curveParam))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CosmosRulerControl(
                            label = label,
                            value = value,
                            axis = axis,
                            format = { if (curveParam == CurveParam.Mids) formatSignedInt(it) else "${it.roundToInt()}" },
                            side = side,
                            hapticsEnabled = state.settings.vibration,
                            onChange = { v -> state.editSelected("cosmos-curve") { CosmosColorEffects.writeCurve(it, curveParam, v) } },
                            onCommit = { v -> state.editSelected("cosmos-curve") { CosmosColorEffects.writeCurve(it, curveParam, v) }; state.endGesture() },
                        )
                        Spacer(Modifier.height(22.dp))
                        CosmosWordSelector(
                            items = CurveParam.entries.map { stringResource(curveLabel(it)) },
                            selectedIndex = curveParam.ordinal,
                            side = side,
                            onSelect = { curveParam = CurveParam.entries[it] },
                        )
                    }
                }
                ColorTab.Lut -> {
                    val current = CosmosColorEffects.activeLut(layer)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(lutLabel(current)),
                            color = palette.text,
                            style = CosmosType.Value,
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(28.dp))
                        CosmosWordSelector(
                            items = LutPreset.entries.map { stringResource(lutLabel(it)) },
                            selectedIndex = current.ordinal,
                            side = side,
                            onSelect = { idx ->
                                val preset = LutPreset.entries[idx]
                                state.editSelected { CosmosColorEffects.applyLut(it, preset) }
                            },
                        )
                    }
                }
            }
        }

        CosmosPanelCheckFooter(side = side, onDone = onDone)
    }
}

private fun formatSignedInt(value: Float): String {
    val n = value.roundToInt()
    return if (n > 0) "+$n" else "$n"
}

private fun adjustLabel(param: AdjustParam) = when (param) {
    AdjustParam.Brightness -> R.string.cosmos_color_brightness
    AdjustParam.Contrast -> R.string.cosmos_color_contrast
    AdjustParam.Saturation -> R.string.cosmos_color_saturation
    AdjustParam.Temperature -> R.string.cosmos_color_temperature
}

private fun hslChannelLabel(channel: HslChannel) = when (channel) {
    HslChannel.Hue -> R.string.cosmos_color_hue
    HslChannel.Saturation -> R.string.cosmos_color_saturation
    HslChannel.Lightness -> R.string.cosmos_color_lightness
}

private fun curveLabel(param: CurveParam) = when (param) {
    CurveParam.Blacks -> R.string.cosmos_curve_black
    CurveParam.Mids -> R.string.cosmos_curve_mid
    CurveParam.Whites -> R.string.cosmos_curve_white
}

private fun lutLabel(preset: LutPreset) = when (preset) {
    LutPreset.None -> R.string.cosmos_lut_none
    LutPreset.Warm -> R.string.cosmos_lut_warm
    LutPreset.Cool -> R.string.cosmos_lut_cool
    LutPreset.Film -> R.string.cosmos_lut_film
    LutPreset.Mono -> R.string.cosmos_lut_mono
}

@Composable
internal fun CosmosPanelTabRow(
    tabs: List<String>,
    selectedIndex: Int,
    side: CosmosSide,
    trailingLabel: String? = null,
    trailingActive: Boolean = false,
    onSelect: (Int) -> Unit,
    onTrailingClick: (() -> Unit)? = null,
) {
    val palette = Am.side(side)
    Row(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { idx, label ->
                val active = idx == selectedIndex
                val source = remember { MutableInteractionSource() }
                Text(
                    text = label,
                    color = if (active) palette.text else palette.second,
                    style = CosmosType.Tab.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium),
                    maxLines = 1,
                    modifier = Modifier
                        .clickable(source, null, role = Role.Tab) { onSelect(idx) }
                        .padding(vertical = 8.dp)
                        .semantics { selected = active },
                )
            }
        }
        if (trailingLabel != null && onTrailingClick != null) {
            val source = remember { MutableInteractionSource() }
            Text(
                text = trailingLabel,
                color = if (trailingActive) palette.accent else palette.accentSoft,
                style = CosmosType.Tab,
                maxLines = 1,
                modifier = Modifier
                    .clickable(source, null, role = Role.Button, onClick = onTrailingClick)
                    .padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
            )
        }
    }
}

@Composable
internal fun CosmosWordSelector(
    items: List<String>,
    selectedIndex: Int,
    side: CosmosSide,
    onSelect: (Int) -> Unit,
) {
    val palette = Am.side(side)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { idx, label ->
                val active = idx == selectedIndex
                val source = remember { MutableInteractionSource() }
                Text(
                    text = label,
                    color = if (active) palette.text else palette.second,
                    style = CosmosType.Tab.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium),
                    maxLines = 1,
                    modifier = Modifier
                        .clickable(source, null, role = Role.Tab) { onSelect(idx) }
                        .padding(vertical = 6.dp)
                        .semantics { selected = active },
                )
            }
        }
    }
}

@Composable
internal fun CosmosPanelCheckFooter(
    side: CosmosSide,
    onDone: () -> Unit,
) {
    val palette = Am.side(side)
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier
            .fillMaxWidth()
            .height(68.dp)
            .padding(bottom = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(CosmosTouchSize)
                .clickable(source, null, role = Role.Button, onClick = onDone)
                .semantics { selected = false },
            contentAlignment = Alignment.Center,
        ) {
            CosmosCheckIcon(palette.text)
        }
    }
}
