package tech.idct.clipra.core.model.edit

import tech.idct.clipra.core.model.AudioSettings
import tech.idct.clipra.core.model.BlendMode
import tech.idct.clipra.core.model.Keyframes
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.Transform
import tech.idct.clipra.core.model.changed
import tech.idct.clipra.core.model.volumeKeyframed
import tech.idct.clipra.core.model.withVolume

/**
 * Sets where a clip sits in the frame (#19). At [atUs] (timeline time) on an animated clip, it
 * sets the keyframe there, adding one if needed (#21).
 */
data class SetTransform(val clipId: String, val transform: Transform, val atUs: Long? = null) :
    EditCommand {
    override fun apply(project: Project): Project {
        val (layer, clip) = project.clipWithLayer(clipId)
        layer.requireUnlocked()
        val keyed = if (atUs == null) {
            clip.transform.copy(value = transform)
        } else {
            clip.transform.changed(clip.clipTime(atUs), transform, Keyframes::transform)
        }
        return project.replaceClip(clip.copy(transform = keyed))
    }
}

/**
 * Sets how a clip blends with the layers below it and its opacity, 0 to 1 (#20). At [atUs]
 * (timeline time) on an animated clip, the opacity goes into the keyframe there (#21).
 */
data class SetBlend(
    val clipId: String,
    val blend: BlendMode,
    val opacity: Float,
    val atUs: Long? = null,
) : EditCommand {
    override fun apply(project: Project): Project {
        val (layer, clip) = project.clipWithLayer(clipId)
        layer.requireUnlocked()
        val value = opacity.coerceIn(0f, 1f)
        val keyed = if (atUs == null) {
            clip.opacity.copy(value = value)
        } else {
            clip.opacity.changed(clip.clipTime(atUs), value, Keyframes::opacity)
        }
        return project.replaceClip(clip.copy(blend = blend, opacity = keyed))
    }
}

/**
 * Sets a clip's volume, 0 to 2 (#36). At [atUs] (timeline time) on a clip whose volume has
 * keyframes, it goes into the keyframe there, added if there is none.
 */
data class SetVolume(val clipId: String, val volume: Float, val atUs: Long) : EditCommand {
    override fun apply(project: Project): Project {
        val (layer, clip) = project.clipWithLayer(clipId)
        layer.requireUnlocked()
        val keyed = clip.volumeKeyframed
            .changed(clip.clipTime(atUs), volume.coerceIn(0f, 2f), Keyframes::volume)
        return project.replaceClip(clip.withVolume(keyed))
    }
}

/**
 * Sets a clip's volume (0 to 2), fades and other sound settings (#36). A volume with keyframes
 * keeps them; [SetVolume] changes those.
 */
data class SetAudio(val clipId: String, val audio: AudioSettings) : EditCommand {
    override fun apply(project: Project): Project {
        val (layer, clip) = project.clipWithLayer(clipId)
        layer.requireUnlocked()
        val fitted = audio.copy(
            volume = audio.volume.coerceIn(0f, 2f),
            fadeInUs = audio.fadeInUs.coerceIn(0, clip.durationUs),
            fadeOutUs = audio.fadeOutUs.coerceIn(0, clip.durationUs),
            voiceCleanup = audio.voiceCleanup?.let {
                it.copy(strength = it.strength.coerceIn(0f, 1f))
            },
        )
        return project.replaceClip(clip.copy(audio = fitted))
    }
}
