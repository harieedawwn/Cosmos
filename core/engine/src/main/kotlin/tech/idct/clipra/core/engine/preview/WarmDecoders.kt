package tech.idct.clipra.core.engine.preview

import tech.idct.clipra.core.engine.media.DecoderTraffic
import tech.idct.clipra.core.engine.render.WarmVideo
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Decoders opened as a project is tapped, for its first picture. The compositor takes each by its
 * path; what nobody takes within [PreviewTuning.WARM_MS], as when the project isn't opened after
 * all, is let go of, and so is what is left when another project is tapped. Any thread may call it.
 */
internal class WarmDecoders<T : Any>(
    private val traffic: DecoderTraffic,
    private val hasFailed: (T) -> Boolean,
    /** Ends a decoder's work, which can take a moment. */
    private val release: (T) -> Unit,
    /** Runs a task on a thread that may wait, after a delay. */
    private val later: (delayMs: Long, task: () -> Unit) -> Unit,
) {
    private class Warm<T>(val path: String, val decoder: T)

    private val waiting = ArrayList<Warm<T>>()

    /** Counts the projects tapped, so that an old one's timer does nothing. */
    private var turn = 0

    /** Opens one decoder for each of [paths] with [open]; one that can't be opened is left out. */
    fun start(paths: List<String>, open: (index: Int) -> T?) {
        val mine = synchronized(waiting) { ++turn }
        letGo(takeAll())
        if (paths.isEmpty()) return
        // Proxies and filmstrips leave the video chip alone meanwhile.
        traffic.busy(this)
        later(PreviewTuning.WARM_MS) { if (synchronized(waiting) { mine == turn }) end() }
        for ((index, path) in paths.withIndex()) {
            val decoder = open(index) ?: continue
            val late = synchronized(waiting) {
                if (mine == turn) waiting += Warm(path, decoder)
                mine != turn
            }
            if (late) return letGo(listOf(decoder))
        }
    }

    /** The decoder opened for [path], now the caller's; null when there is none that works. */
    fun take(path: String): T? {
        val (taken, isLast) = synchronized(waiting) {
            val at = waiting.indexOfFirst { it.path == path }
            if (at < 0) return null
            waiting.removeAt(at).decoder to waiting.isEmpty()
        }
        if (isLast) traffic.idle(this)
        if (!hasFailed(taken)) return taken
        letGo(listOf(taken))
        return null
    }

    /** Lets go of what nobody took. */
    private fun end() {
        // What is still being opened belongs to nobody any more.
        synchronized(waiting) { turn++ }
        letGo(takeAll())
        traffic.idle(this)
    }

    private fun takeAll(): List<T> = synchronized(waiting) {
        waiting.map { it.decoder }.also { waiting.clear() }
    }

    private fun letGo(decoders: List<T>) {
        if (decoders.isNotEmpty()) later(0) { decoders.forEach(release) }
    }

    companion object {
        private val thread = Executors.newSingleThreadScheduledExecutor { task ->
            Thread(task, "clipra-warm").apply { isDaemon = true }
        }

        /** The app's, filled by [ProjectWarmUp]. */
        val shared = WarmDecoders(
            DecoderTraffic.shared,
            WarmVideo::hasFailed,
            WarmVideo::release,
        ) { delayMs, task -> thread.schedule(task, delayMs, TimeUnit.MILLISECONDS) }
    }
}
