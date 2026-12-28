package tech.idct.clipra.core.model.edit

import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.ShapeSpec

/** Adds shape [clip] on a layer of its own over everything. */
data class AddShape(val clip: Clip, private val newLayerId: () -> String = ::randomId) :
    EditCommand {
    override fun apply(project: Project): Project {
        require(clip.type == ClipType.Shape && clip.shape != null)
        return AddClip(clip, LayerTarget.NewOnTop(newLayerId())).apply(project)
    }
}

/** Changes a shape's kind, size, fill or stroke. */
data class SetShape(val clipId: String, val spec: ShapeSpec) : EditCommand {
    override fun apply(project: Project): Project {
        val (layer, clip) = project.clipWithLayer(clipId)
        layer.requireUnlocked()
        if (clip.type != ClipType.Shape) throw EditRejected(EditRejected.Reason.OutOfRange)
        return project.replaceClip(clip.copy(shape = spec))
    }
}
