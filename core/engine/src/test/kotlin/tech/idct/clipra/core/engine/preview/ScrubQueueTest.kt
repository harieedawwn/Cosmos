package tech.idct.clipra.core.engine.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** One picture at a time, always the newest, never an older one after it. */
class ScrubQueueTest {
    private val asked = mutableListOf<Long>()
    private val stages = mutableListOf<ScrubStage>()
    private val near get() = stages.map { it == ScrubStage.Near }
    private var strips = false
    private val settled = mutableListOf<Long>()
    private val timers = mutableListOf<Pair<Long, () -> Unit>>()
    private var nowMs = 0L

    private val queue = ScrubQueue(
        draw = { timeUs, stage ->
            asked += timeUs
            stages += stage
        },
        settle = { settled += it },
        after = { delayMs, task -> timers += nowMs + delayMs to task },
        hasStrip = { strips },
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
        // Twice at most: near it and then exactly.
        assertTrue(shown.groupBy { it }.values.all { it.size <= 2 })
        assertEquals("Exact in the end", false, near.last())
        assertEquals(50L, shown.last())
    }

    @Test
    fun aFingerThatOutrunsThePicturesGetsKeyFramesAndThenTheExactOne() {
        val far = 2 * PreviewTuning.FAST_US
        queue.request(1)
        queue.request(far)
        queue.onDrawn(1)
        queue.request(2 * far)
        queue.onDrawn(far)
        queue.onDrawn(2 * far)
        queue.onDrawn(2 * far)
        pass(PreviewTuning.SETTLE_MS)

        assertEquals(listOf(1L, far, 2 * far, 2 * far), asked)
        assertEquals(listOf(false, true, true, false), near)
        assertEquals(listOf(2 * far), settled)
    }

    @Test
    fun aSlowFingerGetsOnlyExactPictures() {
        for (position in 1L..5L) {
            queue.request(position)
            queue.onDrawn(position)
        }

        assertEquals(List(5) { false }, near)
    }

    @Test
    fun theFilmstripsPictureComesFirstAndTheExactFrameRightAfterIt() {
        strips = true
        val far = 2 * PreviewTuning.FAST_US
        queue.request(1)
        queue.onDrawn(1)
        queue.request(far)
        queue.onDrawn(far)
        queue.onDrawn(far)
        pass(PreviewTuning.SETTLE_MS)

        assertEquals(listOf(1L, far, far), asked)
        assertEquals(listOf(ScrubStage.Exact, ScrubStage.Strip, ScrubStage.Exact), stages)
        assertEquals(listOf(far), settled)
    }

    /** However fast the finger, every other picture is a real one, and none goes back in time. */
    @Test
    fun aFilmstripPictureNeverCoversANewerRealFrameNorHoldsRealOnesUp() {
        strips = true
        val step = 2 * PreviewTuning.FAST_US
        val shown = mutableListOf<Pair<Long, ScrubStage>>()
        fun draw() {
            shown += asked.last() to stages.last()
            queue.onDrawn(asked.last())
        }
        for (position in 1L..60L) {
            queue.request(position * step)
            if (position % 3 == 0L) draw()
        }
        while (shown.last() != 60 * step to ScrubStage.Exact) draw()

        assertEquals("Never back", shown.map { it.first }.sorted(), shown.map { it.first })
        shown.zipWithNext { a, b ->
            assertTrue("$a, $b", a.second != ScrubStage.Strip || b.second != ScrubStage.Strip)
            assertTrue("$b covers $a", b.second != ScrubStage.Strip || b.first > a.first)
        }
        assertTrue(shown.any { it.second == ScrubStage.Strip })
    }

    @Test
    fun aSlowFingerGetsNoFilmstripPictures() {
        strips = true
        for (position in 1L..5L) {
            queue.request(position)
            queue.onDrawn(position)
        }

        assertEquals(List(5) { ScrubStage.Exact }, stages)
    }

    @Test
    fun aNewDragFarFromTheLastPictureStartsWithAKeyFrame() {
        queue.request(1)
        queue.onDrawn(1)
        pass(PreviewTuning.SETTLE_MS)
        queue.request(2 * PreviewTuning.FAST_US)

        assertEquals(listOf(false, true), near)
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
