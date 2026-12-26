package tech.idct.clipra.feature.editor.track

/** What lies under a finger on the timeline. */
sealed interface TrackHit {
    data class Trim(val clip: TrackClip, val grab: Grab) : TrackHit

    data class Grip(val clip: TrackClip) : TrackHit

    data class Transition(val clip: TrackClip) : TrackHit

    /** A keyframe of the chosen clip, or of any other. */
    data class Keyframe(val clip: TrackClip, val timeUs: Long) : TrackHit

    /** The words "missing media" on a clip. */
    data class Missing(val clip: TrackClip) : TrackHit

    data class OnClip(val clip: TrackClip) : TrackHit

    data object Nothing : TrackHit
}

/**
 * What is under [x], [y] (dp in the view). The chosen clip's handles come first and reach well
 * outside it, so they can be caught with a thumb; its grip next; then what is drawn on clips.
 */
fun TrackModel.hit(x: Float, y: Float, state: TrackState, selectedId: String?): TrackHit {
    val under = y - TrackModel.RULER + state.scroll
    if (y < TrackModel.RULER) return TrackHit.Nothing
    clip(selectedId)?.let { chosen ->
        val row = rows[chosen.row]
        if (!row.locked && under in row.top - REACH_Y..row.bottom + REACH_Y) {
            val left = state.x(chosen.clip.startUs)
            val right = state.x(chosen.clip.endUs)
            val inside = minOf(HANDLE_IN, (right - left) / 4)
            if (x >= left - HANDLE_OUT && x < left + inside) {
                return TrackHit.Trim(chosen, Grab.TrimStart)
            }
            if (x > right - inside && x <= right + HANDLE_OUT) {
                return TrackHit.Trim(chosen, Grab.TrimEnd)
            }
            val grip = gripX(state, chosen)
            val onGrip = if (grip == null) x in left..right else x in grip - GRIP..grip + GRIP
            if (onGrip && under in row.top..row.bottom) return TrackHit.Grip(chosen)
        }
    }
    val row = rowAt(under) ?: return TrackHit.Nothing
    row.clips.firstOrNull { track ->
        track.transition && x in state.x(track.clip.endUs) - CUT..state.x(track.clip.endUs) + CUT
    }?.let { return TrackHit.Transition(it) }
    val time = state.time(x)
    val clip = row.clips.firstOrNull { time >= it.clip.startUs && time < it.clip.endUs }
        ?: return TrackHit.Nothing
    if (under > row.bottom - KEYFRAME_Y) {
        clip.keyframesUs.minByOrNull { kotlin.math.abs(it - time) }
            ?.takeIf { state.width(kotlin.math.abs(it - time)) <= KEYFRAME_X }
            ?.let { return TrackHit.Keyframe(clip, it) }
    }
    return if (clip.missing) TrackHit.Missing(clip) else TrackHit.OnClip(clip)
}

private const val HANDLE_OUT = 34f
private const val HANDLE_IN = 10f
private const val REACH_Y = 4f
private const val GRIP = 24f
private const val CUT = 16f
private const val KEYFRAME_X = 14f
private const val KEYFRAME_Y = 22f
