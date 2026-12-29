package app.absentmotion.ui.cosmos

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.absentmotion.R
import app.absentmotion.editor.EditorState
import app.absentmotion.editor.FullColor
import app.absentmotion.editor.KeyTarget
import app.absentmotion.fonts.FontLibrary
import app.absentmotion.fonts.FontName
import app.absentmotion.model.PropRef
import app.absentmotion.model.XmlNode
import app.absentmotion.model.addEffect
import app.absentmotion.model.content
import app.absentmotion.model.effects
import app.absentmotion.model.font
import app.absentmotion.model.formatColor
import app.absentmotion.model.formatFloats
import app.absentmotion.model.textAlign
import app.absentmotion.model.textSize
import app.absentmotion.model.textSpacing
import app.absentmotion.model.textWeight
import app.absentmotion.model.withContent
import app.absentmotion.model.withEffect
import app.absentmotion.model.withEffectProperty
import app.absentmotion.model.withFont
import app.absentmotion.model.withFontAxis
import app.absentmotion.model.withTextAlign
import app.absentmotion.model.withTextSize
import app.absentmotion.model.withoutStillFontAxes
import app.absentmotion.ui.editor.FontBrowser
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosSide
import app.absentmotion.ui.theme.CosmosType
import kotlin.math.roundToInt

private enum class TextTab { Content, Size, Spacing, Color }

private val TextSizeAxis = CosmosPadAxis(range = 8f..180f, default = 36f, unit = 1f, snaps = listOf(18f, 24f, 36f, 48f, 72f), step = 1f, unitsPerTick = 5f)
private val TrackingAxis = CosmosPadAxis(range = -50f..200f, default = 0f, unit = 1f, snaps = listOf(0f), step = 1f, unitsPerTick = 5f)
private val LeadingAxis = CosmosPadAxis(range = 50f..300f, default = 100f, unit = 1f, snaps = listOf(100f, 120f, 150f), step = 1f, unitsPerTick = 5f)
private val WeightAxis = CosmosPadAxis(range = 100f..900f, default = 500f, unit = 10f, snaps = listOf(400f, 500f, 600f, 700f), step = 10f, unitsPerTick = 20f)
private val InputBoxShape = RoundedCornerShape(18.dp)
private const val TextSpacingEffectId = "absent.textspacing"

/**
 * Cosmos Text panel inside [ValuePanel] (P24):
 * tabs `Chữ`, `Cỡ`, `Giãn`, `Màu` — inline text edit + font trigger, size ruler,
 * letter/line spacing & weight rulers, flat colour swatches with diamond keyframe.
 */
