package tech.idct.clipra.feature.editor

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.core.engine.preview.PreviewPlayer
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.ColorGrade
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.Transform
import tech.idct.clipra.core.model.edit.KeyframeTarget
import tech.idct.clipra.core.model.edit.takesEffects
import tech.idct.clipra.core.model.hasSound
import tech.idct.clipra.core.model.isKeyed
import tech.idct.clipra.feature.editor.layers.LayerTab
import tech.idct.clipra.feature.editor.layers.isVisual
import tech.idct.clipra.feature.editor.mine.noteUse
import tech.idct.clipra.feature.editor.panel.EditorPanel

/** A screen open over the editor, working on the selected clip. */
internal sealed interface EditorBoard {
    data object Speed : EditorBoard

    data object Stabilize : EditorBoard

    data object Animate : EditorBoard

    /** The Layers board (#19, #20) on one of its tabs. */
    data class Layers(val tab: LayerTab) : EditorBoard
}

/**
 * What the open editor does besides editing: playing, the boards over it, and the values a
 * gesture is changing before they are one edit. Events read the state as it is when they come,
 * so nothing here is made again while the playhead moves.
 */
@Stable
internal class EditorHost(
    val viewModel: EditorViewModel,
    val player: PreviewPlayer,
    mode: MutableState<CosmosMode> = mutableStateOf(CosmosMode.Edit),
) {
    /**
     * Which mode the project is shown in. Switching changes only what is drawn: the project, the
     * chosen clip, the playhead, the zoom and the undo history are the view model's.
     */
    private var shownMode by mode
    var mode: CosmosMode
        get() = shownMode
        set(next) {
            shownMode = next
            viewModel.mine.change { it.copy(lastEffect = next == CosmosMode.Effect) }
        }

    /** Where the editor leads; set by the route. */
    lateinit var actions: EditorActions

    /** What a new text says. */
    var newText = ""

    var playing by mutableStateOf(false)

    /** The board over the editor; null when closed. */
    var board by mutableStateOf<EditorBoard?>(null)
    var cropping by mutableStateOf(false)

    /** The panel in the place of the timeline, for the selected clip. */
    var panel by mutableStateOf<EditorPanel?>(null)
    var layersSheet by mutableStateOf(false)
    var missingSheet by mutableStateOf(false)

    /** The clip whose look is given to the ones tapped next; null when nothing is. */
    var lookFrom by mutableStateOf<String?>(null)

    /** What plays round and round; null plays on to the end. */
    var loop: LongRange? = null

    // Values a gesture is changing, shown before they are committed as one edit.
    var liveTransform by mutableStateOf<Transform?>(null)
    var liveOpacity by mutableStateOf<Float?>(null)

    val state: EditorUiState get() = viewModel.state.value
    val project: Project? get() = state.project
    val selected: Clip? get() = state.selectedClipId?.let { project?.findClip(it)?.second }
    val recording: Boolean get() = state.voiceover?.recording == true

    /** While recording, the timeline stays as it is; the playhead follows the recording. */
    fun whenNotRecording(action: () -> Unit) {
        if (!recording) action()
    }

    fun playPause() {
        val project = project ?: return
        if (recording) return
        if (!playing && state.playheadUs >= project.durationUs) {
            viewModel.seek(0)
            player.seekTo(0)
        }
        loop = null
        playing = !playing
    }

    fun export() {
        viewModel.flush()
        project?.let { actions.onExport(it.id, state.playheadUs) }
    }

    fun openLayers(tab: LayerTab, crop: Boolean) {
        val clip = selected ?: return
        playing = false
        // The handles need the clip on screen.
        if (!clip.contains(state.playheadUs)) viewModel.seek(clip.startUs)
        board = EditorBoard.Layers(if (clip.isVisual()) tab else LayerTab.Layers)
        cropping = crop && clip.isVisual()
    }

    /** The Effect mode, for the selected clip or the one on top at the playhead. */
    fun openEffect() {
        val project = project ?: return
        if (recording) return
        val now = state.playheadUs
        val clip = selected?.takeIf { it.isVisual() }
            ?: project.layers.asReversed().filterNot { it.hidden }.flatMap { it.clips }
                .firstOrNull { it.isVisual() && it.contains(now) }
            ?: project.layers.asReversed().flatMap { it.clips }.firstOrNull { it.isVisual() }
            ?: return viewModel.say(EditorMessage.NeedsPicture)
        if (clip.id != state.selectedClipId) viewModel.select(clip.id)
        mode = CosmosMode.Effect
    }

    /** Opens [next] for the selected clip, if it has what the panel changes. */
    fun openPanel(next: EditorPanel?) {
        val clip = selected
        if (next != null) {
            if (clip == null || !fits(next, clip)) return viewModel.say(EditorMessage.NotAvailable)
            noteUse(next.name)
        }
        if (next?.onPicture == true && clip != null && !clip.contains(state.playheadUs)) {
            viewModel.seek(clip.startUs)
        }
        panel = next
    }

    /** Whether [clip] has what [panel] changes. */
    fun fits(panel: EditorPanel, clip: Clip): Boolean = when (panel) {
        EditorPanel.Volume -> project?.hasSound(clip) == true
        EditorPanel.Speed -> clip.hasSpeed()
        EditorPanel.Motion, EditorPanel.Blend -> clip.isVisual() && clip.type != ClipType.Adjustment
        EditorPanel.Shape -> clip.type == ClipType.Shape
        EditorPanel.Color -> clip.takesEffects()
    }

    fun openStabilize() {
        val clip = selected ?: return
        if (clip.type != ClipType.Video) return viewModel.say(EditorMessage.NotAvailable)
        playing = false
        if (!clip.contains(state.playheadUs)) viewModel.seek(clip.startUs)
        board = EditorBoard.Stabilize
    }

    fun closeBoard() {
        board = null
        cropping = false
    }

    /** A keyframe of [target] at the playhead, or away with the one there (#21). */
    fun toggleKeyframe(target: KeyframeTarget) {
        val clip = selected ?: return
        playing = false
        viewModel.toggleKeyframe(clip.id, target)
    }

    /**
     * A finger starts to change [target]. Where that has keyframes, the change is for the moment
     * shown, so playing stops.
     */
    private fun holdStill(target: KeyframeTarget) {
        if (playing && selected?.isKeyed(target) == true) playing = false
    }

    /** The clips draw as the project has them again: no gesture is on any more. */
    fun dropLive() {
        liveTransform = null
        liveOpacity = null
        player.dropLive(project)
    }

    fun colorLive(clipId: String, grade: ColorGrade) {
        holdStill(KeyframeTarget.Color)
        player.setLiveColor(clipId, grade)
    }

    fun transformLive(clipId: String, transform: Transform) {
        holdStill(KeyframeTarget.Transform)
        liveTransform = transform
        player.setLiveTransform(clipId, transform)
    }

    fun opacityLive(clipId: String, opacity: Float) {
        holdStill(KeyframeTarget.Opacity)
        liveOpacity = opacity
        player.setLiveOpacity(clipId, opacity)
    }
}
