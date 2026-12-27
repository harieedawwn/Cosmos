package tech.idct.clipra.core.model

import kotlin.math.abs

/** Where a time lies among the keyframes, all in clip time. */
data class KeyframePlace(
    val on: Boolean,
    val before: Long?,
    val after: Long?,
    /** Whether the time is in the clip at all. */
    val inside: Boolean,
) {
    companion object {
        fun of(times: List<Long>, timeUs: Long, durationUs: Long) = KeyframePlace(
            on = times.any { abs(it - timeUs) <= Keyframes.SNAP_US },
            before = times.lastOrNull { it < timeUs - Keyframes.SNAP_US },
            after = times.firstOrNull { it > timeUs + Keyframes.SNAP_US },
            inside = timeUs in 0..durationUs,
        )
    }
}
