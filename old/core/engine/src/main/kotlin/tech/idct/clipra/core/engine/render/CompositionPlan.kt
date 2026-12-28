package tech.idct.clipra.core.engine.render

import tech.idct.clipra.core.model.Keyframe
import tech.idct.clipra.core.model.Speed

/**
 * What the player plays, for telling whether an edit takes a new composition: its length, rate and
 * size, and the sounds. Two equal plans look the same to Media3 and sound the same; the pictures
 * are the compositor's own business ([LiveTimeline]).
 */
data class CompositionPlan(
    val width: Int,
    val height: Int,
    val frameRate: Int,
    val durationUs: Long,
    val canvas: CanvasClips.Clip?,
    /** The sounds of each layer that has any. */
    val sounds: List<List<PlannedSound>>,
)

/** One clip's sound, as `CompositionFactory` plays it. */
data class PlannedSound(
    val path: String,
    val inPointUs: Long,
    val spanUs: Long,
    val startUs: Long,
    val durationUs: Long,
    val speed: Speed,
    val volume: Float,
    val volumeKeyframes: List<Keyframe<Float>>,
    val fadeInUs: Long,
    val fadeOutUs: Long,
    val normalizeDb: Float,
    val ducks: List<RenderDuck>,
) {
    /** Whether [next] goes on where this ends, so that the two sound as one: a clip that was split. */
    fun runsInto(next: PlannedSound): Boolean = path == next.path &&
        startUs + durationUs == next.startUs && inPointUs + spanUs == next.inPointUs &&
        isPlain && next.isPlain && speed == next.speed && volume == next.volume &&
        normalizeDb == next.normalizeDb && fadeOutUs == 0L && next.fadeInUs == 0L

    private val isPlain: Boolean
        get() = speed.ramp == null && !speed.reverse && volumeKeyframes.isEmpty() && ducks.isEmpty()
}

/** The sounds with the pieces of a split clip put together again. */
internal fun List<PlannedSound>.joined(): List<PlannedSound> = fold(emptyList()) { done, next ->
    val last = done.lastOrNull()
    if (last == null || !last.runsInto(next)) return@fold done + next
    done.dropLast(1) + last.copy(
        spanUs = last.spanUs + next.spanUs,
        durationUs = last.durationUs + next.durationUs,
        fadeOutUs = next.fadeOutUs,
    )
}
