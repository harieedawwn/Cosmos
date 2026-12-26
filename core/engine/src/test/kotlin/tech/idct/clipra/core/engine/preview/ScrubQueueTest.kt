package tech.idct.clipra.core.engine.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** One picture at a time, always the newest, never an older one after it. */
class ScrubQueueTest {
    private val asked = mutableListOf<Long>()
    private val settled = mutableListOf<Long>()
    private val timers = mutableListOf<Pair<Long, () -> Unit>>()
    private var nowMs = 0L

    private val queue = ScrubQueue(
        draw = { asked += it },
        settle = { settled += it },
        after = { delayMs, task -> timers += nowMs + delayMs to task },
    )

    private fun pass(ms: Long) {
        nowMs += ms
        while (true) {
            val due = timers.filter { it.first <= nowMs }.minByOrNull { it.first } ?: return
            timers -= due
            due.second()
        }
    }

    @Test
    fun positionsFasterThanTheDecoderShowTheNewestAndNeverAnOlderOneAfterIt() {
        val shown = mutableListOf<Long>()
        // A picture takes five positions' time; the compositor reads the newest as it starts.
        for (position in 1L..50L) {
            queue.request(position)
            if (position % 5 == 0L) {
                shown += asked.last()
                queue.onDrawn(asked.last())
            }
        }
        while (shown.last() != 50L) {
            shown += asked.last()
            queue.onDrawn(asked.last())
        }

        assertEquals("Never back to an older one", shown.sorted(), shown)
        assertEquals("Each picture once", shown.distinct(), shown)
        assertEquals(50L, shown.last())
    }

    @Test
    fun onlyOnePictureIsUnderWay() {
        queue.request(1)
        queue.request(2)
        queue.request(3)
        assertEquals(listOf(1L), asked)

        queue.onDrawn(1)
        assertEquals(listOf(1L, 3L), asked)
    }

    @Test
    fun aPictureNewerThanTheOneAskedForIsEnough() {
        queue.request(1)
        queue.request(2)
        // The compositor began late and read the newest position.
        queue.onDrawn(2)

        assertEquals(listOf(1L), asked)
    }

    @Test
    fun thePlayerFollowsOnceTheFingerIsStill() {
        queue.request(1)
        queue.onDrawn(1)
        pass(PreviewTuning.SETTLE_MS - 1)
        queue.request(2)
        queue.onDrawn(2)
        pass(PreviewTuning.SETTLE_MS - 1)
        assertEquals(emptyList<Long>(), settled)

        pass(1)
        assertEquals(listOf(2L), settled)
    }

    @Test
    fun aLostPictureIsAskedForAgainButNotForever() {
        queue.request(1)
        pass(PreviewTuning.LOST_MS)
        assertEquals(listOf(1L, 1L), asked)

        repeat(20) { pass(PreviewTuning.LOST_MS) }
        assertEquals(PreviewTuning.LOST_TIMES, asked.size)
        assertEquals("The player still follows", listOf(1L), settled)
    }

    @Test
    fun nothingComesAfterClear() {
        queue.request(1)
        queue.clear()
        queue.onDrawn(1)
        pass(10_000)

        assertNull(queue.latestUs)
        assertEquals(listOf(1L), asked)
        assertEquals(emptyList<Long>(), settled)
    }
}
