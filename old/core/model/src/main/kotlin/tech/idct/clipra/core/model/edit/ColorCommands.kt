package tech.idct.clipra.core.model.edit

import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ColorGrade
import tech.idct.clipra.core.model.Keyframed
import tech.idct.clipra.core.model.Keyframes
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.changed
import tech.idct.clipra.core.model.colorKeyframed
import tech.idct.clipra.core.model.withColor

/**
 * Grades a picture clip (#28); null takes the grade away with its keyframes. At [atUs] (timeline
 * time) on a clip whose colours have keyframes, it goes into the keyframe there, added if there
 * is none; without [atUs] the whole clip gets the one grade. The LUT is always the whole clip's.
 */
data class SetColor(val clipId: String, val grade: ColorGrade?, val atUs: Long? = null) :
    EditCommand {
    override fun apply(project: Project): Project {
        val (layer, clip) = project.clipWithLayer(clipId)
        layer.requireUnlocked()
        if (!clip.takesEffects()) throw EditRejected(EditRejected.Reason.OutOfRange)
        if (grade == null || atUs == null) {
            return project.replaceClip(clip.withColor(Keyframed(grade ?: ColorGrade())))
        }
        val keyed = clip.colorKeyframed.changed(clip.clipTime(atUs), grade, Keyframes::color)
        return project.replaceClip(
            clip.withColor(
                keyed.copy(
                    value = keyed.value.copy(lut = grade.lut),
                    keyframes = keyed.keyframes.map {
                        it.copy(value = it.value.copy(lut = grade.lut))
                    },
                ),
            ),
        )
    }
}

/**
 * Paste to other clips (#28): gives every picture clip on an unlocked layer the grade of
 * [fromClipId], in one undo step.
 */
data class PasteColor(val fromClipId: String) : EditCommand {
    override fun apply(project: Project): Project {
        val (_, from) = project.clipWithLayer(fromClipId)
        val pasted = { clip: Clip ->
            if (clip.id != fromClipId &&
                clip.takesFilters()
            ) {
                clip.withColor(from.colorKeyframed)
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

    companion object {
        /** The clips [PasteColor] from [fromClipId] would grade. */
        fun targets(project: Project, fromClipId: String): Int = project.layers
            .filter { !it.locked }
            .sumOf { layer -> layer.clips.count { it.id != fromClipId && it.takesFilters() } }
    }
}
