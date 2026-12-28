package tech.idct.clipra.core.model

import tech.idct.clipra.core.model.edit.KeyframeTarget
import tech.idct.clipra.core.model.edit.takesEffects

/**
 * One value of a clip that can have keyframes (#21). What adds, moves, curves and shifts
 * keyframes, and what marks them on the timeline, goes through [KeyedProperties]: a new value to
 * animate is a line there.
 */
class KeyedProperty<T>(
    val target: KeyframeTarget,
    /** The clip's value with its keyframes; null for a clip that has no such value. */
    private val read: (Clip) -> Keyframed<T>?,
    private val write: Clip.(Keyframed<T>) -> Clip,
    private val lerp: (T, T, Float) -> T,
) {
    fun isOn(clip: Clip): Boolean = read(clip) != null

    /** Where [clip] has keyframes of this, in clip time. */
    fun times(clip: Clip): List<Long> = read(clip)?.keyframes?.map { it.timeUs }.orEmpty()

    /** [clip] with a keyframe at [timeUs] that holds what the clip shows there. */
    fun held(clip: Clip, timeUs: Long): Clip =
        changed(clip) { it.withKeyframe(timeUs, it.at(timeUs, lerp)) }

    fun without(clip: Clip, timeUs: Long): Clip = changed(clip) { it.withoutKeyframe(timeUs) }

    fun moved(clip: Clip, fromUs: Long, toUs: Long): Clip =
        changed(clip) { it.movedKeyframe(fromUs, toUs) }

    fun curved(clip: Clip, timeUs: Long, curve: Curve): Clip = changed(clip) { keyed ->
        keyed.keyframeAt(timeUs)?.let { keyed.withKeyframe(it.timeUs, it.value, curve) } ?: keyed
    }

    /** Every keyframe at the time [to] gives for its own. */
    fun retimed(clip: Clip, to: (Long) -> Long): Clip = changed(clip) { it.retimed(to) }

    private fun changed(clip: Clip, change: (Keyframed<T>) -> Keyframed<T>): Clip {
        val keyed = read(clip) ?: return clip
        val next = change(keyed)
        return if (next == keyed) clip else clip.write(next)
    }
}

object KeyedProperties {
    val all: List<KeyedProperty<*>> = listOf(
        KeyedProperty(
            KeyframeTarget.Transform,
            { clip -> clip.transform.takeIf { clip.isPlaced } },
            { copy(transform = it) },
            Keyframes::transform,
        ),
        KeyedProperty(
            KeyframeTarget.Opacity,
            { clip -> clip.opacity.takeIf { clip.type != ClipType.Audio } },
            { copy(opacity = it) },
            Keyframes::opacity,
        ),
        KeyedProperty(
            KeyframeTarget.Color,
            { clip -> clip.colorKeyframed.takeIf { clip.takesEffects() } },
            Clip::withColor,
            Keyframes::color,
        ),
        KeyedProperty(
            KeyframeTarget.Volume,
            { clip -> clip.volumeKeyframed.takeIf { clip.playsSound } },
            Clip::withVolume,
            Keyframes::volume,
        ),
        KeyedProperty(
            KeyframeTarget.Mask,
            { it.maskKeyframed },
            Clip::withMask,
            Keyframes::mask,
        ),
    )

    /** What [target] keys: one property, or all of them. */
    fun of(target: KeyframeTarget): List<KeyedProperty<*>> =
        if (target == KeyframeTarget.All) all else all.filter { it.target == target }
}

/** Where the clip has keyframes of [target], in clip time and in order, inside the clip only. */
fun Clip.keyframeTimes(target: KeyframeTarget): List<Long> =
    KeyedProperties.of(target).flatMap { it.times(this) }
        .filter { it in 0..durationUs }.distinct().sorted()

/** Whether [target] of the clip changes with keyframes. */
fun Clip.isKeyed(target: KeyframeTarget): Boolean =
    KeyedProperties.of(target).any { it.times(this).isNotEmpty() }

/** A sound, or a video that came with one. */
fun Project.hasSound(clip: Clip): Boolean = clip.type == ClipType.Audio ||
    (clip.type == ClipType.Video && clip.source?.let { asset(it.mediaId) }?.hasAudio == true)

/** Whether it has a place in the frame; sound has none, and an adjustment clip covers it all. */
private val Clip.isPlaced get() = type != ClipType.Audio && type != ClipType.Adjustment

private val Clip.playsSound get() = type == ClipType.Audio || type == ClipType.Video

/** The clip's grade with its keyframes; a neutral one where it has none. */
val Clip.colorKeyframed: Keyframed<ColorGrade>
    get() = Keyframed(color ?: ColorGrade(), colorKeyframes)

/** The clip's volume, 0 to 2, with its keyframes. */
val Clip.volumeKeyframed: Keyframed<Float> get() = Keyframed(audio.volume, volumeKeyframes)

/** The clip's grade at [clipTimeUs], its keyframes applied. */
fun Clip.colorAt(clipTimeUs: Long): ColorGrade = colorKeyframed.at(clipTimeUs, Keyframes::color)

/** The clip's volume at [clipTimeUs], its keyframes applied, before its fades. */
fun Clip.volumeAt(clipTimeUs: Long): Float = volumeKeyframed.at(clipTimeUs, Keyframes::volume)

/** Whether the clip is turned all the way down from start to end. */
val Clip.isSilent: Boolean
    get() = if (volumeKeyframes.isEmpty()) {
        audio.volume <= 0f
    } else {
        volumeKeyframes.all { it.value <= 0f }
    }

/** The LUT the clip is graded with, by id: one for the whole clip, only its strength is keyed. */
val Clip.lut: String? get() = color?.lut ?: colorKeyframes.firstNotNullOfOrNull { it.value.lut }

internal fun Clip.withColor(keyed: Keyframed<ColorGrade>) =
    copy(color = keyed.value.takeIf { !it.isNeutral }, colorKeyframes = keyed.keyframes)

internal fun Clip.withVolume(keyed: Keyframed<Float>) =
    copy(audio = audio.copy(volume = keyed.value), volumeKeyframes = keyed.keyframes)

internal fun Clip.withMask(keyed: Keyframed<Mask>) =
    copy(mask = keyed.value, maskKeyframes = keyed.keyframes)
