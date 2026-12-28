package tech.idct.clipra.core.engine.preview

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import tech.idct.clipra.core.engine.preview.PreviewScreen.Hue
import tech.idct.clipra.core.model.AudioSettings
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.ColorGrade
import tech.idct.clipra.core.model.Keyframe
import tech.idct.clipra.core.model.Keyframed
import tech.idct.clipra.core.model.Layer
import tech.idct.clipra.core.model.MediaAsset
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.TextSpec
import tech.idct.clipra.core.model.Transform

/**
 * An edit shows in the next picture and nothing is built for it (P14): the player's composition,
 * the shaders and the decoders stay. Counted, not timed, so it holds on any machine.
 */
@RunWith(AndroidJUnit4::class)
class PreviewEditsTest {
    private lateinit var screen: PreviewScreen
    private lateinit var red: MediaAsset
    private lateinit var blue: MediaAsset
    private lateinit var over: Clip
    private lateinit var under: Clip

    @Before
    fun setUp() {
        screen = PreviewScreen("preview-edits")
        red = screen.video("spike/red.mp4")
        blue = screen.video("spike/blue.mp4", sound = true)
        // Large enough to hide what is under it.
        val whole = Keyframed(Transform(scale = 4f))
        over = PreviewScreen.clip("over", red, 0, 0, 2_800_000).copy(transform = whole)
        under = PreviewScreen.clip("under", blue, 0, 0, 2_800_000).copy(transform = whole)
        screen.show(project(over), 1_000_000)
        screen.await(Hue.Red, "opened")
    }

    @After
    fun tearDown() = screen.release()

    private fun project(vararg clips: Clip, below: Clip = under) = Project(
        id = "edits",
        name = "Edits",
        media = listOf(red, blue),
        layers = listOf(Layer("L1", clips = listOf(below))) +
            clips.mapIndexed { i, clip -> Layer("L${i + 2}", clips = listOf(clip)) },
    )

    /** Shows [project] and counts what that took. */
    private fun edit(project: Project, hue: Hue, why: String): PreviewMeter.Counts {
        val before = PreviewMeter.counts()
        screen.show(project, 1_000_000)
        screen.await(hue, why)
        return PreviewMeter.counts() - before
    }

    @Test
    fun picturesChangeWithNothingBuilt() {
        // A wide clip fills a tall frame, so it takes many widths to leave it.
        val aside = Transform(x = 20f, scale = 4f)
        val dark = ColorGrade(saturation = -100f, exposure = -100f, contrast = 100f)
        val text = Clip("t", ClipType.TextCard, 0, 2_800_000, text = TextSpec("P14"))
        val edits = listOf(
            Triple("move", over.copy(transform = Keyframed(aside)), Hue.Blue),
            Triple("undo", over, Hue.Red),
            Triple("opacity", over.copy(opacity = Keyframed(0f)), Hue.Blue),
            Triple(
                "keyframe",
                over.copy(
                    transform = Keyframed(
                        aside,
                        listOf(Keyframe(0, aside), Keyframe(900_000, Transform(scale = 4f))),
                    ),
                ),
                Hue.Red,
            ),
        )
        for ((why, clip, hue) in edits) {
            assertEquals(why, NOTHING, edit(project(clip), hue, why))
        }
        // The look of a colour or a text is the golden tests' business; here: nothing is built.
        for (clips in listOf(arrayOf(over.copy(color = dark)), arrayOf(over, text))) {
            val before = PreviewMeter.counts()
            val pictures = screen.drawnUs.size
            screen.show(project(*clips), 1_000_000)
            Thread.sleep(1_000)
            assertFalse("Nothing was drawn", screen.drawnUs.size == pictures)
            assertEquals(NOTHING, PreviewMeter.counts() - before)
        }
    }

    @Test
    fun ofTwoEditsBetweenTwoPicturesOnlyTheNewerIsDrawn() {
        val before = PreviewMeter.counts()
        screen.seen.clear()
        screen.onMain {
            screen.player.setProject(project(over.copy(opacity = Keyframed(0f))), 1_000_000)
            screen.player.setProject(project(over), 1_000_000)
        }
        screen.await(Hue.Red, "two edits")
        screen.show(project(over.copy(opacity = Keyframed(0f))), 1_000_000)
        screen.await(Hue.Blue, "one more")
        assertEquals(NOTHING, PreviewMeter.counts() - before)
    }

    @Test
    fun aSoundEditBuildsOneCompositionAndKeepsTheShaders() {
        val quiet = under.copy(audio = AudioSettings(volume = 0.5f))
        val before = PreviewMeter.counts()
        screen.show(project(over, below = quiet), 1_000_000)
        Thread.sleep(SOUND_MS)
        val built = PreviewMeter.counts() - before
        assertEquals("$built", 1, built.compositions)
        assertEquals("$built", 0, built.shaders)
        assertEquals("$built", 0, built.decoders)
        // The compositor lives on: the next edit shows as before.
        val hidden = over.copy(opacity = Keyframed(0f))
        assertEquals(NOTHING, edit(project(hidden, below = quiet), Hue.Blue, "after it"))
    }

    @Test
    fun undoWhilePlayingAndGoingRoundBuildNothing() {
        val before = PreviewMeter.counts()
        screen.onMain {
            screen.player.seekTo(0)
            screen.player.play()
        }
        val hidden = over.copy(opacity = Keyframed(0f))
        for ((clip, hue) in listOf(hidden to Hue.Blue, over to Hue.Red)) {
            screen.onMain { screen.player.setProject(project(clip), screen.player.positionUs) }
            screen.awaitNext(hue)
            // Round again, as a loop goes.
            screen.onMain { screen.player.seekTo(0) }
            Thread.sleep(300)
            screen.awaitNext(hue)
        }
        screen.onMain { assertTrue("Stopped", screen.player.isPlaying) }
        val counts = PreviewMeter.counts() - before
        assertEquals("$counts", 0, counts.compositions + counts.shaders + counts.late)
        screen.onMain { screen.player.pause() }
    }

    @Test
    fun playBuildsASoundEditAtOnce() {
        val before = PreviewMeter.counts()
        screen.onMain {
            val quiet = under.copy(audio = AudioSettings(volume = 0.5f))
            screen.player.setProject(project(over, below = quiet), 1_000_000)
            assertEquals(0, (PreviewMeter.counts() - before).compositions)
            screen.player.play()
            assertEquals(1, (PreviewMeter.counts() - before).compositions)
        }
        Thread.sleep(SOUND_MS)
        assertEquals(1, (PreviewMeter.counts() - before).compositions)
    }

    private companion object {
        val NOTHING = PreviewMeter.Counts(0, 0, 0)
        const val SOUND_MS = 4_000L
    }
}
