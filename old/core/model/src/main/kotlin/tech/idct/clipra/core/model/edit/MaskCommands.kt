package tech.idct.clipra.core.model.edit

import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Covers
import tech.idct.clipra.core.model.Effect
import tech.idct.clipra.core.model.Keyframes
import tech.idct.clipra.core.model.Mask
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.changed
import tech.idct.clipra.core.model.maskKeyframed
import tech.idct.clipra.core.model.withParam
import tech.idct.clipra.core.model.withStrength

/**
 * Clips that take a grade and a mask with the screens' tools: videos and photos, and adjustment
 * clips (#23), which apply them to the layers below.
 */
fun Clip.takesFilters(): Boolean =
    type == ClipType.Video || type == ClipType.Photo || type == ClipType.Adjustment

/** Clips that can have colours of their own: everything drawn but captions. */
fun Clip.takesEffects(): Boolean = type != ClipType.Audio && type != ClipType.Caption

/** The clip hiding with [type] and nothing else; a cover it already has keeps its settings. */
internal fun Clip.covered(type: String): Clip {
    require(type in Covers.all) { "Unknown cover $type" }
    val cover = effects.firstOrNull { it.type == type } ?: Effect(type, Covers.STRENGTH)
    return copy(effects = listOf(cover.copy(enabled = true)))
}

/**
 * Sets a clip's mask (#27) and, with [cover], what it hides with: a new one starts at full
 * strength (#239), one the clip already has keeps its settings. No mask, no cover.
 */
data class SetMask(
    val clipId: String,
    val mask: Mask?,
    val cover: String? = null,
    /** On a mask with keyframes, the timeline time whose keyframe this sets (#21). */
    val atUs: Long? = null,
) : EditCommand {
    override fun apply(project: Project): Project {
        val (layer, clip) = project.clipWithLayer(clipId)
        layer.requireUnlocked()
        val covered = if (cover != null) clip.covered(cover) else clip
        val keyed = clip.maskKeyframed
        // Removing the mask removes its keyframes; an animated mask keeps animating.
        val updated = when {
            mask == null -> clip.copy(
                mask = null,
                maskKeyframes = emptyList(),
                effects = emptyList(),
            )

            atUs == null || keyed == null || keyed.keyframes.isEmpty() ->
                covered.copy(mask = mask)

            else -> {
                val set = keyed.changed(clip.clipTime(atUs), mask, Keyframes::mask)
                covered.copy(mask = set.value, maskKeyframes = set.keyframes)
            }
        }
        return project.replaceClip(updated)
    }
}

/** Sets the strength (0 to 1) of what the clip's mask hides with. */
data class SetCoverStrength(val clipId: String, val strength: Float) : EditCommand {
    override fun apply(project: Project): Project =
        project.withCover(clipId) { it.withStrength(strength) }
}

/** Sets parameter [key] of what the clip's mask hides with, such as Mosaic's block size. */
data class SetCoverParam(val clipId: String, val key: String, val value: Float) : EditCommand {
    override fun apply(project: Project): Project =
        project.withCover(clipId) { it.withParam(key, value) }
}

private fun Project.withCover(clipId: String, change: (Effect) -> Effect): Project {
    val (layer, clip) = clipWithLayer(clipId)
    layer.requireUnlocked()
    if (clip.effects.isEmpty()) throw EditRejected(EditRejected.Reason.OutOfRange)
    return replaceClip(clip.copy(effects = clip.effects.map(change)))
}
