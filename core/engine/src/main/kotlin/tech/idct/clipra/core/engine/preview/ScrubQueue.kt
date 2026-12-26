package tech.idct.clipra.core.engine.preview

/**
 * The positions a finger drags through, one picture on its way at a time. The newest position
 * replaces the one that waits, so the preview is never behind by more than one picture and never
 * goes back to an older one. [draw] asks for the picture of the newest position, which the
 * compositor reads as it starts to draw; it reports each picture to [onDrawn]. Once the finger is
 * still and its exact picture is there, [settle] is called. Use it on one thread; [after] runs a
 * task on that thread later.
 */
internal class ScrubQueue(
    private val draw: (timeUs: Long) -> Unit,
    private val settle: (timeUs: Long) -> Unit,
    private val after: (delayMs: Long, task: () -> Unit) -> Unit,
) {
    /** The newest position asked for; null when nothing is scrubbed. */
    var latestUs: Long? = null
        private set
    private var underWay = false
    private var lost = 0

    /** Counts the requests and draws, so that an old timer does nothing. */
    private var turn = 0

    fun request(timeUs: Long) {
        if (timeUs == latestUs) return
        latestUs = timeUs
        lost = 0
        if (!underWay) start(timeUs)
    }

    /** The compositor drew the picture of [timeUs]. */
    fun onDrawn(timeUs: Long) {
        val latest = latestUs ?: return
        if (!underWay) return
        if (timeUs != latest) return start(latest)
        stop(latest)
    }

    private fun stop(timeUs: Long) {
        underWay = false
        val mine = ++turn
        after(PreviewTuning.SETTLE_MS) { if (mine == turn && !underWay) settle(timeUs) }
    }

    fun clear() {
        latestUs = null
        underWay = false
        turn++
    }

    private fun start(timeUs: Long) {
        underWay = true
        draw(timeUs)
        val mine = ++turn
        // The player drops a redraw while it seeks: then it is asked for again, though not
        // forever, as when the preview has no surface.
        after(PreviewTuning.LOST_MS) {
            val latest = latestUs
            if (mine != turn || latest == null) return@after
            if (++lost < PreviewTuning.LOST_TIMES) start(latest) else stop(latest)
        }
    }
}
