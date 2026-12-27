package tech.idct.clipra.core.model.edit

import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.Curve
import tech.idct.clipra.core.model.KeyedProperties
import tech.idct.clipra.core.model.Keyframed
import tech.idct.clipra.core.model.Keyframes
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.hasSound
import tech.idct.clipra.core.model.keyed
import tech.idct.clipra.core.model.keyframeAt
import tech.idct.clipra.core.model.movedKeyframe
import tech.idct.clipra.core.model.retimed
import tech.idct.clipra.core.model.with
import tech.idct.clipra.core.model.withKeyframe
import kotlin.math.abs

/**
 * What a keyframe holds: one property of the clip, or [All] it has. A keyframe of all makes every
 * later change of the clip, whichever it is, one that moves.
 */
enum class KeyframeTarget { All, Transform, Opacity, Color, Volume, Mask }

/**
 * The keyframe button (#21): at [atUs] (timeline time), adds a keyframe holding what the clip
 * shows of [target] there, or deletes the one already there.
 */
data class ToggleKeyframe(val clipId: String, val atUs: Long, val target: KeyframeTarget) :
    EditCommand {
    override fun apply(project: Project): Project {
        val (layer, clip) = project.clipWithLayer(clipId)
        layer.requireUnlocked()
        val time = atUs - clip.startUs
        val properties = KeyedProperties.of(target).filter {
            it.isOn(clip) && (it.target != KeyframeTarget.Volume || project.hasSound(clip))
        }
        if (time !in 0..clip.durationUs || properties.isEmpty()) {
            throw EditRejected(EditRejected.Reason.OutOfRange)
        }
        val there = properties.any { property ->
            property.times(clip).any { abs(it - time) <= Keyframes.SNAP_US }
        }
        return project.replaceClip(
            properties.fold(clip) { edited, property ->
                if (there) property.without(edited, time) else property.held(edited, time)
            },
        )
    }
}

/** Moves the keyframes at [fromUs] to [toUs] (clip time, kept within the clip). */
data class MoveKeyframe(val clipId: String, val fromUs: Long, val toUs: Long) : EditCommand {
    override fun apply(project: Project): Project {
        val (layer, clip) = project.clipWithLayer(clipId)
        layer.requireUnlocked()
        val to = toUs.coerceIn(0, clip.durationUs)
        val moved = clip.copy(
            effects = clip.effects.map { it.with(it.keyed.movedKeyframe(fromUs, to)) },
        )
        return project.replaceClip(
            KeyedProperties.all.fold(moved) { edited, it -> it.moved(edited, fromUs, to) },
        )
    }
}

/** How the move from the keyframes at [atUs] (clip time) to the next ones goes. */
data class SetKeyframeCurve(val clipId: String, val atUs: Long, val curve: Curve) : EditCommand {
    override fun apply(project: Project): Project {
        val (layer, clip) = project.clipWithLayer(clipId)
        layer.requireUnlocked()
        fun <T> Keyframed<T>.curved() =
            keyframeAt(atUs)?.let { withKeyframe(it.timeUs, it.value, curve) } ?: this
        val curved = clip.copy(effects = clip.effects.map { it.with(it.keyed.curved()) })
        return project.replaceClip(
            KeyedProperties.all.fold(curved) { edited, it -> it.curved(edited, atUs, curve) },
        )
    }
}

/** Every keyframe [byUs] later in clip time: a trim or split keeps them on the timeline. */
internal fun Clip.withKeyframesShifted(byUs: Long): Clip = withKeyframesAt { it + byUs }

/** Every keyframe of the clip at the time [to] gives for its own, all in clip time. */
internal fun Clip.withKeyframesAt(to: (Long) -> Long): Clip {
    val effects = effects.map { it.with(it.keyed.retimed(to)) }
    return KeyedProperties.all.fold(copy(effects = effects)) { edited, it ->
        it.retimed(edited, to)
    }
}

/** [atUs] (timeline time) in the clip's own time, kept within it. */
internal fun Clip.clipTime(atUs: Long): Long = (atUs - startUs).coerceIn(0, durationUs)
