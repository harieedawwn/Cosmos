package tech.idct.clipra.feature.editor

import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.core.model.edit.KeyframeTarget
import tech.idct.clipra.feature.editor.mine.QuickActions
import tech.idct.clipra.feature.editor.panel.EditorPanel
import tech.idct.clipra.feature.editor.timeline.TimelineActions
import tech.idct.clipra.feature.editor.voiceover.VoiceoverActions

/** Tools that open another feature's screen; the app connects them. */
enum class EditorTool {
    Audio,
    Text,
    Transitions,
    Captions,

    /** The project's captions (#45), when it has them. */
    CaptionsEdit,
    Transcript,
    Color,
    Cutout,
    Reframe,
    Masks,
    Layer,

    /** The Speed board (#22) for the selected clip. */
    Speed,

    /** The Animate board (#33) of the selected clip. */
    Animate,

    /** The Stabilize sheet (#54) of the selected video clip. */
    Stabilize,
}

/** Everything the editor screen can ask for. */
class EditorCallbacks(
    val onClose: () -> Unit,
    val onExport: () -> Unit,
    val onTool: (EditorTool) -> Unit,
    val onPlayPause: () -> Unit,
    val onUndo: () -> Unit,
    val onRedo: () -> Unit,
    val onPickVisual: () -> Unit,
    val onPickAudio: () -> Unit,
    val onPickReplacement: () -> Unit,
    val onSplit: () -> Unit,
    val onDuplicate: () -> Unit,
    val onDelete: () -> Unit,
    val onFreeze: () -> Unit,
    /** Plays the selected clip backwards, or forwards again (#22). */
    val onReverse: () -> Unit = {},
    val onExtract: () -> Unit,
    /** Linked (#184): unlinks the selected clip, or links it with the clip tapped next. */
    val onLinked: () -> Unit = {},
    val onLayers: () -> Unit,
    val onCrop: () -> Unit,
    val onDismissMessage: () -> Unit,
    val timeline: TimelineActions,
    /** Adds a keyframe to the selected clip at the playhead, or deletes the one there (#21). */
    val onKeyframe: (KeyframeTarget) -> Unit = {},
    /** Opens the voiceover panel (#41). */
    val onVoiceover: () -> Unit = {},
    /** Adds an adjustment clip (#23) at the playhead. */
    val onAddAdjustment: () -> Unit = {},
    val voiceover: VoiceoverActions = VoiceoverActions({}, {}, {}, {}),
    /** Cut left and Cut right (#293) on the selected clip, at the playhead. */
    val onCutLeft: () -> Unit = {},
    val onCutRight: () -> Unit = {},
    /** Moves the playhead by one frame, forward or back (#342). */
    val onStepFrame: (forward: Boolean) -> Unit = {},
    /** Moves a layer to [toIndex] (0 = L1), from the quick actions' Layer order (#293). */
    val onMoveLayer: (layerId: String, toIndex: Int) -> Unit = { _, _ -> },
    /** Copy, Cut and Paste of the selected clip (#340); Paste puts it at the playhead. */
    val onCopy: () -> Unit = {},
    val onCut: () -> Unit = {},
    val onPaste: () -> Unit = {},
    /** Opens Rename project (#421). */
    val onRename: () -> Unit = {},
    /** Picks videos and photos that land above the others, at the playhead. */
    val onPickLayer: () -> Unit = {},
    /** Opens a panel of the selected clip; null closes it. */
    val onPanel: (EditorPanel?) -> Unit = {},
    /** Cuts a clip where the playhead is or, if that is elsewhere, at a time on the clip. */
    val onSplitAt: (clipId: String, timeUs: Long) -> Unit = { _, _ -> },
    /** The Effect mode, for the selected clip or the one on top at the playhead. */
    val onEffect: () -> Unit = {},
    /** Adds a shape, chosen and with its panel open. */
    val onAddShape: () -> Unit = {},
    val onAddText: () -> Unit = {},
    /** Hides, mutes or locks a layer. */
    val onHideLayer: (layerId: String, Boolean) -> Unit = { _, _ -> },
    val onMuteLayer: (layerId: String, Boolean) -> Unit = { _, _ -> },
    val onLockLayer: (layerId: String, Boolean) -> Unit = { _, _ -> },
    /** The switch at the top: the same project, shown the other way. */
    val onMode: (CosmosMode) -> Unit = {},
    val quick: QuickActions = QuickActions(),
)

internal fun EditorMessage.textRes(): Int = when (this) {
    EditorMessage.LayerLocked -> R.string.editor_message_locked
    EditorMessage.NoRoom -> R.string.editor_message_no_room
    EditorMessage.CantSplitHere -> R.string.editor_message_out_of_range
    EditorMessage.NotAvailable -> R.string.editor_message_not_available
    EditorMessage.ImportFailed -> R.string.editor_message_import_failed
    EditorMessage.NoDecoder -> R.string.editor_message_no_decoder
    EditorMessage.NeedsPicture -> R.string.editor_message_needs_picture
    EditorMessage.NeedsCut -> R.string.editor_message_needs_cut
    EditorMessage.NeedsSound -> R.string.editor_message_needs_sound
    EditorMessage.SilentVideo -> R.string.editor_message_silent_video
    EditorMessage.NeedsMicrophone -> R.string.editor_message_needs_microphone
    EditorMessage.PickClipToLink -> R.string.editor_message_pick_link
    EditorMessage.Unlinked -> R.string.editor_message_unlinked
    EditorMessage.MicrophoneUnavailable -> R.string.editor_message_mic_unavailable
    EditorMessage.NotSaved -> R.string.editor_message_not_saved
    EditorMessage.OriginalMissing -> R.string.editor_message_original_missing
    EditorMessage.Relinked -> R.string.editor_message_relinked
    EditorMessage.RelinkWrongKind -> R.string.editor_message_relink_wrong_kind
    EditorMessage.SelectClip -> R.string.editor_message_select_clip
    EditorMessage.SelectPicture -> R.string.editor_message_select_picture
    EditorMessage.SelectSound -> R.string.editor_message_select_sound
    EditorMessage.SelectVideo -> R.string.editor_message_select_video
    EditorMessage.SelectMoving -> R.string.editor_message_select_moving
    EditorMessage.SelectText -> R.string.editor_message_select_text
    EditorMessage.SelectCaption -> R.string.editor_message_select_caption
    EditorMessage.CopyFirst -> R.string.editor_message_copy_first
}
