package app.absentmotion.ui.cosmos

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.absentmotion.R
import app.absentmotion.ai.AiAction
import app.absentmotion.ai.AiTools
import app.absentmotion.audio.soundUri
import app.absentmotion.editor.EditorPanel
import app.absentmotion.editor.EditorState
import app.absentmotion.editor.MainTrack
import app.absentmotion.editor.addText
import app.absentmotion.editor.canCrop
import app.absentmotion.editor.canTrack
import app.absentmotion.editor.deleteSelected
import app.absentmotion.editor.deselectLayer
import app.absentmotion.editor.extractAudio
import app.absentmotion.editor.freezeFrame
import app.absentmotion.editor.openCrop
import app.absentmotion.editor.split
import app.absentmotion.editor.startTracking
import app.absentmotion.model.XmlNode
import app.absentmotion.model.addEffect
import app.absentmotion.model.effects
import app.absentmotion.platform.PlatformFeatures
import app.absentmotion.platform.rememberMediaPicker
import app.absentmotion.ui.editor.LocalEditorScope
import app.absentmotion.ui.editor.effects.AiCutoutDialog
import app.absentmotion.ui.editor.effects.AiNoiseDialog
import app.absentmotion.ui.editor.effects.AiProgressDialog
import app.absentmotion.ui.editor.effects.AiSmoothDialog
import app.absentmotion.ui.editor.effects.AiStemsDialog
import app.absentmotion.ui.editor.effects.AiVideoDialog
import app.absentmotion.ui.editor.panels.fillFromPick
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosSide
import app.absentmotion.ui.theme.CosmosType

internal enum class CosmosEditSheet {
    None, Cut, Sound, Text, Color, Volume, Speed, Transition, BeatCut, LegacyTools,
}

/**
 * Second row for the selected clip's `Cắt` tool inside the Cosmos silk tray (docs/spec/product.md):
 * Tách · Xóa · Tốc độ · Tách tiếng · Đảo ngược · Đứng hình · Thay · Cắt khung
 * plus clip AI tools: Bám theo · Chậm mượt · Ổn định · Tách nền · Thêm (legacy full tools).
 */
@Composable
internal fun CosmosCutToolRow(
    state: EditorState,
    cosmos: CosmosEditorState,
    side: CosmosSide = CosmosSide.Edit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layer = state.selected ?: return
    val context = LocalContext.current
    val scope = LocalEditorScope.current
    val uiScope = rememberCoroutineScope()
    val ai = remember(state, context, uiScope) { AiTools(context.applicationContext, state, uiScope) }
    val replacePicker = rememberMediaPicker(imageOnly = false) { uri ->
        if (uri != null) state.fillFromPick(context, uri, layer.id, scope)
    }
    val hasVideo = layer.mediaFill?.video == true
    val isMain = remember(state.scene.node, layer.id) { MainTrack.contains(state.scene, layer.id) }

    val row1 = listOf(
        CosmosRowAction(stringResource(R.string.cosmos_cut_split)) {
            if (isMain) state.edit { MainTrack.split(it, layer.id, state.frame) }
            else state.split()
        },
        CosmosRowAction(stringResource(R.string.cosmos_cut_delete), warning = true) {
            if (isMain) {
                state.edit { MainTrack.delete(it, layer.id) }
                state.deselectLayer()
            } else {
                state.deleteSelected()
            }
            onDone()
        },
        CosmosRowAction(stringResource(R.string.cosmos_cut_speed)) { cosmos.editSheet = CosmosEditSheet.Speed },
        CosmosRowAction(stringResource(R.string.cosmos_cut_extract), enabled = hasVideo) { state.extractAudio(layer.id) },
    )

    val row2 = listOf(
        CosmosRowAction(stringResource(R.string.cosmos_cut_reverse), enabled = PlatformFeatures.ai && hasVideo) { ai.apply(AiAction.Reverse) },
        CosmosRowAction(stringResource(R.string.cosmos_cut_freeze), enabled = hasVideo) { state.freezeFrame(1.5f) },
        CosmosRowAction(stringResource(R.string.cosmos_cut_replace), enabled = layer.mediaFill != null) { replacePicker.launch() },
        CosmosRowAction(stringResource(R.string.cosmos_cut_crop), enabled = layer.canCrop) { state.openCrop(); cosmos.editSheet = CosmosEditSheet.None },
    )

    val row3 = listOf(
        CosmosRowAction(stringResource(R.string.cosmos_cut_track), enabled = layer.canTrack) { state.startTracking(); cosmos.editSheet = CosmosEditSheet.None },
        CosmosRowAction(stringResource(R.string.cosmos_cut_smooth), enabled = PlatformFeatures.ai && hasVideo) { ai.askSmooth() },
        CosmosRowAction(stringResource(R.string.cosmos_cut_stabilize), enabled = hasVideo) {
            state.editSelected { current ->
                val idx = current.effects.indexOfFirst { it["id"] == "absent.stabilizer" }
                if (idx >= 0) current else current.addEffect(XmlNode("effect", mapOf("id" to "absent.stabilizer", "hidden" to "false")))
            }
            state.effectIndex = state.selectedLayer?.effects?.indexOfFirst { it["id"] == "absent.stabilizer" } ?: -1
            state.panel = EditorPanel.Effects
            cosmos.editSheet = CosmosEditSheet.None
        },
        CosmosRowAction(stringResource(R.string.cosmos_cut_cutout), enabled = PlatformFeatures.ai && (layer.mediaFill != null)) {
            ai.apply(if (hasVideo) AiAction.Video else AiAction.Background)
        },
    )

    Column(modifier.fillMaxSize()) {
        Spacer(Modifier.height(12.dp))
        CosmosPanelTabRow(
            tabs = listOf(stringResource(R.string.cosmos_tool_cut)),
            selectedIndex = 0,
            side = side,
            trailingLabel = stringResource(R.string.cosmos_layer_more),
            onSelect = {},
            onTrailingClick = {
                cosmos.editSheet = CosmosEditSheet.LegacyTools
                cosmos.toolsSheetOpen = true
            },
        )
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                CosmosActionWordLine(row1, side, gapDp = 20)
                CosmosActionWordLine(row2, side, gapDp = 16)
                CosmosActionWordLine(row3, side, gapDp = 14, compact = true)
            }
        }
        CosmosPanelCheckFooter(side = side, onDone = onDone)
    }

    AiCutoutDialog(ai, state.scene)
    AiVideoDialog(ai, state.scene)
    AiSmoothDialog(ai, state.scene)
    AiProgressDialog(ai)
}

