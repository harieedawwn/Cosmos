package app.absentmotion.ui.cosmos

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.absentmotion.R
import app.absentmotion.editor.EditorState
import app.absentmotion.editor.skipToEnd
import app.absentmotion.editor.skipToStart
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosMotion
import app.absentmotion.ui.theme.CosmosSide
import app.absentmotion.ui.theme.CosmosType
import app.absentmotion.ui.theme.cosmosAnimationsEnabled
import java.util.Locale

private val InactiveModeColor = Color(0xFF857D82)
private val ExportPillBg = Color(0xFFF4F1F2)
private val ExportPillInk = Color(0xFF17131A)
private val HeaderHeight = 34.dp
private val TransportHeight = 44.dp

internal var cosmosRecompCounter: ((String) -> Unit)? = null

/**
 * Cosmos editor header (docs/DESIGN.md):
 * 34dp high, back chevron left, "Edit" / "Effect" center with a sliding 2dp underline (200ms),
 * white pill "Xuất" (30dp high) right. Does not read the playhead.
 */
@Composable
internal fun CosmosEditorHeader(
    side: CosmosSide,
    onBack: () -> Unit,
    onSwitchSide: (CosmosSide) -> Unit,
    onExport: () -> Unit,
    modifier: Modifier = Modifier,
    animate: Boolean = cosmosAnimationsEnabled(),
) {
    cosmosRecompCounter?.invoke("header")
    val targetAccent = Am.side(side).accent
    val targetEditColor = if (side == CosmosSide.Edit) Am.CosmosEdit.text else InactiveModeColor
    val targetEffectColor = if (side == CosmosSide.Effect) Am.CosmosEffect.text else InactiveModeColor
    val accent by if (animate) animateColorAsState(targetAccent, CosmosMotion.silk(CosmosMotion.ModeLineMs), label = "cosmos-mode-accent") else remember(targetAccent) { androidx.compose.runtime.mutableStateOf(targetAccent) }
    val editColor by if (animate) animateColorAsState(targetEditColor, CosmosMotion.select(), label = "cosmos-edit-word") else remember(targetEditColor) { androidx.compose.runtime.mutableStateOf(targetEditColor) }
    val effectColor by if (animate) animateColorAsState(targetEffectColor, CosmosMotion.select(), label = "cosmos-effect-word") else remember(targetEffectColor) { androidx.compose.runtime.mutableStateOf(targetEffectColor) }

    val density = LocalDensity.current
    var editLeft by remember { mutableFloatStateOf(0f) }
    var editWidth by remember { mutableFloatStateOf(0f) }
    var effectLeft by remember { mutableFloatStateOf(0f) }
    var effectWidth by remember { mutableFloatStateOf(0f) }
    var settledOnce by remember { androidx.compose.runtime.mutableStateOf(false) }

    val targetX = with(density) { (if (side == CosmosSide.Edit) editLeft else effectLeft).toDp() }
    val targetW = with(density) { (if (side == CosmosSide.Edit) editWidth else effectWidth).toDp() }
    val activeMeasured = if (side == CosmosSide.Edit) editWidth > 0f else effectWidth > 0f
    if (activeMeasured && !settledOnce) {
        settledOnce = true
    }
    val lineX by if (animate && settledOnce && activeMeasured) animateDpAsState(targetX, CosmosMotion.silk(CosmosMotion.ModeLineMs), label = "mode-line-x") else remember(targetX) { androidx.compose.runtime.mutableStateOf(targetX) }
    val lineW by if (animate && settledOnce && activeMeasured) animateDpAsState(targetW, CosmosMotion.silk(CosmosMotion.ModeLineMs), label = "mode-line-w") else remember(targetW) { androidx.compose.runtime.mutableStateOf(targetW) }

    Box(modifier.fillMaxWidth().heightIn(min = HeaderHeight)) {
        CosmosBackButton(
            description = stringResource(R.string.topbar_exit_to_project_list),
            onClick = onBack,
            tint = Am.CosmosEdit.text,
            modifier = Modifier.align(Alignment.CenterStart).offset(x = 3.dp),
        )

        Box(Modifier.align(Alignment.Center)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                ModeWord(
                    label = stringResource(R.string.cosmos_mode_edit),
                    active = side == CosmosSide.Edit,
                    color = editColor,
                    onBounds = { x, w -> editLeft = x; editWidth = w },
                    onClick = { onSwitchSide(CosmosSide.Edit) },
                )
                ModeWord(
                    label = stringResource(R.string.cosmos_mode_effect),
                    active = side == CosmosSide.Effect,
                    color = effectColor,
                    onBounds = { x, w -> effectLeft = x; effectWidth = w },
                    onClick = { onSwitchSide(CosmosSide.Effect) },
                )
            }
            if (editWidth > 0f || effectWidth > 0f) {
                Canvas(
                    Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = lineX, y = (-5).dp)
                        .width(lineW)
                        .height(2.dp),
                ) {
                    drawRoundRect(accent, Offset.Zero, Size(size.width, size.height), CornerRadius(1.dp.toPx()))
                }
            }
        }

        val exportSource = remember { MutableInteractionSource() }
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 16.dp)
                .heightIn(min = 30.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(ExportPillBg)
                .clickable(exportSource, null, role = Role.Button, onClick = onExport)
                .padding(horizontal = 14.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                stringResource(R.string.cosmos_export),
                color = ExportPillInk,
                style = CosmosType.Caption.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ModeWord(
    label: String,
    active: Boolean,
    color: Color,
    onBounds: (x: Float, w: Float) -> Unit,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier
            .height(CosmosTouchSize)
            .clickable(source, null, role = Role.Tab, onClick = onClick)
            .onGloballyPositioned { coords ->
                onBounds(coords.positionInParent().x, coords.size.width.toFloat())
            }
            .semantics { selected = active },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = color,
            style = if (active) CosmosType.Section else CosmosType.Mode,
            maxLines = 1,
        )
    }
}

