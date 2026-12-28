package tech.idct.clipra.core.engine.render

import kotlin.math.abs

/** Which video clips show at a time and which come next, for [VideoPictures] to be ready for. */
internal object ComingUp {
    /** A clip, and when its picture is first needed: earlier than its start in a transition. */
    class Next(val clip: RenderClip, val fromUs: Long)

    /** The clips of [layer] with a picture on screen at [timeUs], both sides of a transition. */
    fun showing(layer: RenderLayer, timeUs: Long): List<RenderClip> {
        if (layer.hidden) return emptyList()
        val joined = layer.transitions.firstOrNull { it.isActiveAt(timeUs) }
        return layer.clips.filter {
            it.isActiveAt(timeUs) || it.id == joined?.fromClipId || it.id == joined?.toClipId
        }
    }

    /**
     * The video clips that show within [withinUs] after [timeUs] and need a decoder of their own by
     * then, the soonest first. One that goes on where an earlier clip of the same file ends needs
     * none: it takes over that clip's.
     */
    fun after(timeline: RenderTimeline, timeUs: Long, withinUs: Long): List<Next> {
        val shown = timeline.layers.flatMap { showing(it, timeUs) }.filter { it.isVideo }
        val next = timeline.layers.filterNot { it.hidden }.flatMap { layer ->
            layer.clips.filter { it.isVideo }.map { clip ->
                val joinedUs = layer.transitions.firstOrNull { it.toClipId == clip.id }?.startUs
                Next(clip, minOf(clip.startUs, joinedUs ?: clip.startUs))
            }
        }.filter { it.fromUs > timeUs && it.fromUs <= timeUs + withinUs && it.clip !in shown }
            .sortedBy { it.fromUs }
        val free = (shown + next.map { it.clip }).toMutableList()
        return next.filter { later ->
            val before = free.firstOrNull { goesOn(it, later) }
            if (before != null) free -= before
            before == null
        }
    }

    private val RenderClip.isVideo: Boolean get() = source is RenderSource.Video

    private fun goesOn(before: RenderClip, next: Next): Boolean {
        val clip = next.clip
        val from = before.source as RenderSource.Video
        val to = clip.source as RenderSource.Video
        return before.id != clip.id && from.path == to.path && before.endUs == next.fromUs &&
            !before.speed.reverse && !clip.speed.reverse &&
            abs(from.inPointUs + before.sourceSpanUs - to.inPointUs) <= SAME_PLACE_US
    }

    /** A few frames: decoded on to sooner than another decoder opens. */
    private const val SAME_PLACE_US = 100_000L
}
