package tech.idct.clipra.core.engine.render

import org.junit.Assert.assertEquals
import org.junit.Test

/** Which frame a paused decoder stops at, and that it is fed nothing beyond it. */
class ChaseGoalTest {
    /** Feeds the [frames] of a file as long as the goal wants them: how many it took. */
    private fun ChaseGoal.feed(frames: List<Long>): Int {
        val fed = frames.takeWhile { frame -> wants(frame).also { if (it) onFed(frame) } }
        return fed.size
    }

    @Test
    fun itStopsAtTheLastFrameByTheTime() {
        val goal = ChaseGoal(targetUs = 35, near = false, shownUs = 0)

        assertEquals(4, goal.feed(listOf(0L, 10L, 20L, 30L, 40L, 50L)))
        assertEquals(30L, goal.us)
    }

    @Test
    fun nearTheKeyFrameIsEnough() {
        val goal = ChaseGoal(targetUs = 35, near = true, shownUs = 90)

        assertEquals(1, goal.feed(listOf(0L, 10L, 20L, 30L, 40L)))
        assertEquals(0L, goal.us)
    }

    @Test
    fun aKeyFrameOnScreenAlreadyLeadsToTheExactFrame() {
        val goal = ChaseGoal(targetUs = 35, near = true, shownUs = 0)

        goal.feed(listOf(0L, 10L, 20L, 30L, 40L))
        assertEquals(30L, goal.us)
    }

    @Test
    fun aFewFramesAreEnoughNearAMovingFinger() {
        val goal = ChaseGoal(targetUs = 75, near = true, shownUs = 0, most = 2)

        // The key frame is on screen already: two more, however far the finger is.
        assertEquals(3, goal.feed(listOf(0L, 10L, 20L, 30L, 40L, 50L)))
        assertEquals(20L, goal.us)
    }

    @Test
    fun framesOnTheWayToAFarGoalAreLetGoBeforeItIsReached() {
        val goal = ChaseGoal(targetUs = 1_000, near = false, shownUs = 0)

        goal.feed(listOf(0L, 10L, 20L))
        assertEquals(false, goal.isSet)
        assertEquals(true, goal.passes(0))
        assertEquals(true, goal.passes(10))
        assertEquals(false, goal.passes(20))
    }

    @Test
    fun nothingIsDueAheadOfTheFirstFrame() {
        val goal = ChaseGoal(targetUs = 5, near = false, shownUs = 0)

        assertEquals(0, goal.feed(listOf(10L, 20L)))
        assertEquals(FrameDecoder.NONE, goal.us)
    }
}
