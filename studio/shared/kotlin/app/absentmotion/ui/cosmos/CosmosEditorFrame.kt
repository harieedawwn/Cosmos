package app.absentmotion.ui.cosmos

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.absentmotion.editor.EditorPanel
import app.absentmotion.editor.EditorState
import app.absentmotion.editor.MultiSelect
import app.absentmotion.editor.PointMode
import app.absentmotion.editor.deleteSelected
import app.absentmotion.editor.deselectLayer
import app.absentmotion.editor.extractAudio
import app.absentmotion.editor.runTracking
import app.absentmotion.editor.split
import app.absentmotion.model.cutAt
import app.absentmotion.ui.editor.AddLibrary
import app.absentmotion.ui.editor.AddPopup
import app.absentmotion.ui.editor.HistoryNotes
import app.absentmotion.ui.editor.LayerMenu
import app.absentmotion.ui.editor.LayerTools
import app.absentmotion.ui.editor.MultiBar
import app.absentmotion.ui.editor.PointOverlay
import app.absentmotion.ui.editor.PointPanel
import app.absentmotion.ui.editor.Preview
import app.absentmotion.ui.editor.PreviewModePanel
import app.absentmotion.ui.editor.ProjectSettingsPopup
import app.absentmotion.ui.editor.SourcePickBar
import app.absentmotion.ui.editor.Timeline
import app.absentmotion.ui.editor.TransitionSheet
import app.absentmotion.ui.editor.liftsForKeyboard
import app.absentmotion.ui.editor.stillLayer
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosMotion
import app.absentmotion.ui.theme.CosmosPresence
import app.absentmotion.ui.theme.CosmosSide
import app.absentmotion.ui.theme.CosmosSwap
import app.absentmotion.ui.theme.cosmosAnimationsEnabled

internal val CosmosEditorLowerSlot = 325.dp
private val CosmosHeaderGapToPreview = 16.dp
private val CosmosPreviewToTransportGap = 11.dp
private val CosmosTransportToTimelineGap = 10.dp
private val CosmosTimelineVisibleHeight = 130.dp
private val CosmosMinPreviewHeight = 160.dp
private val CosmosMinLowerSlot = 260.dp

/**
 * Full Cosmos phone editor frame (P22, docs/DESIGN.md):
 * - Header (34dp high at 34dp from top): back, Edit / Effect with sliding 2dp underline, white "Xuất" pill.
 * - Preview: square corners, no frame, no shadow; keeps exact position and size across mode switches and panels.
 * - Transport bar (44dp): time left (Canvas, 0 recompositions), centered Play triangle, Undo / Redo right.
 * - Timeline: Edit track mode (50dp main, 26dp title/sound) or Effect layer mode (30dp + 10dp keyframes), no eye column, no stripes.
 * - Silk tray (110dp closed -> 300/312dp open): real silk pictures, 48° diagonal turn (260ms), grows upward for every panel.
 */