@Composable
internal fun CosmosTextPanel(
    state: EditorState,
    side: CosmosSide = CosmosSide.Effect,
    initialTab: Int = 0,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layer = state.selected ?: return
    val context = LocalContext.current
    val library = remember(state.engine.fonts) { state.engine.fonts ?: FontLibrary(context) }
    var tab by remember(layer.id, initialTab) {
        mutableStateOf(TextTab.entries.getOrElse(initialTab) { TextTab.Content })
    }
    var spacingMode by remember(layer.id) { mutableIntStateOf(0) } // 0 = tracking, 1 = leading, 2 = weight
    var fontBrowserOpen by remember { mutableStateOf(false) }

    val colorTarget = if (tab == TextTab.Color) KeyTarget(PropRef.FillColor, formatColor(layer.fillColor), "color") else null
    val spacingTarget = if (tab == TextTab.Spacing && spacingMode == 2) {
        KeyTarget(PropRef.shape("fontAxis.wght"), "${layer.textWeight ?: 500f}")
    } else null
    val target = colorTarget ?: spacingTarget
    SideEffect { state.keyTarget = target }

    if (fontBrowserOpen) {
        FontBrowser(
            library = library,
            onSelect = { name ->
                library.remember(name)
                state.editSelected { it.withFont(name).withoutStillFontAxes() }
                fontBrowserOpen = false
            },
            onClose = { fontBrowserOpen = false },
            sample = layer.content,
        )
        return
    }

    ValuePanel(
        tabs = listOf(
            stringResource(R.string.cosmos_text_edit),
            stringResource(R.string.cosmos_text_size),
            stringResource(R.string.cosmos_text_spacing),
            stringResource(R.string.cosmos_text_color),
        ),
        selectedIndex = tab.ordinal,
        side = side,
        onSelectTab = { tab = TextTab.entries[it] },
        onDone = onDone,
        keyframes = target?.let { cosmosKeyframesOf(state, layer, it) },
        modifier = modifier,
    ) {
        val palette = Am.side(side)
        when (tab) {
            TextTab.Content -> {
                val alignModes = listOf("left", "center", "right")
                val alignLabels = listOf(
                    stringResource(R.string.cosmos_mask_left),
                    stringResource(R.string.cosmos_curve_mid),
                    stringResource(R.string.cosmos_mask_right),
                )
                val alignIdx = alignModes.indexOf(layer.textAlign).coerceAtLeast(0)
                val fontName = remember(layer.font) {
                    val raw = FontName.parse(layer.font).label.trim()
                    if (raw.isEmpty() || raw.startsWith("#") || raw.all { it.isDigit() }) "Be Vietnam Pro" else raw
                }
                Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(74.dp)
                            .clip(InputBoxShape)
                            .background(palette.padBg)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (layer.content.isEmpty()) {
                            Text(stringResource(R.string.cosmos_text_placeholder), color = palette.second, style = CosmosType.Row)
                        }
                        BasicTextField(
                            value = layer.content,
                            onValueChange = { next -> state.editSelected("cosmos-text") { it.withContent(next) } },
                            textStyle = CosmosType.Row.copy(color = palette.text),
                            cursorBrush = SolidColor(palette.accent),
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${stringResource(R.string.cosmos_text_font)} · $fontName",
                            color = palette.accentSoft,
                            style = CosmosType.Tab,
                            maxLines = 1,
                            modifier = Modifier
                                .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { fontBrowserOpen = true }
                                .padding(vertical = 6.dp),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            alignLabels.forEachIndexed { idx, label ->
                                val active = idx == alignIdx
                                Text(
                                    label,
                                    color = if (active) palette.text else palette.second,
                                    style = CosmosType.Tab,
                                    modifier = Modifier
                                        .clickable(remember { MutableInteractionSource() }, null, role = Role.Tab) {
                                            state.editSelected { it.withTextAlign(alignModes[idx]) }
                                        }
                                        .padding(vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
            TextTab.Size -> {
                CosmosRulerControl(
                    label = stringResource(R.string.cosmos_text_size),
                    value = layer.textSize.coerceIn(TextSizeAxis.range.start, TextSizeAxis.range.endInclusive),
                    axis = TextSizeAxis,
                    format = { "${it.roundToInt()}" },
                    side = side,
                    hapticsEnabled = state.settings.vibration,
                    onChange = { v -> state.editSelected("cosmos-text-size") { it.withTextSize(v) } },
                    onCommit = { v -> state.editSelected("cosmos-text-size") { it.withTextSize(v) }; state.endGesture() },
                )
            }
            TextTab.Spacing -> {
                val modes = listOf(
                    stringResource(R.string.cosmos_text_tracking),
                    stringResource(R.string.cosmos_text_leading),
                    stringResource(R.string.cosmos_text_weight),
                )
                fun writeSpacing(prop: String, v: Float, commit: Boolean) {
                    state.editSelected("cosmos-text-space") { current ->
                        val existing = current.effects.indexOfFirst { it["id"] == TextSpacingEffectId }
                        val withFx = if (existing >= 0) current else current.addEffect(XmlNode("effect", mapOf("id" to TextSpacingEffectId)))
                        val idx = withFx.effects.indexOfFirst { it["id"] == TextSpacingEffectId }.coerceAtLeast(0)
                        withFx.withEffect(idx) { it.withEffectProperty(prop, "float", formatFloats(floatArrayOf(v)), withFx.t, withFx.snap) }
                    }
                    if (commit) state.endGesture()
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    when (spacingMode) {
                        0 -> CosmosRulerControl(
                            label = modes[0],
                            value = (layer.textSpacing("letterspacing", 0f) * 100f).coerceIn(TrackingAxis.range.start, TrackingAxis.range.endInclusive),
                            axis = TrackingAxis,
                            format = { "${it.roundToInt()}" },
                            side = side,
                            hapticsEnabled = state.settings.vibration,
                            onChange = { writeSpacing("letterspacing", it / 100f, commit = false) },
                            onCommit = { writeSpacing("letterspacing", it / 100f, commit = true) },
                        )
                        1 -> CosmosRulerControl(
                            label = modes[1],
                            value = (layer.textSpacing("linespacing", 1f) * 100f).coerceIn(LeadingAxis.range.start, LeadingAxis.range.endInclusive),
                            axis = LeadingAxis,
                            format = { "${it.roundToInt()}%" },
                            side = side,
                            hapticsEnabled = state.settings.vibration,
                            onChange = { writeSpacing("linespacing", it / 100f, commit = false) },
                            onCommit = { writeSpacing("linespacing", it / 100f, commit = true) },
                        )
                        else -> CosmosRulerControl(
                            label = modes[2],
                            value = (layer.textWeight ?: 500f).coerceIn(WeightAxis.range.start, WeightAxis.range.endInclusive),
                            axis = WeightAxis,
                            format = { "${it.roundToInt()}" },
                            side = side,
                            hapticsEnabled = state.settings.vibration,
                            onChange = { v -> state.editSelected("cosmos-text-wght") { it.withFontAxis("wght", v) } },
                            onCommit = { v -> state.editSelected("cosmos-text-wght") { it.withFontAxis("wght", v) }; state.endGesture() },
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    CosmosWordSelector(modes, spacingMode, side) { spacingMode = it }
                }
            }
            TextTab.Color -> {
                CosmosColorSwatchRow(
                    selectedArgb = layer.fillColor,
                    side = side,
                    onPick = { argb -> state.editSelected { it.withValue(PropRef.FillColor, formatColor(argb)) } },
                    onMore = {
                        state.fullColor = FullColor(layer.fillColor) { c, drag ->
                            state.editSelected(if (drag) "cosmos-text-c" else null) { it.withValue(PropRef.FillColor, formatColor(c)) }
                        }
                    },
                )
            }
        }
    }
}
