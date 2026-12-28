package tech.idct.clipra.core.engine.render

/**
 * Which frame a chase ends at, worked out from the times fed to the decoder, for a file whose frames
 * come in the order they show: the last one at or before [targetUs]. With [near], the first one after
 * a seek, a key frame, will do, unless it is the one at [shownUs], which is on screen already; and
 * [most] frames fed are enough wherever they lead.
 */
internal class ChaseGoal(
    private val targetUs: Long,
    private val near: Boolean,
    private val shownUs: Long,
    private val most: Int = Int.MAX_VALUE,
) {
    /** The frame to show; [FrameDecoder.NONE] when nothing newer than the one shown is due. */
    var us = FrameDecoder.NONE
        private set

    /** Nothing that is still to be fed changes [us]. */
    var isSet = false
        private set
    private var first = true
    private var fed = 0

    /** Whether the frame at [timeUs], the file's next, is to be fed; if not, the goal is set. */
    fun wants(timeUs: Long): Boolean {
        if (timeUs > targetUs) isSet = true
        return !isSet
    }

    fun onFed(timeUs: Long) {
        if (timeUs <= targetUs) us = timeUs
        if (near && first && timeUs != shownUs) isSet = true
        first = false
        if (timeUs != shownUs && ++fed >= most) isSet = true
    }

    /**
     * Whether the decoded frame at [timeUs] is not the one to show: a later one is fed already. It has
     * to go at once, also while the goal is far: a codec whose output buffers are all held stops.
     */
    fun passes(timeUs: Long) = us != FrameDecoder.NONE && timeUs < us

    fun close() {
        isSet = true
    }
}
