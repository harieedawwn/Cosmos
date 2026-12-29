package app.absentmotion.ui.cosmos

import android.content.Context
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import app.absentmotion.editor.EditorPanel
import app.absentmotion.editor.EditorState
import app.absentmotion.editor.MultiSelect
import app.absentmotion.model.tracksTimeline
import app.absentmotion.ui.theme.CosmosSide

internal val LocalCosmosSide = compositionLocalOf { CosmosSide.Edit }
internal val LocalCosmosEditor = compositionLocalOf<CosmosEditorState?> { null }

/**
 * UI-only coordinator for the Cosmos editor frame (P22):
 * tracks the active Edit/Effect side, whether the silk tray is expanded to host a panel,
 * and transient popups (layer-name actions, project menu, transition cut) without
 * altering EditorState, the scene, or the undo stack.
 */
@Stable
internal class CosmosEditorState(
    val state: EditorState,
    private val context: Context?,
    initialSide: CosmosSide = CosmosSideStore.load(context, state.projectId)
        ?: if (state.project.tracksTimeline) CosmosSide.Edit else CosmosSide.Effect,
) {
    var side by mutableStateOf(initialSide)
        private set

    /** True when the user explicitly opened the selected clip's tool sheet ("Cắt"). */
    var toolsSheetOpen by mutableStateOf(false)

    /** Initial tab when AddPopup opens from the silk tray (0 = Shape, 1 = Media, 2 = Audio). */
    var addInitialTab by mutableIntStateOf(0)

    /** Layer-name menu opened by tapping a layer's name in Effect mode: (layerId, anchor). */
    var layerNameMenu by mutableStateOf<Pair<Long, Offset>?>(null)

    /** Optional project settings/tools popup opened from the editor chrome. */
    var projectSettingsOpen by mutableStateOf(false)

    /** Optional full layer menu opened from the layer-name sheet or tools. */
    var fullLayerMenuOpen by mutableStateOf(false)

    /** Optional parent-link menu opened from layer-name sheet or layer tools. */
    var parentMenuOpen by mutableStateOf(false)

    /** Optional cut transition pair opened by tapping "Chuyển". */
    var transitionCuts by mutableStateOf<List<Pair<Long, Long>>?>(null)

    /** Optional copy/paste menu opened from transport/tray. */
    var copyPasteOpen by mutableStateOf(false)

    /** Active Edit-side second-row or value panel inside the 300dp silk tray. */
    var editSheet by mutableStateOf(CosmosEditSheet.None)

    /** Selected cut pair for CosmosTransitionPanel (`aId to bId`), or null when not on a cut. */
    var transitionCut by mutableStateOf<Pair<Long, Long>?>(null)

    /** True when the Mask tray tool opened EditorPanel.Blending to show CosmosMaskPanel. */
    var maskPanelOpen by mutableStateOf(false)

    /** Six-petal radial menu opened by holding a clip in Edit mode. */
    val petals = CosmosPetalMenuState()

    /** True when the silk tray is expanded to hold an active panel (300..312 dp). */
    val panelOpen: Boolean
        get() = when {
            state.sourcePick != null -> true
            state.drawing is app.absentmotion.editor.PointMode -> true
            state.addOpen -> true
            MultiSelect.active -> true
            editSheet == CosmosEditSheet.Sound || editSheet == CosmosEditSheet.Text || editSheet == CosmosEditSheet.Transition || editSheet == CosmosEditSheet.BeatCut -> true
            state.selectedId != null && editSheet != CosmosEditSheet.None -> true
            state.selectedId != null && state.volumeOpen && state.panel == EditorPanel.Tools -> true
            state.selectedId != null && state.panel != EditorPanel.Tools -> true
            state.selectedId != null && toolsSheetOpen -> true
            else -> false
        }

    fun switchSide(next: CosmosSide) {
        if (side == next) return
        side = next
        layerNameMenu = null
        petals.close()
        editSheet = CosmosEditSheet.None
        transitionCut = null
        CosmosSideStore.save(context, state.projectId, next)
    }

    /** Picks the layer under the playhead (or first non-locked layer) so tray tools act right away. */
    fun ensureSelectedLayer(preferKind: String? = null): Boolean {
        val current = state.selectedId?.let { state.scene.layer(it) }
        if (current != null && !current.locked) {
            if (preferKind == null || current.kind == preferKind) return true
        }
        val ms = state.sampleMs
        val layers = state.scene.layers.filterNot { it.locked }
        val candidate = if (preferKind != null) {
            layers.lastOrNull { it.kind == preferKind && ms in it.startTime..it.endTime }
                ?: layers.lastOrNull { it.kind == preferKind }
        } else {
            null
        }
            ?: layers.lastOrNull { it.kind != "audio" && ms in it.startTime..it.endTime }
            ?: layers.lastOrNull { ms in it.startTime..it.endTime }
            ?: layers.lastOrNull { it.kind != "audio" }
            ?: layers.lastOrNull()
            ?: return false
        MultiSelect.clear()
        state.selectedId = candidate.id
        return true
    }

    fun openAddTab(tab: Int) {
        state.playing = false
        toolsSheetOpen = false
        editSheet = CosmosEditSheet.None
        addInitialTab = tab
        state.addOpen = true
    }

    fun closePanel(): Boolean {
        if (petals.isOpen) { petals.close(); return true }
        if (layerNameMenu != null) { layerNameMenu = null; return true }
        if (transitionCuts != null) { transitionCuts = null; return true }
        if (projectSettingsOpen) { projectSettingsOpen = false; return true }
        if (parentMenuOpen) { parentMenuOpen = false; return true }
        if (fullLayerMenuOpen) { fullLayerMenuOpen = false; return true }
        if (copyPasteOpen) { copyPasteOpen = false; return true }
        if (editSheet != CosmosEditSheet.None) {
            editSheet = CosmosEditSheet.None
            transitionCut = null
            toolsSheetOpen = false
            return true
        }
        if (state.volumeOpen) { state.volumeOpen = false; return true }
        if (state.addOpen) { state.addOpen = false; return true }
        if (state.panel != EditorPanel.Tools) {
            state.easingOpen = false
            state.keypad = null
            state.panel = EditorPanel.Tools
            return true
        }
        if (toolsSheetOpen) {
            toolsSheetOpen = false
            return true
        }
        return false
    }
}
