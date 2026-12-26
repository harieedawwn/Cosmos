package tech.idct.clipra.feature.editor.tools

import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.edit.takesEffects
import tech.idct.clipra.core.model.edit.takesFilters
import tech.idct.clipra.feature.editor.EditorCallbacks
import tech.idct.clipra.feature.editor.EditorMessage
import tech.idct.clipra.feature.editor.EditorTool
import tech.idct.clipra.feature.editor.R
import tech.idct.clipra.feature.editor.layers.isVisual
import tech.idct.clipra.feature.editor.panel.EditorPanel

private val ToolContext.visual get() = fits { it.isVisual() }

/** With nothing chosen a tool is there if any clip could use it. */
private fun ToolContext.fits(test: (Clip) -> Boolean): Boolean =
    clip?.let(test) ?: project.layers.any { layer -> layer.clips.any(test) }

/** Opens [panel] for the chosen layer, or chooses the one on top at the playhead first. */
private fun EditorCallbacks.panelFor(context: ToolContext, panel: EditorPanel) {
    if (context.clip == null) onEffect()
    onPanel(panel)
}
private val ToolContext.layer get() = layerId?.let { id -> project.layers.first { it.id == id } }

/**
 * The tools of Effect. They work on the chosen layer or, with none chosen, on the one on top at
 * the playhead; Shape adds one unless a shape is chosen.
 */
val EffectTools: List<EditTool> = listOf(
    EditTool("motion", R.string.editor_tool_motion, ClipraIcons.Motion, {
        visual
    }, EditorMessage.SelectPicture) {
        panelFor(it, EditorPanel.Motion)
    },
    EditTool("shape", R.string.editor_tool_shape, ClipraIcons.Shape) {
        if (it.clip?.type == ClipType.Shape) onPanel(EditorPanel.Shape) else onAddShape()
    },
    EditTool(
        "mask",
        R.string.editor_tool_mask,
        ClipraIcons.Mask,
        { fits { it.takesFilters() } },
        EditorMessage.SelectPicture,
    ) {
        if (it.clip == null) onEffect()
        onTool(EditorTool.Masks)
    },
    EditTool("blend", R.string.editor_tool_blend, ClipraIcons.Blend, {
        visual
    }, EditorMessage.SelectPicture) {
        panelFor(it, EditorPanel.Blend)
    },
    EditTool(
        "effect",
        R.string.editor_tool_effect,
        ClipraIcons.Sparkle,
        {
            fits { it.takesEffects() }
        },
        EditorMessage.SelectPicture,
    ) { panelFor(it, EditorPanel.Effects) },
    EditTool(
        "color",
        R.string.editor_tool_color,
        ClipraIcons.ThreeColors,
        {
            fits { it.takesEffects() }
        },
        EditorMessage.SelectPicture,
    ) { panelFor(it, EditorPanel.Color) },
    EditTool(
        "edit-text",
        R.string.editor_tool_edit_text,
        ClipraIcons.Text,
        { clip?.text != null },
        EditorMessage.SelectText,
    ) { onTool(EditorTool.Text) },
    EditTool(
        "hide",
        R.string.editor_tool_hide,
        ClipraIcons.Hidden,
        { clip?.isVisual() == true && layer?.hidden == false },
    ) { tools -> tools.layerId?.let { onHideLayer(it, true) } },
    EditTool("show", R.string.editor_tool_show, ClipraIcons.Visible, {
        layer?.hidden == true
    }, EditorMessage.NotAvailable) {
        it.layerId?.let { layer -> onHideLayer(layer, false) }
    },
    EditTool("lock", R.string.editor_tool_lock, ClipraIcons.Lock, { layer?.locked == false }) {
        it.layerId?.let { layer -> onLockLayer(layer, true) }
    },
    EditTool("unlock", R.string.editor_tool_unlock, ClipraIcons.Unlock, {
        layer?.locked == true
    }, EditorMessage.NotAvailable) {
        it.layerId?.let { layer -> onLockLayer(layer, false) }
    },
    EditTool("duplicate", R.string.editor_tool_duplicate, ClipraIcons.Duplicate, { clip != null }) {
        onDuplicate()
    },
    EditTool(
        "copy-look",
        R.string.editor_tool_copy_look,
        ClipraIcons.Eyedropper,
        { clip?.takesEffects() == true },
        EditorMessage.SelectPicture,
    ) { quick.onCopyLook() },
    EditTool("split", R.string.editor_tool_split, ClipraIcons.SplitClip, { clip != null }) {
        onSplit()
    },
    EditTool("delete", R.string.editor_tool_delete, ClipraIcons.Delete, { clip != null }) {
        onDelete()
    },
)
