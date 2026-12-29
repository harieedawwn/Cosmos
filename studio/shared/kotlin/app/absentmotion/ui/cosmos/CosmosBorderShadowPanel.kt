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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.absentmotion.R
import app.absentmotion.editor.EditorState
import app.absentmotion.editor.FullColor
import app.absentmotion.editor.KeyTarget
import app.absentmotion.model.PropRef
import app.absentmotion.model.StyleColors
import app.absentmotion.model.borders
import app.absentmotion.model.formatColor
import app.absentmotion.model.formatNumber
import app.absentmotion.model.shadow
import app.absentmotion.model.stroke
import app.absentmotion.model.withBorderAdded
import app.absentmotion.model.withShadowEnabled
import app.absentmotion.model.withStrokeEnabled
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosSide
import app.absentmotion.ui.theme.CosmosType
import kotlin.math.roundToInt

private enum class BorderShadowTab { Stroke, Border, Shadow }

private val WidthAxis = CosmosPadAxis(range = 0f..100f, default = 4f, unit = 0.5f, snaps = listOf(0f, 4f, 10f), step = 0.5f, unitsPerTick = 1f)
private val ShadowAlphaAxis = CosmosPadAxis(range = 0f..100f, default = 100f, unit = 1f, snaps = listOf(0f, 50f, 100f), step = 1f, unitsPerTick = 5f)
private val ShadowOffsetAxis = CosmosPadAxis(range = -200f..200f, default = 3f, unit = 1f, snaps = listOf(0f), step = 1f, unitsPerTick = 5f)

internal val CosmosSwatches = listOf(
    0xFFFFFFFF.toInt(),
    0xFF000000.toInt(),
    0xFFE5484D.toInt(),
    0xFFFF8A2B.toInt(),
    0xFFF5C542.toInt(),
    0xFF45C46A.toInt(),
    0xFF5FD0C2.toInt(),
    0xFF4A90E2.toInt(),
    0xFF7F8BFF.toInt(),
    0xFFEC5FC2.toInt(),
)

/**
 * Cosmos Border & Shadow panel inside [ValuePanel] (P24):
 * tabs `Đường nét`, `Viền`, `Bóng`; size/opacity rulers, shadow X/Y dot pad,
 * flat color swatches + picker trigger, diamond keyframe on the right.
 */
