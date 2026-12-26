package tech.idct.clipra.core.engine.media

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import tech.idct.clipra.core.engine.preview.PreviewTuning
import java.util.concurrent.atomic.AtomicInteger

/** The preview comes first at the phone's few decoders. */
class DecoderTrafficTest {
    private val traffic = DecoderTraffic { System.nanoTime() / 1_000_000 }

    @Before
    fun turnOn() = PreviewTuning.set("Background")

    @After
    fun turnOff() = PreviewTuning.set("")

    /** A phone with room for [free] decoders. */
    private class Phone(var free: Int) {
        val opened = AtomicInteger()

        @Synchronized
        fun open(): String {
            check(free > 0) { "No decoder is free" }
            free--
            opened.incrementAndGet()
            return "decoder"
        }

        @Synchronized
        fun close() {
            free++
        }
    }

    @Test
    fun aPreviewWithoutAFreeDecoderTakesTheBackgroundsWhichRunsAgainLater() = runBlocking {
        val phone = Phone(free = 1)
        val holding = CompletableDeferred<Unit>()
        val runs = AtomicInteger()
        val proxy = async(Dispatchers.Default) {
            traffic.background(quietMs = 50) {
                phone.open()
                try {
                    if (runs.incrementAndGet() == 1) {
                        holding.complete(Unit)
                        awaitCancellation()
                    }
                    "made"
                } finally {
                    phone.close()
                }
            }
        }
        holding.await()

        traffic.busy(this)
        assertEquals("decoder", traffic.open(phone::open))
        delay(200)
        assertEquals("Not while the preview is used", 1, runs.get())

        phone.close()
        traffic.idle(this)
        assertEquals("made", withTimeout(5_000) { proxy.await() })
        assertEquals(2, runs.get())
    }

    @Test
    fun withoutBackgroundWorkTheFailureIsThePreviews() {
        val phone = Phone(free = 0)

        assertThrows(IllegalStateException::class.java) { traffic.open(phone::open) }
    }

    @Test
    fun theGateClosesAtOnceAndOpensAfterTheQuiet() = runBlocking {
        val steps = AtomicInteger()
        val work = async(Dispatchers.Default) {
            traffic.background(quietMs = 300) { gate ->
                while (true) {
                    gate.awaitOpen()
                    steps.incrementAndGet()
                    delay(5)
                }
            }
        }
        withTimeout(5_000) { while (steps.get() < 3) delay(5) }

        traffic.busy(this)
        delay(100)
        val held = steps.get()
        delay(300)
        assertEquals("Held while busy", held, steps.get())

        traffic.idle(this)
        assertFalse(traffic.isQuiet(300))
        withTimeout(5_000) { while (steps.get() == held) delay(5) }
        assertTrue(traffic.isQuiet(300))
        work.cancelAndJoin()
    }

    @Test
    fun twoPreviewsAreQuietOnceBothAre() {
        val other = Any()
        traffic.busy(this)
        traffic.busy(other)
        traffic.idle(this)
        assertFalse(traffic.isQuiet(0))
        traffic.idle(other)
        assertTrue(traffic.isQuiet(0))
    }

    @Test
    fun cancelledWorkStaysCancelled() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val runs = AtomicInteger()
        val work = async(Dispatchers.Default) {
            traffic.background<Unit>(quietMs = 0) {
                runs.incrementAndGet()
                started.complete(Unit)
                awaitCancellation()
            }
        }
        started.await()
        work.cancelAndJoin()

        assertEquals(1, runs.get())
        assertEquals("free", withTimeout(1_000) { traffic.background(0) { "free" } })
    }
}
