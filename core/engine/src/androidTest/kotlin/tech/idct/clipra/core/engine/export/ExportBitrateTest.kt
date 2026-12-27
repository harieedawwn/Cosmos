package tech.idct.clipra.core.engine.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import tech.idct.clipra.core.engine.media.MediaCache
import tech.idct.clipra.core.engine.media.MediaInspector
import tech.idct.clipra.core.engine.render.PauseGate
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.FrameRate
import tech.idct.clipra.core.model.Layer
import tech.idct.clipra.core.model.MediaRef
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.Resolution
import tech.idct.clipra.core.model.export.ExportSettings
import java.io.File
import kotlin.math.abs
import kotlin.random.Random

/**
 * A 60 fps export gets the video bitrate it asks for (#228). The encoder was told 30 fps, and
 * one whose rate control spends the bitrate per frame by that wrote twice as much. Another
 * picture of noise in every frame makes the encoder use all of its bitrate.
 */
@RunWith(AndroidJUnit4::class)
class ExportBitrateTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext

    /**
     * Grey with grain, another one for every [seed]. Grain as strong as pure noise can't be written
     * at any bitrate asked for.
     */
    private fun noise(seed: Int): Uri {
        val file = File(context.cacheDir, "export-bitrate-test/noise-$seed.png")
        file.parentFile!!.mkdirs()
        val random = Random(seed)
        val pixels = IntArray(NOISE_SIDE * NOISE_SIDE) {
            val grey = 128 + random.nextInt(-GRAIN, GRAIN)
            Color.rgb(grey, grey, grey)
        }
        val bitmap = Bitmap.createBitmap(
            pixels,
            NOISE_SIDE,
            NOISE_SIDE,
            Bitmap.Config.ARGB_8888,
        )
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return Uri.fromFile(file)
    }

    @Test
    fun aSixtyFpsExportGetsTheBitrateItAsksFor() = runBlocking {
        val pictures = List(PICTURES) { MediaInspector.inspect(context, noise(it)) }
        val project = Project(
            id = "export-bitrate-test",
            name = "Export bitrate test",
            media = pictures,
            layers = listOf(
                Layer(
                    "L1",
                    clips = List(FRAMES) { frame ->
                        val from = frame * DURATION_US / FRAMES
                        val length = (frame + 1) * DURATION_US / FRAMES - from
                        Clip(
                            "frame-$frame",
                            ClipType.Photo,
                            from,
                            length,
                            MediaRef(pictures[frame % PICTURES].id, 0, length),
                        )
                    },
                ),
            ),
        )
        // 720p asks for 11.25 Mb/s at 60 fps: within reach of the emulators' software encoder.
        val settings = ExportSettings(resolution = Resolution.HD, frameRate = FrameRate.Fps60)
        val renderer = ExportRenderer(
            context,
            MediaCache(File(context.cacheDir, "export-bitrate-test/cache")),
        )

        val rendered = renderer.render(project, settings, PauseGate()) {}

        try {
            val video = VideoTrack.of(rendered.file)
            val ratio = video.bitrate / settings.videoBitrate
            Log.i(
                "ExportBitrateTest",
                "720p 60 fps: ${video.frames} frames, video ${video.bitrate.toLong()} b/s for " +
                    "${settings.videoBitrate} (${"%.0f".format(100 * ratio)}%)",
            )
            // Three seconds at 60 frames a second.
            assertTrue("${video.frames} frames", abs(video.frames - FRAMES) <= 2)
            assertTrue(
                "video ${video.bitrate.toLong()} b/s for ${settings.videoBitrate}",
                ratio in 0.85..1.15,
            )
        } finally {
            rendered.file.delete()
        }
        Unit
    }

    /** The video track of an MP4: its frames and bitrate, from the samples' sizes. */
    private class VideoTrack(val frames: Int, val bitrate: Double) {
        companion object {
            fun of(file: File): VideoTrack {
                val extractor = MediaExtractor()
                try {
                    extractor.setDataSource(file.path)
                    val track = (0 until extractor.trackCount).first {
                        val mime = extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)
                        mime.orEmpty().startsWith("video/")
                    }
                    extractor.selectTrack(track)
                    var frames = 0
                    var bytes = 0L
                    while (extractor.sampleSize >= 0) {
                        frames++
                        bytes += extractor.sampleSize
                        extractor.advance()
                    }
                    val durationUs = extractor.getTrackFormat(track)
                        .getLong(MediaFormat.KEY_DURATION)
                    assertEquals(DURATION_US.toDouble(), durationUs.toDouble(), 50_000.0)
                    return VideoTrack(frames, bytes * 8 * 1_000_000.0 / durationUs)
                } finally {
                    extractor.release()
                }
            }
        }
    }

    private companion object {
        const val DURATION_US = 3_000_000L
        const val FRAMES = 180
        const val PICTURES = 6
        const val NOISE_SIDE = 720
        const val GRAIN = 24
    }
}
