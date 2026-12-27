package tech.idct.clipra.core.engine.preview

/** What the preview drew and when, for the phone test only: nothing is kept until [start]. */
object PreviewProbe {
    /** The picture of [timeUs], drawn at [atNs] of `System.nanoTime`. */
    class Drawn(val timeUs: Long, val atNs: Long, val stage: ScrubStage = ScrubStage.Exact)

    private val drawn = ArrayList<Drawn>()

    @Volatile
    private var on = false

    fun start() {
        on = true
    }

    fun since(fromNs: Long): List<Drawn> =
        synchronized(drawn) { drawn.filter { it.atNs >= fromNs } }

    internal fun add(timeUs: Long, stage: ScrubStage) {
        if (on) synchronized(drawn) { drawn += Drawn(timeUs, System.nanoTime(), stage) }
    }
}
