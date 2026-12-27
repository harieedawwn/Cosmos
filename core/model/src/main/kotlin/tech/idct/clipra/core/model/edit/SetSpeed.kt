package tech.idct.clipra.core.model.edit

import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.Speed
import tech.idct.clipra.core.model.SpeedCurve
import tech.idct.clipra.core.model.mediaTimeAt
import tech.idct.clipra.core.model.timelineAt

/**
 * Plays a clip at [speed] (#22): a constant speed or a ramp, forwards or reversed, with its pitch
 * kept. The clip's length follows from its media, and the clips after it on its layer (with
 * their linked partners) move to keep their places after it. Its linked captions keep every
 * word where it is heard (#309). A change that would put two clips of a layer on top of each
 * other is refused (#497).
 */
data class SetSpeed(val clipId: String, val speed: Speed) : EditCommand {
    override fun apply(project: Project): Project {
        val (layer, clip) = project.clipWithLayer(clipId)
        layer.requireUnlocked()
        // Only moving pictures and sound have a speed.
        val media =
            clip.source?.takeIf { clip.type == ClipType.Video || clip.type == ClipType.Audio }
                ?: throw EditRejected(EditRejected.Reason.OutOfRange)
        val span = media.outPointUs - media.inPointUs
        if (span <= 0) throw EditRejected(EditRejected.Reason.OutOfRange)
        // A new ramp runs over the whole clip, in steps for its length.
        val fresh = when {
            speed.ramp == null -> speed

            speed.ramp != clip.speed.ramp ->
                speed.copy(rampFrom = 0f, rampTo = 1f, rampSteps = SpeedCurve.stepsFor(span))

            speed.rampFrom == 0f && speed.rampTo == 1f ->
                speed.copy(rampSteps = SpeedCurve.stepsFor(span))

            else -> speed
        }
        val duration = SpeedCurve.timelineDuration(fresh, span).coerceAtLeast(MIN_CLIP_US)
        val delta = duration - clip.durationUs
        // A detached sound (#41), or the video it came from, keeps in step at the same speed.
        val together = listOf(clip) + project.inStep(clip)
        val ids = together.map { it.id }.toSet()
        val later = together.flatMap { piece ->
            val pieceLayer = project.clipWithLayer(piece.id).first.requireUnlocked()
            pieceLayer.clips.filter { it.startUs >= piece.endUs }.map { it.id }
        }.toSet()
        val changed = together.map { piece ->
            // Keyframes stay on the moment of the media they were put on (#21).
            piece.withKeyframesAt { time ->
                val played = SpeedCurve.forwardOffset(piece.speed, span, time)
                SpeedCurve.timelineOffset(fresh, span, played)
            }.copy(speed = fresh, durationUs = duration)
        }
        // The captions said in the clip (#309) go where their words play now. After a J or L
        // cut they stay with the detached sound, which keeps its speed.
        val partners = (together.flatMap { project.linkedPartners(it.id) }.toSet() - ids)
            .map { project.clipWithLayer(it).second }
        val apart = partners.any {
            it.type == ClipType.Audio && it.source?.mediaId == media.mediaId
        }
        val captions = partners
            .filter { !apart && it.type == ClipType.Caption && it.overlaps(clip) }
            .map { it.retimed(clip, changed.first()) }
        val withPartners = later + later.flatMap { project.linkedChain(it) } - ids -
            captions.map { it.id }.toSet()
        // Make room first when the clip gets longer; close up after when it gets shorter. A
        // longer clip can still land on a moved one, so it is placed like the captions (#497).
        return if (delta > 0) {
            project.shiftClips(withPartners, delta).placeClips(changed + captions)
        } else {
            changed.fold(project) { p, c -> p.replaceClip(c) }.placeClips(captions)
                .shiftClips(withPartners, delta)
        }
    }
}

/** This caption with every word where [after] plays the media [before] played under it. */
private fun Clip.retimed(before: Clip, after: Clip): Clip {
    fun moved(atUs: Long): Long {
        val media = before.mediaTimeAt(atUs - before.startUs) ?: return atUs
        return after.timelineAt(media) ?: atUs
    }
    val a = moved(startUs)
    val b = moved(endUs)
    val start = minOf(a, b)
    // A reversed clip says them last first.
    val words = caption?.words?.map { word ->
        val from = moved(startUs + word.startUs)
        val to = moved(startUs + word.endUs)
        word.copy(startUs = minOf(from, to) - start, endUs = maxOf(from, to) - start)
    }?.sortedBy { it.startUs }
    return copy(
        startUs = start,
        durationUs = (maxOf(a, b) - start).coerceAtLeast(1),
        caption = words?.let { caption?.copy(words = it) },
    )
}
