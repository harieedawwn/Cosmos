package tech.idct.clipra.core.engine.preview

/** The times of the canvas's frames, at which the player and a scrub show the same pictures. */
internal object CanvasTimes {
    /** The time of the frame the player shows after a seek to [positionMs]: the next one. */
    fun shownAt(positionMs: Long, frameRate: Int, durationUs: Long): Long {
        val next = (positionMs * 1_000 * frameRate + SECOND_US - 1) / SECOND_US
        val last = (durationUs - 1).coerceAtLeast(0) * frameRate / SECOND_US
        return next.coerceIn(0, last) * SECOND_US / frameRate
    }

    private const val SECOND_US = 1_000_000L
}
