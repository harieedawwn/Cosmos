package tech.idct.clipra.feature.editor.mine

import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.edit.EditCommand
import tech.idct.clipra.core.model.edit.EditRejected
import tech.idct.clipra.core.model.edit.takesEffects

/**
 * Gives [to] the colours of [from], in place of its own; with [to] null, every clip
 * that can have them on the layers that aren't locked. One undo step either way.
 */
class PasteLook(private val from: String, private val to: String?) : EditCommand {
    override fun apply(project: Project): Project {
        val look = project.findClip(from)?.second
            ?: throw EditRejected(EditRejected.Reason.ClipNotFound)
        if (to != null) {
            val (layer, clip) = project.findClip(to)
                ?: throw EditRejected(EditRejected.Reason.ClipNotFound)
            if (layer.locked) throw EditRejected(EditRejected.Reason.LayerLocked)
            if (!clip.takesEffects()) throw EditRejected(EditRejected.Reason.ClipNotFound)
        }
        val pasted = { clip: Clip ->
            val here = if (to == null) clip.id != from && clip.takesEffects() else clip.id == to
            if (here) {
                clip.copy(color = look.color, colorKeyframes = look.colorKeyframes)
            } else {
                clip
            }
        }
        return project.copy(
            layers = project.layers.map { layer ->
                if (layer.locked) layer else layer.copy(clips = layer.clips.map(pasted))
            },
        )
    }
}
