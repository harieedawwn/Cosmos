package tech.idct.clipra.feature.editor.tools

import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.model.Transitions
import tech.idct.clipra.feature.editor.EditorMessage
import tech.idct.clipra.feature.editor.EditorTool
import tech.idct.clipra.feature.editor.R

private val paste =
    EditTool("paste", R.string.editor_tool_paste, ClipraIcons.Paste, {
        canPaste
    }, EditorMessage.CopyFirst) {
        onPaste()
    }
private val transcript =
    EditTool("transcript", R.string.editor_tool_transcript, ClipraIcons.EditByText) {
        onTool(EditorTool.Transcript)
    }

/** The six tools of the tray, in their order, each with what it opens. */
val ToolGroups: List<ToolGroup> = listOf(
    ToolGroup(
        "cut",
        R.string.editor_group_cut,
        ClipraIcons.Split,
        listOf(
            EditTool("split", R.string.editor_tool_split, ClipraIcons.SplitClip) { onSplit() },
            paste,
            EditTool("previous-frame", R.string.editor_previous_frame, ClipraIcons.SkipBack) {
                onStepFrame(false)
            },
            EditTool("next-frame", R.string.editor_next_frame, ClipraIcons.SkipForward) {
                onStepFrame(true)
            },
            transcript,
            EditTool("reframe", R.string.editor_tool_reframe, ClipraIcons.Reframe) {
                onTool(EditorTool.Reframe)
            },
            EditTool("rename", R.string.editor_rename, ClipraIcons.Edit) { onRename() },
        ),
    ),
    ToolGroup(
        "audio",
        R.string.editor_tool_audio,
        ClipraIcons.Music,
        listOf(
            EditTool("add-audio", R.string.editor_add_audio, ClipraIcons.Music) { onPickAudio() },
            EditTool("add-voiceover", R.string.editor_add_voiceover, ClipraIcons.Microphone) {
                onVoiceover()
            },
            EditTool("mix", R.string.editor_tool_mix, ClipraIcons.Audio, {
                project.hasSound
            }, EditorMessage.NeedsSound) {
                onTool(EditorTool.Audio)
            },
        ),
    ),
    ToolGroup(
        "text",
        R.string.editor_tool_text,
        ClipraIcons.Text,
        listOf(
            EditTool("add-text", R.string.editor_tool_add_text, ClipraIcons.Text) {
                onTool(EditorTool.Text)
            },
            EditTool("captions", R.string.editor_tool_captions, ClipraIcons.Captions) {
                onTool(EditorTool.Captions)
            },
            transcript,
        ),
    ),
    ToolGroup(
        "layer",
        R.string.editor_tool_layer,
        ClipraIcons.Layers,
        listOf(
            EditTool("add-layer", R.string.editor_add_visual, ClipraIcons.Image) { onPickLayer() },
            EditTool("layers", R.string.editor_tool_layers, ClipraIcons.Layers) { onLayers() },
            EditTool("add-adjustment", R.string.editor_add_adjustment, ClipraIcons.Settings) {
                onAddAdjustment()
            },
            EditTool("cutout", R.string.editor_tool_cutout, ClipraIcons.Cutout) {
                onTool(EditorTool.Cutout)
            },
            EditTool("masks", R.string.editor_tool_mask, ClipraIcons.Mask) {
                onTool(EditorTool.Masks)
            },
        ),
    ),
    ToolGroup(
        "color",
        R.string.editor_tool_color,
        ClipraIcons.ThreeColors,
        listOf(
            EditTool("grade", R.string.editor_tool_grade, ClipraIcons.Color) {
                onTool(EditorTool.Color)
            },
        ),
    ),
    ToolGroup(
        "transition",
        R.string.editor_tool_transitions,
        ClipraIcons.Transition,
        listOf(
            EditTool("dissolve", R.string.editor_transition_dissolve, ClipraIcons.Blend) {
                quick.onTransition(Transitions.DISSOLVE)
            },
            EditTool("fade-black", R.string.editor_transition_fade_black, ClipraIcons.Transition) {
                quick.onTransition(Transitions.FADE_BLACK)
            },
            EditTool("no-transition", R.string.editor_transition_none, ClipraIcons.MaskNone) {
                quick.onTransition(null)
            },
            EditTool("transitions", R.string.editor_transition_length, ClipraIcons.Speed) {
                onTool(EditorTool.Transitions)
            },
        ),
    ),
)
