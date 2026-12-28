package tech.idct.clipra.core.engine.preview

/**
 * How the preview does on this phone, for the numbers over it ("Số đo"): the pictures a second, how
 * long the last edit took to a picture of it, and the longest a cut stood still. The main thread
 * and the GL thread both report; times are the device's uptime in milliseconds.
 */
class PreviewWatch internal constructor() {
    /** Null for what hasn't happened yet. */
    data class Reading(val fps: Int?, val editMs: Long?, val cutMs: Long?)

    private var editedMs: Long? = null
    private var editMs: Long? = null
    private var cutMs: Long? = null
    private var fps: Int? = null

    private var windowMs = NONE
    private var frames = 0

    /** The last picture that had every clip in time, and whether a cut has passed since. */
    private var wholeMs = NONE
    private var shownUs = NONE
    private var overCut = false

    @Synchronized
    fun reading() = Reading(fps, editMs, cutMs)

    /** Playing starts: what came before counts for nothing. */
    @Synchronized
    internal fun onPlay() {
        windowMs = NONE
        wholeMs = NONE
        shownUs = NONE
        overCut = false
        cutMs = null
    }

    /** An edit; of several before its picture the first one counts. */
    @Synchronized
    internal fun onEdit(nowMs: Long) {
        if (editedMs == null) editedMs = nowMs
    }

    @Synchronized
    internal fun onEditShown(nowMs: Long) {
        editMs = nowMs - (editedMs ?: return)
        editedMs = null
    }

    /**
     * The picture of [timeUs] was drawn while playing; [late] when a clip in it showed an old
     * frame. [cutsUs] are the times at which clips begin.
     */
    @Synchronized
    internal fun onFrame(nowMs: Long, timeUs: Long, late: Boolean, cutsUs: Sequence<Long>) {
        count(nowMs)
        val before = shownUs
        shownUs = timeUs
        if (before != NONE && timeUs > before && cutsUs.any { it > before && it <= timeUs }) {
            overCut = true
        }
        if (late) return
        if (overCut && wholeMs != NONE) cutMs = maxOf(cutMs ?: 0, nowMs - wholeMs)
        overCut = false
        wholeMs = nowMs
    }

    private fun count(nowMs: Long) {
        if (windowMs == NONE) {
            windowMs = nowMs
            frames = 0
            return
        }
        frames++
        val passed = nowMs - windowMs
        if (passed < WINDOW_MS) return
        fps = (frames * 1_000f / passed + 0.5f).toInt()
        windowMs = nowMs
        frames = 0
    }

    private companion object {
        const val NONE = Long.MIN_VALUE
        const val WINDOW_MS = 1_000L
    }
}