@Composable
internal fun CosmosEditorFrame(
    state: EditorState,
    cosmos: CosmosEditorState,
    addLibrary: AddLibrary,
    onExit: () -> Unit,
    animate: Boolean = cosmosAnimationsEnabled(),
    previewSlot: (@Composable BoxScope.(side: CosmosSide) -> Unit)? = null,
) {
    val side = cosmos.side
    val targetGround = Am.side(side).ground
    val ground by if (animate) {
        animateColorAsState(targetGround, CosmosMotion.silk(CosmosMotion.ModeTurnMs), label = "cosmos-ground")
    } else {
        remember(targetGround) { mutableStateOf(targetGround) }
    }
    var belowFocused by remember { mutableStateOf(false) }
    val lifts = liftsForKeyboard(belowFocused)
    val density = LocalDensity.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val keyboard = with(density) {
        (WindowInsets.ime.getBottom(density) - WindowInsets.navigationBars.getBottom(density)).coerceAtLeast(0).toDp()
    }
    val baseHeaderTop = maxOf(34.dp, statusTop + 4.dp)

    val context = androidx.compose.ui.platform.LocalContext.current
    val aiScope = androidx.compose.runtime.rememberCoroutineScope()
    val petalAi = remember(state, context, aiScope) { app.absentmotion.ai.AiTools(context.applicationContext, state, aiScope) }
    val splitLabel = androidx.compose.ui.res.stringResource(app.absentmotion.R.string.cosmos_cut_split)
    val speedLabel = androidx.compose.ui.res.stringResource(app.absentmotion.R.string.cosmos_cut_speed)
    val extractLabel = androidx.compose.ui.res.stringResource(app.absentmotion.R.string.cosmos_cut_extract)
    val cutoutLabel = androidx.compose.ui.res.stringResource(app.absentmotion.R.string.cosmos_cut_cutout)
    val deleteLabel = androidx.compose.ui.res.stringResource(app.absentmotion.R.string.cosmos_cut_delete)
    val effectLabel = androidx.compose.ui.res.stringResource(app.absentmotion.R.string.cosmos_petal_effect)

    CompositionLocalProvider(LocalCosmosSide provides side, LocalCosmosEditor provides cosmos) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(ground)
                .displayCutoutPadding(),
        ) {
            val available = maxHeight - navBottom
            val headerTop = if (available < 440.dp) maxOf(12.dp, statusTop + 4.dp) else baseHeaderTop
            val lowerSlot = cosmosLowerSlotHeight(available, headerTop)
            val effectiveLower = if (lifts && keyboard > 0.dp) maxOf(lowerSlot, keyboard) else lowerSlot

            // Fixed upper zone: Header + Preview. Neither moves when switching Edit/Effect or opening panels.
            Column(Modifier.fillMaxSize().padding(bottom = navBottom)) {
                Spacer(Modifier.height(headerTop))
                CosmosEditorHeader(
                    side = side,
                    onBack = { if (state.inGroup) state.exitGroup() else onExit() },
                    onSwitchSide = { cosmos.switchSide(it) },
                    onExport = {
                        state.playing = false
                        state.exportOpen = true
                    },
                    modifier = Modifier.stillLayer(state),
                    animate = animate,
                )
                Spacer(Modifier.height(CosmosHeaderGapToPreview))

                Box(Modifier.fillMaxWidth().weight(1f)) {
                    if (previewSlot != null) {
                        previewSlot(side)
                    } else {
                        Preview(state, Modifier.fillMaxSize(), previewBackground = ground)
                    }
                    (state.drawing as? PointMode)?.let { PointOverlay(state, it, Modifier.fillMaxSize()) }
                    CosmosPresence(state.previewPanelOpen, animate = animate) {
                        PreviewModePanel(state, Modifier.align(Alignment.CenterEnd))
                    }
                    HistoryNotes(state, Modifier.align(Alignment.BottomCenter))
                    if (cosmos.panelOpen && side == CosmosSide.Effect) {
                        CosmosFocusedKeyframeBar(
                            state = state,
                            side = side,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp),
                        )
                    }
                }

                // Fixed lower dock holding Transport + Timeline beneath the growing silk tray.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(effectiveLower)
                        .onFocusChanged { belowFocused = it.hasFocus },
                ) {
                    Column(Modifier.fillMaxSize()) {
                        Spacer(Modifier.height(CosmosPreviewToTransportGap))
                        Box(Modifier.graphicsLayer { alpha = if (cosmos.panelOpen) 0f else 1f }) {
                            CosmosTransportBar(
                                state = state,
                                side = side,
                                onOpenCopyPaste = { cosmos.copyPasteOpen = true },
                                onTogglePreviewMode = { state.previewPanelOpen = !state.previewPanelOpen },
                                modifier = Modifier.stillLayer(state),
                            )
                        }
                        Spacer(Modifier.height(CosmosTransportToTimelineGap))
                        Timeline(
                            state = state,
                            modifier = Modifier.fillMaxWidth().height(CosmosTimelineVisibleHeight).stillLayer(state, movesInPlayback = true),
                            cosmosSide = side,
                            cosmosPanelOpen = cosmos.panelOpen,
                            onLayerNameTap = { id, at -> cosmos.layerNameMenu = id to at },
                            onClipHold = { id, rootAt ->
                                val layer = state.scene.layer(id) ?: return@Timeline
                                state.playing = false
                                state.selectedId = id
                                val isMain = app.absentmotion.editor.MainTrack.contains(state.scene, id)
                                val hasVideo = layer.mediaFill?.video == true
                                val canSplit = state.scene.frameAt(layer.startTime) < state.frame && state.scene.frameAt(layer.endTime) > state.frame
                                val durationSec = ((layer.endTime - layer.startTime) / 1000).coerceAtLeast(0)
                                val petals = listOf(
                                    CosmosPetal(CosmosPetalId.Split, splitLabel, enabled = canSplit) {
                                        if (isMain) state.edit { app.absentmotion.editor.MainTrack.split(it, id, state.frame) }
                                        else state.split()
                                    },
                                    CosmosPetal(CosmosPetalId.Speed, speedLabel, enabled = layer.kind != "text") {
                                        cosmos.editSheet = CosmosEditSheet.Speed
                                    },
                                    CosmosPetal(CosmosPetalId.Extract, extractLabel, enabled = hasVideo) {
                                        state.extractAudio(id)
                                    },
                                    CosmosPetal(CosmosPetalId.Cutout, cutoutLabel, enabled = app.absentmotion.platform.PlatformFeatures.ai && layer.mediaFill != null) {
                                        petalAi.apply(if (hasVideo) app.absentmotion.ai.AiAction.Video else app.absentmotion.ai.AiAction.Background)
                                    },
                                    CosmosPetal(CosmosPetalId.Delete, deleteLabel, enabled = true) {
                                        if (isMain) {
                                            state.edit { app.absentmotion.editor.MainTrack.delete(it, id) }
                                            state.deselectLayer()
                                        } else {
                                            state.deleteSelected()
                                        }
                                    },
                                    CosmosPetal(CosmosPetalId.OpenEffect, effectLabel, enabled = true, effectLining = true) {
                                        cosmos.switchSide(CosmosSide.Effect)
                                    },
                                )
                                cosmos.petals.open(rootAt, id, formatTransportTime(durationSec), petals)
                            },
                        )
                    }

                    CosmosSilkTray(
                        side = side,
                        panelOpen = cosmos.panelOpen,
                        animate = animate,
                        onEditTool = { tool -> handleEditTrayTool(state, cosmos, tool) },
                        onEffectTool = { tool -> handleEffectTrayTool(state, cosmos, tool) },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    ) {
                        CosmosTrayPanelContent(state, cosmos, addLibrary, animate = animate)
                    }
                }
            }

            // Secondary popups opened from layer name taps, transitions, or project settings.
            cosmos.layerNameMenu?.let { (layerId, _) ->
                CosmosLayerNameSheet(
                    state = state,
                    layerId = layerId,
                    onDismiss = { cosmos.layerNameMenu = null },
                    onOpenFullMenu = { cosmos.fullLayerMenuOpen = true },
                    onOpenParent = { cosmos.parentMenuOpen = true },
                )
            }
            CosmosPresence(cosmos.parentMenuOpen && state.selectedId != null, animate = animate) {
                app.absentmotion.ui.editor.ParentMenu(state) { cosmos.parentMenuOpen = false }
            }
            CosmosPresence(cosmos.fullLayerMenuOpen && state.selectedId != null, animate = animate) {
                LayerMenu(state) { cosmos.fullLayerMenuOpen = false }
            }
            CosmosPresence(cosmos.projectSettingsOpen, animate = animate) {
                ProjectSettingsPopup(state) { cosmos.projectSettingsOpen = false }
            }
            cosmos.transitionCuts?.let { cuts ->
                TransitionSheet(state, cuts) { cosmos.transitionCuts = null }
            }
            if (cosmos.copyPasteOpen) {
                app.absentmotion.ui.editor.CopyPasteMenu(state) { cosmos.copyPasteOpen = false }
            }

            CosmosPetalMenu(
                state = cosmos.petals,
                side = side,
                animate = animate,
                hapticsEnabled = state.settings.vibration,
            )
            app.absentmotion.ui.editor.effects.AiCutoutDialog(petalAi, state.scene)
            app.absentmotion.ui.editor.effects.AiVideoDialog(petalAi, state.scene)
            app.absentmotion.ui.editor.effects.AiProgressDialog(petalAi)
        }
    }
}

