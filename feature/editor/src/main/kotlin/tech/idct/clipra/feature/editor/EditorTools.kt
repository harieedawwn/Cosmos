package tech.idct.clipra.feature.editor

import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Cut
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.cuts
import tech.idct.clipra.core.model.edit.takesFilters
import tech.idct.clipra.feature.editor.layers.LayerTab
import tech.idct.clipra.feature.editor.layers.isVisual
import tech.idct.clipra.feature.editor.mine.noteUse
import kotlin.math.abs

/** Opens [tool] for what is selected, or for what is under the playhead. */
internal fun EditorHost.open(tool: EditorTool) {
    val project = project ?: return
    val now = state.playheadUs
    val selected = selected
    if (tool in OnClip) noteUse(tool.name)
    when (tool) {
        EditorTool.Layer -> openLayers(LayerTab.Blend, false)

        EditorTool.Animate -> if (selected?.isVisual() == true &&
            selected.type != ClipType.Caption
        ) {
            playing = false
            board = EditorBoard.Animate
        } else {
            viewModel.say(EditorMessage.NotAvailable)
        }

        EditorTool.Speed -> if (selected?.hasSpeed() == true) {
            playing = false
            board = EditorBoard.Speed
        } else {
            viewModel.say(EditorMessage.NotAvailable)
        }

        EditorTool.Stabilize -> if (selected == null) {
            viewModel.say(EditorMessage.NotAvailable)
        } else {
            openStabilize()
        }

        EditorTool.Filters,
        EditorTool.Masks,
        EditorTool.Color,
        EditorTool.Effects,
        EditorTool.Cutout,
        -> openPictureTool(tool, project, now)

        EditorTool.Text -> openText(project, now)

        EditorTool.Audio -> openAudio(project, now)

        EditorTool.Transitions -> {
            // The cut at either end of the selected clip, or the one nearest the playhead.
            val cuts = project.cuts()
            val near = { cut: Cut -> abs(cut.timeUs - now) }
            val cut = selected?.let { clip ->
                cuts.filter { it.from.id == clip.id || it.to.id == clip.id }.minByOrNull(near)
            } ?: cuts.minByOrNull(near)
            if (cut == null) viewModel.say(EditorMessage.NeedsCut) else openTransition(cut)
        }

        EditorTool.Captions -> {
            playing = false
            val captioned = project.layers.any { layer ->
                layer.clips.any { it.type == ClipType.Caption }
            }
            val open = if (captioned) EditorTool.CaptionsEdit else EditorTool.Captions
            actions.onTool(open, ToolTarget(project.id, null, now))
        }

        else -> actions.onTool(tool, ToolTarget(project.id, null, now))
    }
}

/** The screens that change the chosen clip, which a double tap on one like it opens again. */
private val OnClip = setOf(
    EditorTool.Text,
    EditorTool.Filters,
    EditorTool.Color,
    EditorTool.Cutout,
    EditorTool.Masks,
    EditorTool.Speed,
    EditorTool.Effects,
    EditorTool.Animate,
    EditorTool.Audio,
)

/** The transition at [cut], as from its marker on the timeline. */
internal fun EditorHost.openTransition(cut: Cut) {
    val project = project ?: return
    playing = false
    actions.onTool(EditorTool.Transitions, ToolTarget(project.id, cut.from.id, cut.timeUs))
}

private fun EditorHost.openPictureTool(tool: EditorTool, project: Project, now: Long) {
    // The selected clip, or the one on top at the playhead. A cutout needs a picture of its own;
    // adjustment clips (#23) have none.
    val fits = { c: Clip -> c.takesFilters() && (tool != EditorTool.Cutout || c.source != null) }
    val clip = project.forTool(selected, now, fits)
    if (clip == null) return viewModel.say(EditorMessage.NeedsPicture)
    playing = false
    val playhead = if (clip.contains(now)) now else clip.startUs
    actions.onTool(tool, ToolTarget(project.id, clip.id, playhead))
}

private fun EditorHost.openText(project: Project, now: Long) {
    playing = false
    val clipId = selected?.takeIf { it.type == ClipType.Text || it.type == ClipType.TextCard }?.id
        ?: viewModel.addText(newText) ?: return
    val clip = project.findClip(clipId)?.second
    val playhead = clip?.takeIf { !it.contains(now) }?.startUs ?: now
    actions.onTool(EditorTool.Text, ToolTarget(project.id, clipId, playhead))
}

private fun EditorHost.openAudio(project: Project, now: Long) {
    val clip = project.forTool(selected, now) { project.hasSound(it) }
        ?: return viewModel.say(EditorMessage.NeedsSound)
    playing = false
    actions.onTool(EditorTool.Audio, ToolTarget(project.id, clip.id, now))
}

/** The clip a tool works on: the selected one, or the one on top at the playhead, or any. */
private fun Project.forTool(selected: Clip?, now: Long, fits: (Clip) -> Boolean): Clip? =
    selected?.takeIf(fits)
        ?: layers.reversed().flatMap { it.clips }.firstOrNull { fits(it) && it.contains(now) }
        ?: layers.flatMap { it.clips }.firstOrNull(fits)

/** A sound, or a video that came with one. */
internal fun Project.hasSound(clip: Clip): Boolean = clip.type == ClipType.Audio ||
    (clip.type == ClipType.Video && clip.source?.let { asset(it.mediaId) }?.hasAudio == true)

/** Video and sound play at a speed (#22); stills, text and held frames don't. */
internal fun Clip.hasSpeed(): Boolean = (type == ClipType.Video || type == ClipType.Audio) &&
    source != null && (speed.rate > 0 || speed.ramp != null)
