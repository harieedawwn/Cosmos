package tech.idct.clipra.core.engine.preview

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import tech.idct.clipra.core.engine.preview.PreviewScreen.Companion.clip
import tech.idct.clipra.core.engine.preview.PreviewScreen.Hue
import tech.idct.clipra.core.engine.render.FrameDecoder
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.Keyframed
import tech.idct.clipra.core.model.Layer
import tech.idct.clipra.core.model.MediaAsset
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.Transform
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** Playing goes over cuts with the decoders it has, or that were opened before (P14). */
@RunWith(AndroidJUnit4::class)
class PreviewCutsTest {
    private lateinit var screen: PreviewScreen
    private lateinit var assets: Map<Hue, MediaAsset>
    private val ended = CountDownLatch(1)

    @Before
    fun setUp() {
        screen = PreviewScreen("preview-cuts")
        assets = mapOf(
            Hue.Red to screen.video("spike/red.mp4"),
            Hue.Green to screen.video("spike/green.mp4"),
            Hue.Blue to screen.video("spike/blue.mp4"),
        )
        screen.onMain { screen.player.onEnded = { ended.countDown() } }
    }

    @After
    fun tearDown() {
        FrameDecoder.dies = null
        screen.release()
    }

    private fun project(clips: List<Clip>) = Project(
        id = "cuts",
        name = "Cuts",
        media = assets.values.toList(),
        layers = listOf(
            Layer(
                "L1",
                clips = clips.map {
                    it.copy(transform = Keyframed(Transform(scale = 4f)))
                },
            ),
        ),
    )

    /** Fourteen pieces of three files; some go on where the one before ends, most jump. */
    private fun fourteen(): List<Pair<Hue, Clip>> {
        val pieces = listOf(
            Hue.Red to 0L, Hue.Green to 900L, Hue.Blue to 1_300L, Hue.Red to 2_700L,
            Hue.Red to 3_300L, Hue.Blue to 0L, Hue.Green to 0L, Hue.Green to 600L,
            Hue.Red to 1_100L, Hue.Blue to 2_100L, Hue.Red to 400L, Hue.Green to 1_200L,
            Hue.Blue to 700L, Hue.Red to 2_000L,
        )
        return pieces.mapIndexed { i, (hue, inMs) ->
            hue to clip("c$i", assets.getValue(hue), i * PIECE_US, inMs * 1_000, PIECE_US)
        }
    }

    private fun playToTheEnd(clips: List<Pair<Hue, Clip>>): PreviewMeter.Counts {
        screen.show(project(clips.map { it.second }), 0)
        screen.await(clips.first().first, "opened")
        val before = PreviewMeter.counts()
        screen.seen.clear()
        screen.onMain { screen.player.play() }
        assertTrue("Never ended", ended.await(60, TimeUnit.SECONDS))
        return PreviewMeter.counts() - before
    }

    private fun changes(hues: List<Hue>) =
        hues.filterIndexed { i, hue -> i == 0 || hues[i - 1] != hue }

    @Test
    fun fourteenClipsOfThreeFilesPlayWithNoDecoderOpenedInADraw() {
        val clips = fourteen()
        val counts = playToTheEnd(clips)
        assertEquals("$counts", 0, counts.late)
        assertEquals("$counts", 0, counts.compositions)
        assertEquals("$counts", 0, counts.shaders)
        assertEquals(changes(clips.map { it.first }), changes(screen.seen.toList()))
    }

    @Test
    fun aSplitOpensNothing() {
        val red = assets.getValue(Hue.Red)
        screen.show(project(listOf(clip("a", red, 0, 0, 3_000_000))), 1_000_000)
        screen.await(Hue.Red, "opened")
        val before = PreviewMeter.counts()
        val drawn = screen.drawnUs.size
        val halves = listOf(
            clip("a", red, 0, 0, 1_000_000),
            clip("b", red, 1_000_000, 1_000_000, 2_000_000),
        )
        screen.show(project(halves), 1_000_000)
        SystemClock.sleep(1_000)
        assertTrue("Nothing was drawn", screen.drawnUs.size > drawn)
        assertEquals(PreviewMeter.Counts(0, 0, 0), PreviewMeter.counts() - before)
        screen.await(Hue.Red, "split")
        // And played over from the first half to the second.
        screen.onMain { screen.player.seekTo(600_000) }
        SystemClock.sleep(1_000)
        screen.onMain { screen.player.play() }
        SystemClock.sleep(1_500)
        assertEquals(PreviewMeter.Counts(0, 0, 0), PreviewMeter.counts() - before)
        assertEquals(setOf(Hue.Red), screen.seen.toSet())
    }

    @Test
    fun aDecoderThatDiesIsReplacedAndPlayingGoesOn() {
        val deaths = AtomicInteger(1)
        val clips = fourteen()
        screen.show(project(clips.map { it.second }), 0)
        screen.await(Hue.Red, "opened")
        FrameDecoder.dies = { path ->
            path.endsWith("blue.mp4") && deaths.getAndDecrement() > 0
        }
        val before = PreviewMeter.counts()
        screen.seen.clear()
        screen.onMain { screen.player.play() }
        assertTrue("Never ended", ended.await(60, TimeUnit.SECONDS))
        assertTrue("None died", deaths.get() <= 0)
        assertEquals("The player was built again", 0, (PreviewMeter.counts() - before).compositions)
        assertEquals(changes(clips.map { it.first }), changes(screen.seen.toList()))
    }

    private companion object {
        const val PIECE_US = 600_000L
    }
}