private class CachedTimeLabel {
    var second: Int = -1
    var color: Color = Color.Unspecified
    var layout: TextLayoutResult? = null
}

/**
 * Cosmos transport bar (docs/DESIGN.md):
 * Time left (drawn in Canvas so moving the playhead causes 0 recompositions),
 * filled Play triangle centered with no circle, Undo / Redo on the right.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CosmosTransportBar(
    state: EditorState,
    side: CosmosSide,
    onOpenCopyPaste: () -> Unit = {},
    onTogglePreviewMode: () -> Unit = { state.previewPanelOpen = !state.previewPanelOpen },
    modifier: Modifier = Modifier,
) {
    cosmosRecompCounter?.invoke("transport")
    val palette = Am.side(side)
    val iconColor = palette.text.copy(alpha = 0.85f)
    val measurer = rememberTextMeasurer(cacheSize = 8)
    val timeStyle = remember(iconColor) {
        CosmosType.Caption.copy(color = iconColor, fontFeatureSettings = "tnum", fontSize = 13.sp)
    }
    val cache = remember { CachedTimeLabel() }
    var speedMenuOpen by remember { mutableStateOf(false) }

    Box(modifier.fillMaxWidth().height(TransportHeight).padding(horizontal = 18.dp)) {
        // Timecode read strictly inside DrawScope so playhead ticks cause 0 recompositions.
        Canvas(Modifier.align(Alignment.CenterStart).size(width = 72.dp, height = 24.dp)) {
            val fps = state.scene.fps.coerceAtLeast(1)
            val sec = (state.playheadFrame / fps).coerceAtLeast(0)
            val layout = if (cache.second == sec && cache.color == iconColor && cache.layout != null) {
                cache.layout!!
            } else {
                val text = formatTransportTime(sec)
                measurer.measure(text, style = timeStyle, maxLines = 1).also {
                    cache.second = sec
                    cache.color = iconColor
                    cache.layout = it
                }
            }
            drawText(layout, topLeft = Offset(0f, (size.height - layout.size.height) / 2f))
        }

        val active = state.playing || state.countInRemaining > 0
        val playDescription = stringResource(if (active) R.string.cosmos_pause else R.string.cosmos_play)
        val playSource = remember { MutableInteractionSource() }
        Box(Modifier.align(Alignment.Center)) {
            Box(
                Modifier
                    .size(CosmosTouchSize)
                    .combinedClickable(
                        interactionSource = playSource,
                        indication = null,
                        role = Role.Button,
                        onClick = { state.togglePlayback() },
                        onLongClick = { speedMenuOpen = true },
                    )
                    .semantics {
                        contentDescription = playDescription
                    },
                contentAlignment = Alignment.Center,
            ) {
                CosmosPlayGlyph(playing = active, color = palette.text)
            }
            val menuColors = MenuDefaults.itemColors(textColor = palette.text)
            DropdownMenu(
                expanded = speedMenuOpen,
                onDismissRequest = { speedMenuOpen = false },
                containerColor = palette.trayTint,
            ) {
                val settings = state.settings
                DropdownMenuItem(text = { Text(stringResource(R.string.play_count_in), color = palette.second, style = CosmosType.Detail) }, onClick = {}, enabled = false)
                listOf(0 to R.string.play_count_off, 1 to R.string.play_count_one, 2 to R.string.play_count_two, 3 to R.string.play_count_three).forEach { (value, label) ->
                    DropdownMenuItem(
                        text = { Text(stringResource(label), style = CosmosType.Tab) },
                        trailingIcon = { if (settings.countIn == value) CosmosCheckIcon(palette.accent) },
                        colors = menuColors,
                        onClick = { settings.countIn = value; speedMenuOpen = false },
                    )
                }
                DropdownMenuItem(text = { Text(stringResource(R.string.a11y_speed), color = palette.second, style = CosmosType.Detail) }, onClick = {}, enabled = false)
                listOf(1 to R.string.play_speed_quarter, 2 to R.string.play_speed_half, 4 to R.string.play_speed_normal).forEach { (value, label) ->
                    DropdownMenuItem(
                        text = { Text(stringResource(label), style = CosmosType.Tab) },
                        trailingIcon = { if (settings.playbackSpeed == value) CosmosCheckIcon(palette.accent) },
                        colors = menuColors,
                        onClick = { settings.playbackSpeed = value; speedMenuOpen = false },
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.desk_loop), style = CosmosType.Tab) },
                    trailingIcon = { if (settings.loopingPlay) CosmosCheckIcon(palette.accent) },
                    colors = menuColors,
                    onClick = { settings.loopingPlay = !settings.loopingPlay; speedMenuOpen = false },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.play_copy_paste), style = CosmosType.Tab) },
                    colors = menuColors,
                    onClick = { speedMenuOpen = false; onOpenCopyPaste() },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.cosmos_preview_mode), style = CosmosType.Tab) },
                    trailingIcon = { if (state.previewPanelOpen) CosmosCheckIcon(palette.accent) },
                    colors = menuColors,
                    onClick = { speedMenuOpen = false; onTogglePreviewMode() },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.play_skip_back), style = CosmosType.Tab) },
                    colors = menuColors,
                    onClick = { state.skipToStart(); speedMenuOpen = false },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.play_skip_forward), style = CosmosType.Tab) },
                    colors = menuColors,
                    onClick = { state.skipToEnd(); speedMenuOpen = false },
                )
            }
        }

        Row(
            Modifier.align(Alignment.CenterEnd).offset(x = 11.dp).fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TransportIconButton(
                icon = CosmosToolIcon.Undo,
                description = stringResource(R.string.play_undo),
                enabled = state.canUndo,
                color = iconColor,
                onClick = { state.undo() },
            )
            Spacer(Modifier.width(0.dp)) // 44dp touch targets give 22dp visual gap between 22dp icons
            TransportIconButton(
                icon = CosmosToolIcon.Redo,
                description = stringResource(R.string.play_redo),
                enabled = state.canRedo,
                color = iconColor,
                onClick = { state.redo() },
            )
        }
    }
}

@Composable
private fun TransportIconButton(
    icon: CosmosToolIcon,
    description: String,
    enabled: Boolean,
    color: Color,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier
            .size(CosmosTouchSize)
            .alpha(if (enabled) 1f else 0.35f)
            .clickable(source, null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        CosmosIcon(icon, color)
    }
}

internal fun formatTransportTime(totalSeconds: Int): String {
    val sec = totalSeconds.coerceAtLeast(0)
    val h = sec / 3600
    val m = (sec / 60) % 60
    val s = sec % 60
    return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.ROOT, "%d:%02d", m, s)
}