/** Second row for `Tiếng`: Nhạc · Thu giọng · Âm lượng · Cắt nhịp · Lọc ồn · Tách giọng. */
@Composable
internal fun CosmosSoundToolRow(
    state: EditorState,
    cosmos: CosmosEditorState,
    side: CosmosSide = CosmosSide.Edit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val uiScope = rememberCoroutineScope()
    val ai = remember(state, context, uiScope) { AiTools(context.applicationContext, state, uiScope) }
    val selectedHasSound = state.selectedLayer?.soundUri != null

    val actions = listOf(
        CosmosRowAction(stringResource(R.string.cosmos_sound_music)) {
            cosmos.editSheet = CosmosEditSheet.None
            cosmos.openAddTab(2)
        },
        CosmosRowAction(stringResource(R.string.cosmos_voice)) {
            state.playing = false
            state.recordOpen = true
            cosmos.editSheet = CosmosEditSheet.None
        },
        CosmosRowAction(stringResource(R.string.cosmos_sound_volume), enabled = selectedHasSound || cosmos.hasSoundClip()) {
            if (cosmos.ensureSelectedLayer(preferKind = "audio") || selectedHasSound) {
                cosmos.editSheet = CosmosEditSheet.Volume
            }
        },
        CosmosRowAction(stringResource(R.string.cosmos_sound_beat_cut)) {
            cosmos.editSheet = CosmosEditSheet.BeatCut
        },
        CosmosRowAction(stringResource(R.string.cosmos_sound_denoise), enabled = PlatformFeatures.ai && cosmos.hasSoundClip()) {
            if (cosmos.ensureSelectedLayer(preferKind = "audio")) ai.apply(AiAction.Noise)
        },
        CosmosRowAction(stringResource(R.string.cosmos_sound_stems), enabled = PlatformFeatures.ai && cosmos.hasSoundClip()) {
            if (cosmos.ensureSelectedLayer(preferKind = "audio")) ai.apply(AiAction.Stems)
        },
    )

    Column(modifier.fillMaxSize()) {
        Spacer(Modifier.height(10.dp))
        CosmosPanelTabRow(
            tabs = listOf(stringResource(R.string.cosmos_tool_sound)),
            selectedIndex = 0,
            side = side,
            onSelect = {},
        )
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CosmosActionWordLine(actions.take(3), side)
                CosmosActionWordLine(actions.drop(3), side)
            }
        }
        CosmosPanelCheckFooter(side = side, onDone = onDone)
    }

    AiNoiseDialog(ai)
    AiStemsDialog(ai)
    AiProgressDialog(ai)
}

/** Second row for `Chữ`: Chữ · Phụ đề tự động. */
@Composable
internal fun CosmosTextToolRow(
    state: EditorState,
    cosmos: CosmosEditorState,
    side: CosmosSide = CosmosSide.Edit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val actions = listOf(
        CosmosRowAction(stringResource(R.string.cosmos_tool_text), accent = true) {
            cosmos.editSheet = CosmosEditSheet.None
            if (state.selectedLayer?.kind == "text") state.panel = EditorPanel.EditText
            else state.addText()
        },
        CosmosRowAction(stringResource(R.string.cosmos_text_auto_captions), enabled = PlatformFeatures.ai) {
            state.playing = false
            state.captionsOpen = true
            cosmos.editSheet = CosmosEditSheet.None
        },
    )
    Column(modifier.fillMaxSize()) {
        Spacer(Modifier.height(10.dp))
        CosmosPanelTabRow(
            tabs = listOf(stringResource(R.string.cosmos_tool_text)),
            selectedIndex = 0,
            side = side,
            onSelect = {},
        )
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            CosmosActionWordLine(actions, side)
        }
        CosmosPanelCheckFooter(side = side, onDone = onDone)
    }
}

private class CosmosRowAction(
    val label: String,
    val enabled: Boolean = true,
    val accent: Boolean = false,
    val warning: Boolean = false,
    val onClick: () -> Unit,
)

@Composable
private fun CosmosActionWordLine(
    actions: List<CosmosRowAction>,
    side: CosmosSide,
    gapDp: Int = 22,
    compact: Boolean = false,
) {
    val palette = Am.side(side)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(gapDp.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            actions.forEach { action ->
                val color = when {
                    !action.enabled -> palette.off
                    action.warning -> Am.Warning
                    action.accent -> palette.accentSoft
                    compact -> palette.second
                    else -> palette.text
                }
                val source = remember { MutableInteractionSource() }
                Box(
                    Modifier
                        .heightIn(min = CosmosTouchSize)
                        .clickable(source, null, enabled = action.enabled, role = Role.Button, onClick = action.onClick)
                        .padding(horizontal = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = action.label,
                        color = color,
                        style = if (compact) CosmosType.Caption else CosmosType.Tab.copy(fontWeight = FontWeight.Medium),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun CosmosEditorState.hasSoundClip(): Boolean =
    state.scene.layers.any { it.soundUri != null }
