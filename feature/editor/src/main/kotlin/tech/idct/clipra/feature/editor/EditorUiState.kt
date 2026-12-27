package tech.idct.clipra.feature.editor

import kotlinx.coroutines.flow.first
import tech.idct.clipra.core.engine.media.Proxies
import tech.idct.clipra.core.model.MediaAsset
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.feature.editor.timeline.TimelineGeometry

/** What the editor shows. [project] is null while the project loads, or if it is gone. */
data class EditorUiState(
    val project: Project? = null,
    val loaded: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val selectedClipId: String? = null,
    val playheadUs: Long = 0,
    val dpPerSecond: Float = TimelineGeometry.DEFAULT_DP_PER_SECOND,
    /** Media whose original can't be read (#213): the export leaves their clips out. */
    val missingMedia: Set<String> = emptySet(),
    /** Of [missingMedia], those the preview still plays from their cached proxy. */
    val previewOnlyMedia: Set<String> = emptySet(),
    /** Proxies of the project's media are queued or being made (#217), as after a cache clear. */
    val makingProxies: Boolean = false,
    val importing: Boolean = false,
    /**
     * Media picked for Home's "Auto captions" (#231) brought sound: Auto captions opens next,
     * see [EditorViewModel.captionsOpened].
     */
    val captionsNext: Boolean = false,
    val message: EditorMessage? = null,
    /** What [message] is about, for one that names it, such as "HEVC 10-bit". */
    val messageAbout: String = "",
    /** Beat markers (#40): each clip's beats on the timeline, for clips that show them. */
    val beats: Map<String, List<Long>> = emptyMap(),
    /** The voiceover panel (#41), while it is open. */
    val voiceover: VoiceoverState? = null,
    /** The tablet toolbar's Snap and Ripple (#69): moves snap to cuts; deleting closes the gap. */
    val snap: Boolean = true,
    val ripple: Boolean = true,
    /** Linked (#184) was tapped on this clip, which has no links: the next clip tapped joins it. */
    val linkingFrom: String? = null,
    /**
     * A file picked for missing media (#216) that isn't the same file: the editor asks before
     * it takes the missing media's place.
     */
    val relinkCandidate: RelinkCandidate? = null,
    /** Copy or Cut (#340) kept a clip, which Paste puts at the playhead. */
    val canPaste: Boolean = false,
)

/**
 * A file picked for the missing media [mediaId] (#216) whose content differs: [refitted] of its
 * [clips] clips would play another part of it, since it is shorter.
 */
data class RelinkCandidate(
    val mediaId: String,
    val asset: MediaAsset,
    val refitted: Int,
    val clips: Int,
)

/**
 * The voiceover panel (#41): ready, recording (for how long, with the meter's last levels in
 * dBFS, oldest first), or placing what was recorded.
 */
data class VoiceoverState(
    val recording: Boolean = false,
    val elapsedUs: Long = 0,
    val levels: List<Float> = emptyList(),
    val saving: Boolean = false,
)

/** A short note for the user after an edit was refused or media couldn't be read. */
enum class EditorMessage {
    LayerLocked,
    NoRoom,
    CantSplitHere,
    NotAvailable,
    ImportFailed,

    /** The file is fine; this phone has no decoder for its kind of video. */
    NoDecoder,
    NeedsPicture,
    NeedsCut,
    NeedsSound,
    SilentVideo,
    NeedsMicrophone,
    MicrophoneUnavailable,

    /** Linked (#184) on a clip with no links: the clip tapped next is linked with it. */
    PickClipToLink,

    /** Linked on a linked clip: it moves and gets cut on its own now. */
    Unlinked,

    /** Edits couldn't be saved, as when the phone's storage is full; they are tried again. */
    NotSaved,

    /** The selected clip's original is gone (#213): it plays from its proxy, not in the export. */
    OriginalMissing,

    /** Missing media (#216) got its file back: its clips play again. */
    Relinked,

    /** The file picked for missing media is another kind of media (a photo for a video). */
    RelinkWrongKind,

    /** A command found by its name needs something chosen first. */
    SelectClip,
    SelectPicture,
    SelectSound,
    SelectVideo,
    SelectMoving,
    SelectText,
    SelectCaption,
    CopyFirst,
}
