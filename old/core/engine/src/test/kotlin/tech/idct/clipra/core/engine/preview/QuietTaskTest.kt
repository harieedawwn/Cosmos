package tech.idct.clipra.core.engine.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A new composition waits for quiet, and is built once however many edits asked for it. */
class QuietTaskTest {
    private var nowMs = 0L
    private val timers = ArrayList<Pair<Long, () -> Unit>>()
    private var runs = 0
    private val task = QuietTask(1_000, { delay, run -> timers += nowMs + delay to run }) { runs++ }

    private fun pass(ms: Long) {
        nowMs += ms
        val due = timers.filter { it.first <= nowMs }
        timers -= due.toSet()
        due.forEach { it.second() }
    }

    @Test
    fun manyEditsAreOneBuildAfterTheLast() {
        repeat(5) {
            task.ask()
            pass(600)
        }
        assertEquals(0, runs)
        pass(400)
        assertEquals(1, runs)
        pass(5_000)
        assertEquals(1, runs)
    }

    @Test
    fun aDragPutsItOffButAsksForNothing() {
        task.touch()
        assertFalse(task.isDue)
        task.ask()
        pass(900)
        task.touch()
        pass(900)
        assertEquals(0, runs)
        pass(100)
        assertEquals(1, runs)
    }

    @Test
    fun playBuildsAtOnceAndOnlyWhenDue() {
        task.now()
        assertEquals(0, runs)
        task.ask()
        assertTrue(task.isDue)
        task.now()
        pass(5_000)
        assertEquals(1, runs)
    }

    @Test
    fun undoingTheEditNeedsNone() {
        task.ask()
        task.drop()
        pass(5_000)
        assertEquals(0, runs)
    }
}
