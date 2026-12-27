package tech.idct.clipra.core.engine.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tech.idct.clipra.core.engine.media.DecoderTraffic
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Layer
import tech.idct.clipra.core.model.MediaRef
import tech.idct.clipra.core.model.Project

/** Decoders opened ahead are used by the project they are for, or let go of; never kept. */
class WarmDecodersTest {
    private class Fake(val path: String) {
        var failed = false
        var released = 0
    }

    private var nowMs = 0L
    private val timers = mutableListOf<Pair<Long, () -> Unit>>()
    private val opened = mutableListOf<Fake>()
    private val traffic = DecoderTraffic { nowMs }
    private val warm = WarmDecoders<Fake>(traffic, { it.failed }, { it.released++ }) { ms, task ->
        timers += nowMs + ms to task
    }

    private fun pass(ms: Long) {
        nowMs += ms
        while (true) {
            val due = timers.filter { it.first <= nowMs }.minByOrNull { it.first } ?: return
            timers -= due
            due.second()
        }
    }

    private fun tap(vararg paths: String) =
        warm.start(paths.toList()) { Fake(paths[it]).also(opened::add) }

    @Test
    fun aProjectThatIsNotOpenedLetsGoOfThem() {
        tap("a", "b")
        assertFalse(traffic.isQuiet(0))
        pass(PreviewTuning.WARM_MS - 1)
        assertEquals(listOf(0, 0), opened.map { it.released })

        pass(1)
        assertEquals(listOf(1, 1), opened.map { it.released })
        assertNull(warm.take("a"))
        assertTrue("Background work goes on", traffic.isQuiet(0))
    }

    @Test
    fun whatIsTakenIsTheTakersAndOnlyTheRestIsLetGo() {
        tap("a", "b", "a")
        assertEquals(opened[0], warm.take("a"))
        assertEquals(opened[2], warm.take("a"))
        assertNull(warm.take("a"))
        pass(PreviewTuning.WARM_MS)

        assertEquals(listOf(0, 1, 0), opened.map { it.released })
    }

    @Test
    fun allTakenLeavesTheDecodersToThePreviewAtOnce() {
        tap("a")
        warm.take("a")

        assertTrue(traffic.isQuiet(0))
    }

    @Test
    fun anotherProjectTakesTheirPlace() {
        tap("a")
        pass(1_000)
        tap("b")
        pass(PreviewTuning.WARM_MS - 1_000)

        // The first one's timer is over, the second one's isn't.
        assertEquals(listOf(1, 0), opened.map { it.released })
        assertFalse(traffic.isQuiet(0))
        assertEquals(opened[1], warm.take("b"))
    }

    @Test
    fun oneThatFailedIsLetGoAndNotHandedOut() {
        tap("a")
        opened.single().failed = true

        assertNull(warm.take("a"))
        pass(0)
        assertEquals(1, opened.single().released)
    }

    @Test
    fun oneThatOpensAfterTheTimeIsUpIsLetGo() {
        warm.start(listOf("a", "b")) { index ->
            if (index == 1) pass(PreviewTuning.WARM_MS)
            Fake("$index").also(opened::add)
        }
        pass(0)

        assertEquals(listOf(1, 1), opened.map { it.released })
        assertTrue(traffic.isQuiet(0))
    }

    @Test
    fun onlyVideosOfTheFirstPictureAndNoMoreThanOpenAtOnce() {
        fun video(id: String, startUs: Long = 0) =
            Clip(id, ClipType.Video, startUs, 1_000_000, MediaRef(id, 500_000, 1_500_000))
        val project = Project(
            id = "p",
            name = "p",
            layers = listOf(
                Layer("1", clips = listOf(video("a"), video("later", 1_000_000))),
                Layer("2", clips = listOf(video("hidden")), hidden = true),
                Layer("3", clips = listOf(video("b"))),
                Layer("4", clips = listOf(video("c"))),
                Layer("5", clips = listOf(video("d"))),
            ),
        )
        val firsts = ProjectWarmUp.firstVideos(project)

        assertEquals(listOf("a", "b", "c"), firsts.map { it.mediaId })
        assertEquals(500_000L, firsts.first().timeUs)
    }
}
