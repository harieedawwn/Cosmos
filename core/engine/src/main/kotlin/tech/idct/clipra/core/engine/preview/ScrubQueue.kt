package tech.idct.clipra.core.engine.preview

import kotlin.math.abs

/** How good a picture of a scrubbed moment has to be (docs/spec/smoothness.md, rule 2). */
enum class ScrubStage {
    /** The filmstrip's picture, which is there at once. */
    Strip,

    /** The key frame near it. */
    Near,

    Exact,
}

/**
 * The positions a finger drags through, one picture on its way at a time. The newest position
 * replaces the one that waits, so the preview is never behind by more than one picture and never
 * goes back to an older one. [draw] asks for the picture of the newest position, which the
 * compositor reads as it starts to draw; it reports each picture to [onDrawn]. While the finger
 * is far ahead of the pictures a key frame near it will do ([ScrubStage.Near]), and the exact one
 * follows, decoded on from there. With [hasStrip] the filmstrip's picture comes before either, at
 * most one between two real ones, so that it never holds them up. A finger slow enough for exact pictures gets only those. Once the finger is
 * still and its exact picture is there, [settle] is called. Use it on one thread; [after] runs a
 * task on that thread later.
 */
internal class ScrubQueue(
    private val draw: (timeUs: Long, stage: ScrubStage) -> Unit,
    private val settle: (timeUs: Long) -> Unit,
    private val after: (delayMs: Long, task: () -> Unit) -> Unit,
    /** Whether the filmstrip has a picture for a moment. */
    private val hasStrip: (timeUs: Long) -> Boolean = { false },
) {
    /** The newest position asked for; null when nothing is scrubbed. */
    var latestUs: Long? = null
        private set
    private var underWay = false

    /** The last real picture. */
    private var drawnUs: Long? = null
    private var stage = ScrubStage.Exact
    private var lost = 0

    /** Counts the requests and draws, so that an old timer does nothing. */
    private var turn = 0

    fun request(timeUs: Long) {
        if (timeUs == latestUs) return
        latestUs = timeUs
        lost = 0
        if (!underWay) start(timeUs, firstStage(timeUs))
    }

    /** The compositor drew the picture of [timeUs]. */
    fun onDrawn(timeUs: Long) {
        val latest = latestUs ?: return
        if (underWay && stage == ScrubStage.Strip) {
            // The real one next. The finger rests on it: the exact one, begun already.
            val moved = timeUs != latest && isFar(latest)
            return start(latest, if (moved) ScrubStage.Near else ScrubStage.Exact)
        }
        drawnUs = timeUs
        if (!underWay) return
        if (timeUs != latest) return start(latest, firstStage(latest))
        if (stage == ScrubStage.Near) return start(latest, ScrubStage.Exact)
        stop(latest)
    }

    private fun firstStage(timeUs: Long) = when {
        !isFar(timeUs) -> ScrubStage.Exact
        hasStrip(timeUs) -> ScrubStage.Strip
        else -> ScrubStage.Near
    }

    private fun isFar(timeUs: Long) =
        drawnUs?.let { abs(timeUs - it) > PreviewTuning.FAST_US } ?: false

    private fun stop(timeUs: Long) {
        underWay = false
        val mine = ++turn
        after(PreviewTuning.SETTLE_MS) { if (mine == turn && !underWay) settle(timeUs) }
    }

    fun clear() {
        latestUs = null
        drawnUs = null
        underWay = false
        turn++
    }

    private fun start(timeUs: Long, stage: ScrubStage) {
        underWay = true
        this.stage = stage
        draw(timeUs, stage)
        val mine = ++turn
        // The player drops a redraw while it seeks: then it is asked for again, though not
        // forever, as when the preview has no surface.
        after(PreviewTuning.LOST_MS) {
            val latest = latestUs
            if (mine != turn || latest == null) return@after
            if (++lost < PreviewTuning.LOST_TIMES) start(latest, ScrubStage.Exact) else stop(latest)
        }
    }
}