@Composable
internal fun CosmosBorderShadowPanel(
    state: EditorState,
    side: CosmosSide = CosmosSide.Effect,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layer = state.selected ?: return
    var tab by remember(layer.id) { mutableStateOf(BorderShadowTab.Stroke) }
    var sub by remember(layer.id, tab) { mutableIntStateOf(0) } // 0 = size, 1 = colour, 2 = alpha, 3 = offset

    val stroke = layer.stroke
    val border = layer.borders.firstOrNull()
    val shadow = layer.shadow

    val strokeSizeRef = PropRef(PropRef.Kind.Child, "path-stroke/size")
    val strokeColorRef = PropRef(PropRef.Kind.Child, "path-stroke/color")
    val shadowColorRef = PropRef(PropRef.Kind.Child, "shadow/color")
    val shadowSizeRef = PropRef(PropRef.Kind.Child, "shadow/size")
    val shadowOpacityRef = PropRef(PropRef.Kind.Child, "shadow/opacity")
    val shadowOffsetRef = PropRef(PropRef.Kind.Child, "shadow/offset")

    val target = when (tab) {
        BorderShadowTab.Stroke -> if (!stroke.enabled) null else if (sub == 1) KeyTarget(strokeColorRef, "#ff000000", "color") else KeyTarget(strokeSizeRef, "4.000000")
        BorderShadowTab.Border -> if (border == null) null else if (sub == 1) KeyTarget(border.colorRef, "#ffffffff", "color") else KeyTarget(border.sizeRef, "6.000000")
        BorderShadowTab.Shadow -> if (!shadow.enabled) null else when (sub) {
            1 -> KeyTarget(shadowColorRef, "#ff000000", "color")
            2 -> KeyTarget(shadowOpacityRef, "1.000000")
            3 -> KeyTarget(shadowOffsetRef, "3.000000,3.000000", "vec2")
            else -> KeyTarget(shadowSizeRef, "4.000000")
        }
    }
    SideEffect { state.keyTarget = target }

    ValuePanel(
        tabs = listOf(
            stringResource(R.string.cosmos_border_stroke),
            stringResource(R.string.cosmos_border_outline),
            stringResource(R.string.cosmos_border_shadow),
        ),
        selectedIndex = tab.ordinal,
        side = side,
        onSelectTab = { tab = BorderShadowTab.entries[it] },
        onDone = onDone,
        keyframes = target?.let { cosmosKeyframesOf(state, layer, it) },
        modifier = modifier,
    ) {
        when (tab) {
            BorderShadowTab.Stroke -> if (!stroke.enabled) {
                OffStatePrompt(stringResource(R.string.cosmos_border_off), stringResource(R.string.cosmos_border_on), side) {
                    state.editSelected { it.withStrokeEnabled(true) }
                }
            } else {
                val props = listOf(stringResource(R.string.cosmos_border_size), stringResource(R.string.cosmos_border_color), stringResource(R.string.cosmos_border_off))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (sub == 1) {
                        CosmosColorSwatchRow(stroke.color, side, onPick = { argb ->
                            state.editSelected { it.withValue(strokeColorRef, formatColor(argb)) }
                        }, onMore = {
                            state.fullColor = FullColor(stroke.color) { c, drag ->
                                state.editSelected(if (drag) "cosmos-stroke-c" else null) { it.withValue(strokeColorRef, formatColor(c)) }
                            }
                        })
                    } else {
                        CosmosRulerControl(
                            label = stringResource(R.string.cosmos_border_size),
                            value = stroke.width,
                            axis = WidthAxis,
                            format = ::formatTrimmed,
                            side = side,
                            hapticsEnabled = state.settings.vibration,
                            onChange = { v -> state.editSelected("cosmos-stroke-w") { it.withValue(strokeSizeRef, formatNumber(v)) } },
                            onCommit = { v -> state.editSelected("cosmos-stroke-w") { it.withValue(strokeSizeRef, formatNumber(v)) }; state.endGesture() },
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    CosmosWordSelector(props, sub.coerceIn(0, 1), side) { idx ->
                        if (idx == 2) state.editSelected { it.withStrokeEnabled(false) } else sub = idx
                    }
                }
            }
            BorderShadowTab.Border -> if (border == null) {
                OffStatePrompt(stringResource(R.string.cosmos_border_off), stringResource(R.string.cosmos_border_add), side) {
                    state.editSelected { it.withBorderAdded() }
                }
            } else {
                val props = listOf(stringResource(R.string.cosmos_border_size), stringResource(R.string.cosmos_border_color))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (sub == 1) {
                        CosmosColorSwatchRow(border.color, side, onPick = { argb ->
                            state.editSelected { it.withValue(border.colorRef, formatColor(argb)) }
                        }, onMore = {
                            state.fullColor = FullColor(border.color) { c, drag ->
                                state.editSelected(if (drag) "cosmos-border-c" else null) { it.withValue(border.colorRef, formatColor(c)) }
                            }
                        })
                    } else {
                        CosmosRulerControl(
                            label = stringResource(R.string.cosmos_border_size),
                            value = border.size,
                            axis = WidthAxis,
                            format = ::formatTrimmed,
                            side = side,
                            hapticsEnabled = state.settings.vibration,
                            onChange = { v -> state.editSelected("cosmos-border-w") { it.withValue(border.sizeRef, formatNumber(v)) } },
                            onCommit = { v -> state.editSelected("cosmos-border-w") { it.withValue(border.sizeRef, formatNumber(v)) }; state.endGesture() },
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    CosmosWordSelector(props, sub.coerceIn(0, 1), side) { sub = it }
                }
            }
            BorderShadowTab.Shadow -> if (!shadow.enabled) {
                OffStatePrompt(stringResource(R.string.cosmos_border_off), stringResource(R.string.cosmos_border_on), side) {
                    state.editSelected { it.withShadowEnabled(true) }
                }
            } else {
                val props = listOf(
                    stringResource(R.string.cosmos_border_size),
                    stringResource(R.string.cosmos_border_color),
                    stringResource(R.string.cosmos_motion_opacity),
                    stringResource(R.string.cosmos_border_offset),
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    when (sub) {
                        1 -> CosmosColorSwatchRow(shadow.color, side, onPick = { argb ->
                            state.editSelected { it.withValue(shadowColorRef, formatColor(argb)) }
                        }, onMore = {
                            state.fullColor = FullColor(shadow.color) { c, drag ->
                                state.editSelected(if (drag) "cosmos-shadow-c" else null) { it.withValue(shadowColorRef, formatColor(c)) }
                            }
                        })
                        2 -> CosmosRulerControl(
                            label = stringResource(R.string.cosmos_motion_opacity),
                            value = shadow.opacity * 100f,
                            axis = ShadowAlphaAxis,
                            format = { "${it.roundToInt()}%" },
                            side = side,
                            hapticsEnabled = state.settings.vibration,
                            onChange = { v -> state.editSelected("cosmos-shadow-a") { it.withValue(shadowOpacityRef, formatNumber(v / 100f)) } },
                            onCommit = { v -> state.editSelected("cosmos-shadow-a") { it.withValue(shadowOpacityRef, formatNumber(v / 100f)) }; state.endGesture() },
                        )
                        3 -> CosmosDotPad(
                            xLabel = "X",
                            yLabel = "Y",
                            xValue = shadow.x,
                            yValue = shadow.y,
                            xAxis = ShadowOffsetAxis,
                            yAxis = ShadowOffsetAxis,
                            side = side,
                            hapticsEnabled = state.settings.vibration,
                            height = 132.dp,
                            onChange = { x, y -> state.editSelected("cosmos-shadow-xy") { it.withValue(shadowOffsetRef, "${formatNumber(x)},${formatNumber(y)}") } },
                            onCommit = { x, y -> state.editSelected("cosmos-shadow-xy") { it.withValue(shadowOffsetRef, "${formatNumber(x)},${formatNumber(y)}") }; state.endGesture() },
                        )
                        else -> CosmosRulerControl(
                            label = stringResource(R.string.cosmos_border_size),
                            value = shadow.size,
                            axis = WidthAxis,
                            format = ::formatTrimmed,
                            side = side,
                            hapticsEnabled = state.settings.vibration,
                            onChange = { v -> state.editSelected("cosmos-shadow-w") { it.withValue(shadowSizeRef, formatNumber(v)) } },
                            onCommit = { v -> state.editSelected("cosmos-shadow-w") { it.withValue(shadowSizeRef, formatNumber(v)) }; state.endGesture() },
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    CosmosWordSelector(props, sub.coerceIn(0, 3), side) { sub = it }
                }
            }
        }
    }
}

@Composable
private fun OffStatePrompt(status: String, action: String, side: CosmosSide, onEnable: () -> Unit) {
    val palette = Am.side(side)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(status, color = palette.second, style = CosmosType.Value)
        Spacer(Modifier.height(22.dp))
        Text(
            action,
            color = palette.accentSoft,
            style = CosmosType.Tab,
            modifier = Modifier
                .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onEnable)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
internal fun CosmosColorSwatchRow(
    selectedArgb: Int,
    side: CosmosSide,
    onPick: (Int) -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = Am.side(side)
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CosmosSwatches.forEach { argb ->
                val active = (argb and 0xFFFFFF) == (selectedArgb and 0xFFFFFF)
                Box(
                    Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .then(if (active) Modifier.border(2.dp, palette.text, CircleShape) else if (argb == StyleColors.Black) Modifier.border(1.dp, palette.second, CircleShape) else Modifier)
                        .clickable(remember { MutableInteractionSource() }, null, role = Role.Tab) { onPick(argb) }
                        .semantics { selected = active },
                )
            }
            Text(
                stringResource(R.string.cosmos_fx_more),
                color = palette.accentSoft,
                style = CosmosType.Tab,
                modifier = Modifier
                    .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onMore)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            )
        }
    }
}
