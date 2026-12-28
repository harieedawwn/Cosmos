package tech.idct.clipra.core.engine.preview

import org.junit.Assert.assertEquals
import org.junit.Test

class PreviewLadderTest {
    private val ladder = PreviewLadder(listOf(540, 360))
    private var nowMs = 0L

    private fun play(ms: Long, everyMs: Long) {
        val end = nowMs + ms
        while (nowMs < end) {
            nowMs += everyMs
            ladder.onFrame(nowMs, INTERVAL_MS)
        }
    }

    @Test
    fun lateFramesGoDownAndACleanStretchComesBack() {
        ladder.start()
        play(2_500, everyMs = 60)
        assertEquals(360, ladder.shortSide)

        play(5_500, everyMs = 33)
        assertEquals(540, ladder.shortSide)
    }

    @Test
    fun oneLateFrameChangesNothing() {
        ladder.start()
        play(1_000, everyMs = 33)
        nowMs += 200
        play(4_000, everyMs = 33)
        assertEquals(540, ladder.shortSide)
    }

    @Test
    fun aHotPhoneGoesDownBeforeItSlows() {
        ladder.onHeadroom(Float.NaN)
        ladder.onHeadroom(0.7f)
        assertEquals(540, ladder.shortSide)
        ladder.onHeadroom(0.96f)
        ladder.onHeadroom(0.96f)
        assertEquals(360, ladder.shortSide)
    }

    @Test
    fun onlyAutoFollowsTheLadder() {
        try {
            assertEquals(540, PreviewTuning.shortSide(auto = 540))
            PreviewTuning.quality = PreviewTuning.Quality.Sharp
            assertEquals(720, PreviewTuning.shortSide(auto = 360))
            PreviewTuning.quality = PreviewTuning.Quality.Light
            assertEquals(360, PreviewTuning.shortSide(auto = 540))
        } finally {
            PreviewTuning.quality = PreviewTuning.Quality.Auto
        }
    }

    private companion object {
        const val INTERVAL_MS = 1_000f / 30
    }
}
