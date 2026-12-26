package tech.idct.clipra.feature.editor.tools

import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.edit.takesFilters
import tech.idct.clipra.feature.editor.EditorTool
import tech.idct.clipra.feature.editor.R
import tech.idct.clipra.feature.editor.hasSound
import tech.idct.clipra.feature.editor.hasSpeed
import tech.idct.clipra.feature.editor.layers.isVisual
import tech.idct.clipra.feature.editor.panel.EditorPanel
import tech.idct.clipra.feature.editor.track.isPicture

private fun ToolContext.on(fits: (Clip) -> Boolean): Boolean = clip?.let(fits) == true

private val ToolContext.picture get() = on { it.takesFilters() }
private val ToolContext.sound get() = on { project.hasSound(it) }
private val ToolContext.plays get() = on { it.hasSpeed() }
private val ToolContext.video get() = on { it.type == ClipType.Video }

/** The tools for a chosen clip, the ones used most first. */
val ClipTools: List<EditTool> = listOf(
    EditTool(
        "edit-text",
        R.string.editor_tool_edit_text,
        ClipraIcons.Text,
        { on { it.type == ClipType.Text || it.type == ClipType.TextCard } },
    ) { onTool(EditorTool.Text) },
    EditTool(
        "edit-captions",
        R.string.editor_tool_captions,
        ClipraIcons.Captions,
        { on { it.type == ClipType.Caption } },
    ) { onTool(EditorTool.Captions) },
    EditTool("split", R.string.editor_tool_split, ClipraIcons.SplitClip) { onSplit() },
    EditTool("speed", R.string.editor_tool_speed, ClipraIcons.Speed, { plays }) {
        onPanel(EditorPanel.Speed)
    },
    EditTool("volume", R.string.editor_tool_volume, ClipraIcons.Volume, { sound }) {
        onPanel(EditorPanel.Volume)
    },
    EditTool("color", R.string.editor_tool_color, ClipraIcons.ThreeColors, { picture }) {
        onTool(EditorTool.Color)
    },
    EditTool("effects", R.string.editor_tool_effects, ClipraIcons.Sparkle, { picture }) {
        onTool(EditorTool.Effects)
    },
    EditTool("delete", R.string.editor_tool_delete, ClipraIcons.Delete) { onDelete() },
    EditTool("cut-left", R.string.editor_tool_cut_left, ClipraIcons.CutLeft) { onCutLeft() },
    EditTool("cut-right", R.string.editor_tool_cut_right, ClipraIcons.CutRight) { onCutRight() },
    EditTool("filters", R.string.editor_tool_filters, ClipraIcons.Filters, { picture }) {
        onTool(EditorTool.Filters)
    },
    EditTool("extract", R.string.editor_tool_extract, ClipraIcons.ExtractSound, {
        video && sound
    }) {
        onExtract()
    },
    EditTool("audio", R.string.editor_tool_mix, ClipraIcons.Audio, { sound }) {
        onTool(EditorTool.Audio)
    },
    EditTool(
        "cutout",
        R.string.editor_tool_cutout,
        ClipraIcons.Cutout,
        { picture && on { it.source != null } },
    ) { onTool(EditorTool.Cutout) },
    EditTool(
        "animate",
        R.string.editor_tool_animate,
        ClipraIcons.Forward,
        { on { it.isVisual() && it.type != ClipType.Caption } },
    ) { onTool(EditorTool.Animate) },
    EditTool("crop", R.string.editor_tool_crop, ClipraIcons.Crop, { on { it.isPicture } }) {
        onCrop()
    },
    EditTool("mask", R.string.editor_tool_mask, ClipraIcons.Mask, { picture }) {
        onTool(EditorTool.Masks)
    },
    EditTool("blend", R.string.editor_tool_blend, ClipraIcons.Layers, { on { it.isVisual() } }) {
        onTool(EditorTool.Layer)
    },
    EditTool("stabilize", R.string.editor_tool_stabilize, ClipraIcons.Stabilize, { video }) {
        onTool(EditorTool.Stabilize)
    },
    EditTool("duplicate", R.string.editor_tool_duplicate, ClipraIcons.Duplicate) { onDuplicate() },
    EditTool("copy", R.string.editor_tool_copy, ClipraIcons.Copy) { onCopy() },
    EditTool("cut", R.string.editor_tool_cut, ClipraIcons.Cut) { onCut() },
    EditTool("paste", R.string.editor_tool_paste, ClipraIcons.Paste, { canPaste }) { onPaste() },
    EditTool(
        "replace",
        R.string.editor_tool_replace,
        ClipraIcons.Replace,
        { on { it.source != null && it.isPicture } },
    ) { onPickReplacement() },
    EditTool("freeze", R.string.editor_tool_freeze, ClipraIcons.Freeze, { video }) { onFreeze() },
    EditTool("reverse", R.string.editor_tool_reverse, ClipraIcons.Reverse, { plays }) {
        onReverse()
    },
    EditTool("linked", R.string.editor_tool_linked, ClipraIcons.Link) { onLinked() },
    EditTool(
        "layer-up",
        R.string.editor_layer_up,
        ClipraIcons.LayerUp,
        { layerIndex in 0 until project.layers.lastIndex },
    ) { tools -> tools.layerId?.let { onMoveLayer(it, tools.layerIndex + 1) } },
    EditTool("layer-down", R.string.editor_layer_down, ClipraIcons.LayerDown, { layerIndex > 0 }) {
        it.layerId?.let { layer -> onMoveLayer(layer, it.layerIndex - 1) }
    },
    EditTool("previous-frame", R.string.editor_previous_frame, ClipraIcons.SkipBack) {
        onStepFrame(false)
    },
    EditTool("next-frame", R.string.editor_next_frame, ClipraIcons.SkipForward) {
        onStepFrame(true)
    },
)
