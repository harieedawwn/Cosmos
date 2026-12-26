package tech.idct.clipra.core.engine.render

/**
 * The last frames a decoder passed, by their media times, so that a finger dragging back finds
 * them without a seek. [limit] frames at most; the oldest one added goes first, through [free].
 * Use it on one thread.
 */
internal class FrameRing<T>(private val limit: Int, private val free: (T) -> Unit) {
    private class Kept<T>(val timeUs: Long, val value: T) {
        /** The time of the frame that follows it; unknown for the last one decoded. */
        var untilUs: Long? = null
    }

    private val kept = ArrayDeque<Kept<T>>()

    /** Keeps [value], the frame at [timeUs], decoded right after the one at [beforeUs], if any. */
    fun add(timeUs: Long, value: T, beforeUs: Long?) {
        kept.firstOrNull { it.timeUs == beforeUs }?.untilUs = timeUs
        kept.firstOrNull { it.timeUs == timeUs }?.let {
            kept.remove(it)
            free(it.value)
        }
        kept.addLast(Kept(timeUs, value))
        while (kept.size > limit) free(kept.removeFirst().value)
    }

    /** The frame that shows at [targetUs] and its time: the last one at or before it. */
    fun at(targetUs: Long): Pair<Long, T>? = kept.firstOrNull {
        val untilUs = it.untilUs
        it.timeUs <= targetUs && untilUs != null && targetUs < untilUs
    }?.let { it.timeUs to it.value }

    fun clear() {
        kept.forEach { free(it.value) }
        kept.clear()
    }
}