internal fun cosmosLowerSlotHeight(available: Dp, headerTop: Dp): Dp {
    val headerBottom = headerTop + 34.dp + CosmosHeaderGapToPreview
    val contentHeight = (available - headerBottom).coerceAtLeast(0.dp)
    if (contentHeight < 420.dp) {
        return (contentHeight * 0.56f).coerceIn(148.dp, CosmosEditorLowerSlot)
    }
    val maxLower = (contentHeight - CosmosMinPreviewHeight).coerceAtLeast(CosmosMinLowerSlot)
    return minOf(CosmosEditorLowerSlot, maxLower)
}

@Composable
private fun CosmosTrayPanelContent(
    state: EditorState,
    cosmos: CosmosEditorState,
    addLibrary: AddLibrary,
    animate: Boolean,
) {
    val closeSheet = { cosmos.editSheet = CosmosEditSheet.None; cosmos.transitionCut = null; cosmos.toolsSheetOpen = false }
    val key = when {
        state.sourcePick != null -> "pick"
        state.drawing is app.absentmotion.editor.TrackMode -> "track"
        state.drawing is PointMode -> "points" to state.easingOpen
        state.addOpen -> "add" to cosmos.addInitialTab
        MultiSelect.active -> "multi"
        cosmos.editSheet != CosmosEditSheet.None && cosmos.editSheet != CosmosEditSheet.LegacyTools -> "editSheet" to cosmos.editSheet
        state.selectedId != null && state.volumeOpen && state.panel == EditorPanel.Tools -> "volume" to cosmos.side
        state.selectedId != null && state.panel == EditorPanel.Tools && cosmos.toolsSheetOpen -> "tools"
        state.selectedId != null && state.panel != EditorPanel.Tools -> Triple(state.panel, cosmos.maskPanelOpen, cosmos.side)
        else -> "none"
    }
    CosmosSwap(key, Modifier.fillMaxSize().stillLayer(state), animate = animate) {
        when {
            state.sourcePick != null -> SourcePickBar(state, Modifier.fillMaxWidth())
            state.drawing is app.absentmotion.editor.TrackMode -> {
                val track = state.drawing as app.absentmotion.editor.TrackMode
                CosmosTrackProgressPanel(state, track, cosmos.side) {
                    track.job?.cancel()
                    state.drawing = null
                }
            }
            state.drawing is PointMode -> if (state.easingOpen) {
                CosmosMotionPanel(state, cosmos.side, onDone = { state.easingOpen = false })
            } else {
                Box(Modifier.fillMaxSize()) {
                    (state.drawing as? PointMode)?.let { PointPanel(state, it) }
                }
            }
            state.addOpen -> AddPopup(state, Modifier.fillMaxSize(), addLibrary, initialTab = cosmos.addInitialTab)
            MultiSelect.active -> MultiBar(state, Modifier.fillMaxWidth().height(48.dp))
            cosmos.editSheet == CosmosEditSheet.Cut && state.selectedId != null ->
                CosmosCutToolRow(state, cosmos, cosmos.side, onDone = closeSheet)
            cosmos.editSheet == CosmosEditSheet.Sound ->
                CosmosSoundToolRow(state, cosmos, cosmos.side, onDone = closeSheet)
            cosmos.editSheet == CosmosEditSheet.Text ->
                CosmosTextToolRow(state, cosmos, cosmos.side, onDone = closeSheet)
            cosmos.editSheet == CosmosEditSheet.Color && state.selectedId != null ->
                CosmosColorPanel(state, cosmos.side, onDone = closeSheet)
            cosmos.editSheet == CosmosEditSheet.Volume && state.selectedId != null ->
                CosmosVolumePanel(
                    state,
                    cosmos.side,
                    onOpenBeatCut = { cosmos.editSheet = CosmosEditSheet.BeatCut },
                    onDone = closeSheet,
                )
            cosmos.editSheet == CosmosEditSheet.Speed && state.selectedId != null ->
                CosmosSpeedPanel(state, cosmos.side, onDone = closeSheet)
            cosmos.editSheet == CosmosEditSheet.Transition ->
                CosmosTransitionPanel(
                    state,
                    cosmos.transitionCut,
                    cosmos.side,
                    onOpenMore = {
                        cosmos.transitionCuts = cosmos.transitionCut?.let { listOf(it) }
                        closeSheet()
                    },
                    onDone = closeSheet,
                )
            cosmos.editSheet == CosmosEditSheet.BeatCut ->
                CosmosBeatCutPanel(
                    state,
                    cosmos.side,
                    onAddMusic = { cosmos.editSheet = CosmosEditSheet.None; cosmos.openAddTab(2) },
                    onDone = closeSheet,
                )
            state.selectedId != null && state.volumeOpen && state.panel == EditorPanel.Tools -> key(state.selectedId) {
                CosmosVolumePanel(
                    state,
                    cosmos.side,
                    onOpenBeatCut = { state.volumeOpen = false; cosmos.editSheet = CosmosEditSheet.BeatCut },
                    onDone = { state.volumeOpen = false },
                )
            }
            state.selectedId != null && state.panel == EditorPanel.Tools && cosmos.toolsSheetOpen -> {
                Column(Modifier.fillMaxSize()) {
                    CosmosLayerToolsBar(state, cosmos)
                    LayerTools(state, Modifier.weight(1f).fillMaxWidth(), side = false)
                }
            }
            state.selectedId != null && state.panel != EditorPanel.Tools -> {
                val closePanel = {
                    state.easingOpen = false
                    cosmos.maskPanelOpen = false
                    state.panel = EditorPanel.Tools
                }
                when (state.panel) {
                    EditorPanel.MoveTransform -> CosmosMotionPanel(state, cosmos.side, onDone = closePanel)
                    EditorPanel.EditShape -> CosmosShapePanel(state, cosmos.side, onDone = closePanel)
                    EditorPanel.Crop -> CosmosMaskPanel(state, cosmos.side, initialTab = 1, onDone = closePanel)
                    EditorPanel.Blending -> if (cosmos.maskPanelOpen) {
                        CosmosMaskPanel(state, cosmos.side, initialTab = 0, onDone = closePanel)
                    } else {
                        CosmosBlendPanel(state, cosmos.side, onDone = closePanel)
                    }
                    EditorPanel.BorderShadow -> CosmosBorderShadowPanel(state, cosmos.side, onDone = closePanel)
                    EditorPanel.EditText, EditorPanel.AdjustText -> CosmosTextPanel(state, cosmos.side, onDone = closePanel)
                    EditorPanel.Effects -> CosmosEffectsPanel(state, cosmos.side, onDone = closePanel)
                    EditorPanel.Speed -> CosmosSpeedPanel(state, cosmos.side, onDone = closePanel)
                    EditorPanel.ColorFill -> CosmosFillPanel(state, cosmos.side, onDone = closePanel)
                    else -> CosmosMotionPanel(state, cosmos.side, onDone = closePanel)
                }
            }
        }
    }
}

