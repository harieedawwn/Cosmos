package tech.idct.clipra.core.engine.media

import android.os.SystemClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import tech.idct.clipra.core.engine.preview.PreviewTuning
import tech.idct.clipra.core.engine.preview.PreviewTuning.Switch
import tech.idct.clipra.core.engine.render.PauseGate

/**
 * Who may use the phone's few decoders. The preview comes first: while it plays or is scrubbed
 * ([busy]), background work waits, and when it can't open a decoder ([open]), the background work
 * under way gives its own back and starts again later. Safe to call from any thread.
 */
class DecoderTraffic(private val uptimeMs: () -> Long = SystemClock::uptimeMillis) {
    private val lock = Object()
    private val users = HashSet<Any>()
    private var quietSinceMs = Long.MIN_VALUE / 2

    /** The background work holding decoders now. */
    private var work: Job? = null
    private var gaveWay = false
    private val oneAtATime = Mutex()

    /** [user] plays or scrubs, until [idle]. */
    fun busy(user: Any): Unit = synchronized(lock) { users += user }

    fun idle(user: Any): Unit = synchronized(lock) {
        if (users.remove(user) && users.isEmpty()) quietSinceMs = uptimeMs()
    }

    /** Whether nothing has played or been scrubbed for [forMs]. */
    fun isQuiet(forMs: Long): Boolean = synchronized(lock) {
        !PreviewTuning.isOn(Switch.Background) ||
            (users.isEmpty() && uptimeMs() - quietSinceMs >= forMs)
    }

    /** Waits until [isQuiet] for short background work, such as one frame of a filmstrip. */
    suspend fun awaitQuiet(forMs: Long) {
        while (!isQuiet(forMs)) delay(POLL_MS)
    }

    /**
     * Runs long background work that holds decoders, one at a time, from the next quiet moment.
     * [work] stops at the gate it gets while the preview is used. When the preview needs its
     * decoder it is cancelled, and run again from its start once it is quiet.
     */
    suspend fun <T> background(quietMs: Long, work: suspend (PauseGate) -> T): T =
        oneAtATime.withLock {
            while (true) {
                awaitQuiet(quietMs)
                try {
                    return@withLock coroutineScope {
                        val job = async(start = CoroutineStart.LAZY) {
                            val self = currentCoroutineContext()[Job]!!
                            // Cancelled work never waits: it has to let go of its decoders.
                            work(PauseGate { self.isActive && !isQuiet(quietMs) })
                        }
                        synchronized(lock) {
                            gaveWay = false
                            this@DecoderTraffic.work = job
                        }
                        try {
                            job.await()
                        } finally {
                            withContext(NonCancellable) { job.join() }
                            synchronized(lock) {
                                this@DecoderTraffic.work = null
                                lock.notifyAll()
                            }
                        }
                    }
                } catch (stopped: CancellationException) {
                    currentCoroutineContext().ensureActive()
                    if (!synchronized(lock) { gaveWay }) throw stopped
                }
            }
            @Suppress("UNREACHABLE_CODE")
            error("The loop only ends by returning")
        }

    /**
     * Opens a decoder for the preview with [open]. When that fails while background work holds
     * decoders, the work gives them back and [open] is tried once more.
     */
    fun <T> open(open: () -> T): T = try {
        open()
    } catch (failure: Exception) {
        if (!PreviewTuning.isOn(Switch.Background) || !makeRoom()) throw failure
        open()
    }

    /** Stops the background work under way and waits until its decoders are free. */
    private fun makeRoom(): Boolean = synchronized(lock) {
        val held = work ?: return false
        gaveWay = true
        held.cancel()
        val deadline = uptimeMs() + PreviewTuning.MAKE_ROOM_MS
        while (work === held) {
            val left = deadline - uptimeMs()
            if (left <= 0) break
            lock.wait(left)
        }
        true
    }

    companion object {
        /** The phone's: every preview and all background work of the app share it. */
        val shared = DecoderTraffic()

        private const val POLL_MS = 50L
    }
}
