package tech.idct.clipra.core.engine.render

import org.junit.Assert.assertEquals
import org.junit.Test

/** What has to be open before the playhead gets there. */
class ComingUpTest {
    private fun clip(id: String, path: String, startUs: Long, inUs: Long, lengthUs: Long = SECOND) =
        RenderClip(id, startUs, lengthUs, RenderSource.Video(path, inUs))

    private fun timeline(vararg layers: RenderLayer) =
        RenderTimeline(360, 640, 30, 60 * SECOND, 0, layers.toList())

    private fun after(timeUs: Long, timeline: RenderTimeline) =
        ComingUp.after(timeline, timeUs, SECOND).map { it.clip.id }

    @Test
    fun aClipOfAnotherFileOpensASecondBefore() {
        val line = timeline(
            RenderLayer(
                listOf(
                    clip("1", "a", 0, 0, 3 * SECOND),
                    clip(
                        "2",
                        "b",
                        3 * SECOND,
                        0,
                    ),
                ),
            ),
        )
        assertEquals(emptyList<String>(), after(1_900_000, line))
        assertEquals(listOf("2"), after(2_000_000, line))
        assertEquals("On screen now", emptyList<String>(), after(3 * SECOND, line))
    }

    @Test
    fun theHalvesOfASplitShareOneAndAJumpDoesNot() {
        val split = timeline(
            RenderLayer(listOf(clip("1", "a", 0, 5 * SECOND), clip("2", "a", SECOND, 6 * SECOND))),
        )
        assertEquals(emptyList<String>(), after(500_000, split))
        val jump = timeline(
            RenderLayer(listOf(clip("1", "a", 0, 5 * SECOND), clip("2", "a", SECOND, 0))),
        )
        assertEquals(listOf("2"), after(500_000, jump))
    }

    @Test
    fun oneClipHandsItsDecoderToOneOther() {
        val line = timeline(
            RenderLayer(listOf(clip("1", "a", 0, 0), clip("2", "a", SECOND, SECOND))),
            RenderLayer(listOf(clip("3", "a", SECOND, SECOND))),
        )
        assertEquals(1, after(500_000, line).size)
    }

    @Test
    fun aTransitionNeedsBothSidesAndItsStartCounts() {
        val join = RenderTransition("1", "2", 2_500_000, SECOND, "dissolve")
        val layer = RenderLayer(
            listOf(clip("1", "a", 0, 0, 3 * SECOND), clip("2", "a", 3 * SECOND, 3 * SECOND)),
            transitions = listOf(join),
        )
        assertEquals(listOf("2"), after(1_500_000, timeline(layer)))
        assertEquals(listOf("1", "2"), ComingUp.showing(layer, 2_600_000).map { it.id })
        assertEquals(listOf("1", "2"), ComingUp.showing(layer, 3_400_000).map { it.id })
        assertEquals(listOf("2"), ComingUp.showing(layer, 3_500_000).map { it.id })
    }

    private companion object {
        const val SECOND = 1_000_000L
    }
}