@Composable
private fun CosmosTrackProgressPanel(
    state: EditorState,
    track: app.absentmotion.editor.TrackMode,
    side: CosmosSide,
    onCancel: () -> Unit,
) {
    val palette = Am.side(side)
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    ValuePanel(
        tabs = listOf(androidx.compose.ui.res.stringResource(app.absentmotion.R.string.cosmos_cut_track)),
        selectedIndex = 0,
        side = side,
        onSelectTab = {},
        onDone = onCancel,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (track.running) {
                androidx.compose.material3.Text(
                    androidx.compose.ui.res.stringResource(app.absentmotion.R.string.cosmos_ai_running, (track.progress * 100).toInt()),
                    color = palette.text,
                    style = app.absentmotion.ui.theme.CosmosType.Tab,
                )
                Spacer(Modifier.height(14.dp))
                CosmosProgressLine(track.progress)
                Spacer(Modifier.height(14.dp))
                androidx.compose.material3.Text(
                    androidx.compose.ui.res.stringResource(app.absentmotion.R.string.cosmos_ai_cancel),
                    color = palette.accentSoft,
                    style = app.absentmotion.ui.theme.CosmosType.Tab,
                    modifier = Modifier.clickable { track.job?.cancel() }.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            } else {
                androidx.compose.material3.Text(
                    androidx.compose.ui.res.stringResource(app.absentmotion.R.string.cosmos_cut_track),
                    color = palette.accentSoft,
                    style = app.absentmotion.ui.theme.CosmosType.Tab,
                    modifier = Modifier
                        .clickable {
                            state.runTracking(context, track, scope, resume = false)
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun CosmosLayerToolsBar(state: EditorState, cosmos: CosmosEditorState) {
    val palette = Am.side(cosmos.side)
    androidx.compose.foundation.layout.Row(
        Modifier.fillMaxWidth().height(40.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CosmosBackButton(
            description = androidx.compose.ui.res.stringResource(app.absentmotion.R.string.cosmos_done),
            onClick = { cosmos.toolsSheetOpen = false },
            tint = palette.text,
        )
        Spacer(Modifier.weight(1f))
        androidx.compose.material3.Text(
            androidx.compose.ui.res.stringResource(app.absentmotion.R.string.structure_link_parent),
            color = palette.second,
            style = app.absentmotion.ui.theme.CosmosType.Caption,
            modifier = Modifier.clickable { cosmos.parentMenuOpen = true }.padding(horizontal = 10.dp, vertical = 8.dp),
        )
        androidx.compose.material3.Text(
            androidx.compose.ui.res.stringResource(app.absentmotion.R.string.play_copy_paste),
            color = palette.second,
            style = app.absentmotion.ui.theme.CosmosType.Caption,
            modifier = Modifier.clickable { cosmos.copyPasteOpen = true }.padding(horizontal = 10.dp, vertical = 8.dp),
        )
        androidx.compose.material3.Text(
            androidx.compose.ui.res.stringResource(app.absentmotion.R.string.cosmos_layer_more),
            color = palette.accentSoft,
            style = app.absentmotion.ui.theme.CosmosType.Caption,
            modifier = Modifier.clickable { cosmos.fullLayerMenuOpen = true }.padding(horizontal = 10.dp, vertical = 8.dp),
        )
        androidx.compose.material3.Text(
            androidx.compose.ui.res.stringResource(app.absentmotion.R.string.topbar_delete_layer),
            color = Am.Warning,
            style = app.absentmotion.ui.theme.CosmosType.Caption,
            modifier = Modifier.clickable { state.deleteSelected(); cosmos.toolsSheetOpen = false }.padding(horizontal = 10.dp, vertical = 8.dp),
        )
    }
}

private fun handleEditTrayTool(state: EditorState, cosmos: CosmosEditorState, tool: EditTrayTool) {
    state.playing = false
    state.volumeOpen = false
    state.panel = EditorPanel.Tools
    cosmos.toolsSheetOpen = false
    when (tool) {
        EditTrayTool.Cut -> {
            if (cosmos.ensureSelectedLayer()) cosmos.editSheet = CosmosEditSheet.Cut
            else cosmos.openAddTab(1)
        }
        EditTrayTool.Sound -> cosmos.editSheet = CosmosEditSheet.Sound
        EditTrayTool.Text -> cosmos.editSheet = CosmosEditSheet.Text
        EditTrayTool.Layer -> cosmos.openAddTab(1)
        EditTrayTool.Color -> {
            if (cosmos.ensureSelectedLayer()) cosmos.editSheet = CosmosEditSheet.Color
            else cosmos.openAddTab(1)
        }
        EditTrayTool.Transition -> {
            val cut = state.scene.cutAt(state.timeMs)
            cosmos.transitionCut = cut?.let { it.first.id to it.second.id }
            cosmos.editSheet = CosmosEditSheet.Transition
        }
    }
}

private fun handleEffectTrayTool(state: EditorState, cosmos: CosmosEditorState, tool: EffectTrayTool) {
    when (tool) {
        EffectTrayTool.Motion -> {
            if (cosmos.ensureSelectedLayer()) {
                state.volumeOpen = false
                cosmos.toolsSheetOpen = false
                cosmos.maskPanelOpen = false
                state.panel = EditorPanel.MoveTransform
            } else {
                cosmos.openAddTab(0)
            }
        }
        EffectTrayTool.Shape -> {
            val selected = state.selected
            if (selected != null && app.absentmotion.model.ShapeCatalog.paramsFor(selected).isNotEmpty()) {
                state.volumeOpen = false
                cosmos.toolsSheetOpen = false
                state.panel = EditorPanel.EditShape
            } else {
                cosmos.openAddTab(0)
            }
        }
        EffectTrayTool.Mask -> {
            if (cosmos.ensureSelectedLayer()) {
                state.volumeOpen = false
                cosmos.toolsSheetOpen = false
                cosmos.maskPanelOpen = true
                state.panel = EditorPanel.Blending
            } else {
                cosmos.openAddTab(0)
            }
        }
        EffectTrayTool.Blend -> {
            if (cosmos.ensureSelectedLayer()) {
                state.volumeOpen = false
                cosmos.toolsSheetOpen = false
                cosmos.maskPanelOpen = false
                state.panel = EditorPanel.Blending
            } else {
                cosmos.openAddTab(0)
            }
        }
        EffectTrayTool.Effect -> {
            if (cosmos.ensureSelectedLayer()) {
                state.volumeOpen = false
                cosmos.toolsSheetOpen = false
                cosmos.maskPanelOpen = false
                state.effectIndex = -1
                state.panel = EditorPanel.Effects
            } else {
                cosmos.openAddTab(0)
            }
        }
    }
}
