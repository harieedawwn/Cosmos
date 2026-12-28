package tech.idct.clipra.feature.export

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import tech.idct.clipra.core.engine.export.ExportState
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Format
import tech.idct.clipra.core.model.Layer
import tech.idct.clipra.core.model.MediaAsset
import tech.idct.clipra.core.model.MediaKind
import tech.idct.clipra.core.model.MediaRef
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.Resolution
import tech.idct.clipra.core.model.export.ExportQuality
import tech.idct.clipra.core.model.export.ExportSettings
import tech.idct.clipra.core.model.export.VideoCodec

/** What the two choices of Export stand for, and how it learns how long an export takes. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ExportChoicesTest {
    private val second = 1_000_000L

    private fun project(width: Int, height: Int, format: Format = Format()) = Project(
        id = "p",
        name = "p",
        format = format,
        media = listOf(
            MediaAsset("used", "content://1", MediaKind.Video, width = width, height = height),
            MediaAsset("unused", "content://2", MediaKind.Photo, width = 8000, height = 6000),
        ),
        layers = listOf(
            Layer(
                "L1",
                clips = listOf(
                    Clip("c", ClipType.Video, 0, 10 * second, MediaRef("used", 0, 10 * second)),
                ),
            ),
        ),
    )

    private fun ExportChoice.of(project: Project, support: EncoderSupport = EncoderSupport()) =
        settings(project, ExportSettings(), support)

    @Test
    fun sharpestIsAsLargeAsThePicturesOnTheTimeline() {
        val fourK = project(3840, 2160)
        assertEquals(Resolution.FHD, ExportChoice.Light.of(fourK).resolution)
        assertEquals(Resolution.UHD, ExportChoice.Sharpest.of(fourK).resolution)
        assertEquals(ExportQuality.Recommended, ExportChoice.Sharpest.of(fourK).quality)
    }

    @Test
    fun a1080pVideoIsNotBlownUpButGetsMoreData() {
        val sharpest = ExportChoice.Sharpest.of(project(1080, 1920))
        assertEquals(Resolution.FHD, sharpest.resolution)
        assertEquals(ExportQuality.High, sharpest.quality)
    }

    @Test
    fun thePhonesEncoderIsTheLimit() {
        val support = EncoderSupport(resolutions = setOf(Resolution.HD, Resolution.FHD))
        val sharpest = ExportChoice.Sharpest.of(project(3840, 2160), support)
        assertEquals(Resolution.FHD, sharpest.resolution)
    }

    @Test
    fun ownSettingsAreNeitherChoice() {
        val p = project(1080, 1920)
        ExportChoice.entries.forEach {
            assertEquals(it, chosen(p, it.of(p), EncoderSupport()))
        }
        assertNull(chosen(p, ExportSettings(customMbps = 9.0), EncoderSupport()))
    }

    @Test
    fun theTimeComesFromThisPhonesLastExport() {
        val pace = ExportPace(ApplicationProvider.getApplicationContext())
        val p = project(1080, 1920)
        assertNull(pace.seconds(p, ExportSettings()))

        // 300 frames of 1080p in 20 s of work, with a pause that does not count.
        pace.watch(running(paused = false), 0)
        pace.watch(running(paused = true), 15_000)
        pace.watch(running(paused = false), 60_000)
        pace.watch(done, 65_000)

        assertEquals(20, pace.seconds(p, ExportSettings()))
        assertEquals(80, pace.seconds(p, ExportSettings(resolution = Resolution.UHD)))
        assertNull(pace.seconds(p, ExportSettings(codec = VideoCodec.HEVC)))
    }

    @Test
    fun aCancelledExportTeachesNothing() {
        val pace = ExportPace(ApplicationProvider.getApplicationContext())
        pace.watch(running(paused = false), 0)
        pace.watch(ExportState.Idle, 1_000)
        assertNull(pace.seconds(project(1080, 1920), ExportSettings()))
    }

    private fun running(paused: Boolean) = ExportState.Running(
        projectId = "p",
        projectName = "p",
        fileName = "p.mp4",
        settings = ExportSettings(),
        width = 1080,
        height = 1920,
        progress = 0.5f,
        framesTotal = 300,
        paused = paused,
        secondsLeft = null,
    )

    private val done = ExportState.Done(
        projectId = "p",
        uri = "content://media/1",
        fileName = "p.mp4",
        sizeBytes = 1,
        durationUs = 10 * second,
        settings = ExportSettings(),
        width = 1080,
        height = 1920,
    )
}
