package tech.idct.clipra.core.model.edit

import tech.idct.clipra.core.model.EffectValues
import tech.idct.clipra.core.model.Keyframes
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.at
import tech.idct.clipra.core.model.keyed
import tech.idct.clipra.core.model.keyframeAt
import tech.idct.clipra.core.model.set
import tech.idct.clipra.core.model.with
import tech.idct.clipra.core.model.withKeyframe
import tech.idct.clipra.core.model.withoutKeyframe

/**
 * Sets the effect at [index] to [values]: as a whole while it has no keyframes, else at [atUs]
 * (timeline time), where it gets a keyframe if there is none.
 */
data class SetEffectValues(
    val clipId: String,
    val index: Int,
    val values: EffectValues,
    val atUs: Long,
) : EditCommand {
    override fun apply(project: Project): Project {
        val clip = project.stackOf(clipId)
        clip.requireEffect(index)
        val time = (atUs - clip.startUs).coerceIn(0, clip.durationUs)
        val held = values.copy(strength = values.strength.coerceIn(0f, 1f))
        val stack = clip.effects.toMutableList()
        stack[index] = stack[index].let { it.with(it.keyed.set(time, held)) }
        return project.replaceClip(clip.copy(effects = stack))
    }
}

/** Adds a keyframe to the effect at [index] at [atUs] (timeline time), or removes the one there. */
data class ToggleEffectKeyframe(val clipId: String, val index: Int, val atUs: Long) :
    EditCommand {
    override fun apply(project: Project): Project {
        val clip = project.stackOf(clipId)
        clip.requireEffect(index)
        val time = atUs - clip.startUs
        if (time !in 0..clip.durationUs) throw EditRejected(EditRejected.Reason.OutOfRange)
        val stack = clip.effects.toMutableList()
        val keyed = stack[index].keyed
        val toggled = if (keyed.keyframeAt(time) != null) {
            keyed.withoutKeyframe(time)
        } else {
            keyed.withKeyframe(time, keyed.at(time, Keyframes::effect))
        }
        stack[index] = stack[index].with(toggled)
        return project.replaceClip(clip.copy(effects = stack))
    }
}
