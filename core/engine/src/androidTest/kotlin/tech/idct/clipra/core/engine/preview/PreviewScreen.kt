package tech.idct.clipra.core.engine.preview

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.media.ImageReader
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.fail
import tech.idct.clipra.core.engine.media.MediaCache
import tech.idct.clipra.core.engine.media.MediaInspector
import tech.idct.clipra.core.engine.render.CanvasClips
import tech.idct.clipra.core.engine.render.LayerCompositor
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Format
import tech.idct.clipra.core.model.MediaAsset
import tech.idct.clipra.core.model.MediaRef
import tech.idct.clipra.core.model.Project
import java.io.File
import java.util.Collections

/** A preview on a surface of its own, whose pictures' centres a test can look at. */
internal class PreviewScreen(name: String, private val format: Format = Format()) {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val root = File(context.cacheDir, name).apply { mkdirs() }
    private val thread = HandlerThread("screen-reader").apply { start() }
    private val size = PreviewPlayer.previewSize(format)
    private val reader = ImageReader.newInstance(size.width, size.height, PixelFormat.RGBA_8888, 3)

    /** The hue of each picture's centre, in order. */
    val seen: MutableList<Hue> = Collections.synchronizedList(ArrayList())

    /** The times the compositor drew, in order. */
    val drawnUs: MutableList<Long> = Collections.synchronizedList(ArrayList())
    lateinit var player: PreviewPlayer
        private set

    enum class Hue { Red, Green, Blue, Cyan, Black, White, Other }

    init {
        reader.setOnImageAvailableListener({ r ->
            r.acquireLatestImage()?.use { image ->
                val plane = image.planes[0]
                val at = image.height / 2 * plane.rowStride + image.width / 2 * plane.pixelStride
                val (red, green, blue) = List(3) { plane.buffer.get(at + it).toInt() and 0xFF }
                seen += hueOf(Color.rgb(red, green, blue))
            }
        }, Handler(thread.looper))
        CanvasClips.make(context, format.frameRate.fps)
        onMain {
            val listener = LayerCompositor.Listener { timeUs, _ -> drawnUs += timeUs }
            player = PreviewPlayer(context, MediaCache(File(root, "cache")), listener)
            player.attach(reader.surface, size.width, size.height)
        }
    }

    fun video(asset: String, sound: Boolean = false): MediaAsset {
        val file = File(root, asset.substringAfterLast('/'))
        instrumentation.context.assets.open(asset).use { input ->
            file.outputStream().use { input.copyTo(it) }
        }
        return MediaInspector.inspect(context, Uri.fromFile(file)).copy(hasAudio = sound)
    }

    fun onMain(run: () -> Unit) = instrumentation.runOnMainSync(run)

    fun show(project: Project, positionUs: Long) = onMain { player.setProject(project, positionUs) }

    /** Waits until the newest picture is [hue]. */
    fun await(hue: Hue, why: String) {
        val end = SystemClock.elapsedRealtime() + WAIT_MS
        while (seen.lastOrNull() != hue) {
            if (SystemClock.elapsedRealtime() > end) fail("$why: no $hue after ${seen.takeLast(5)}")
            SystemClock.sleep(10)
        }
        // Nothing on its way takes its place.
        SystemClock.sleep(STILL_MS)
        if (seen.last() != hue) fail("$why: $hue didn't stay, ${seen.last()} came")
    }

    /** Waits, while playing, until a picture after now is [hue]. */
    fun awaitNext(hue: Hue) {
        seen.clear()
        val end = SystemClock.elapsedRealtime() + WAIT_MS
        while (hue !in seen.toList()) {
            if (SystemClock.elapsedRealtime() > end) fail("No $hue after ${seen.takeLast(5)}")
            SystemClock.sleep(10)
        }
    }

    fun release() {
        onMain { player.release() }
        reader.close()
        thread.quitSafely()
        root.deleteRecursively()
    }

    companion object {
        private const val WAIT_MS = 15_000L
        private const val STILL_MS = 600L

        private fun hueOf(color: Int): Hue {
            val (r, g, b) = listOf(Color.red(color), Color.green(color), Color.blue(color))
                .map {
                    if (it > 200) {
                        2
                    } else if (it < 80) {
                        0
                    } else {
                        1
                    }
                }
            return when {
                r == 0 && g == 0 && b == 0 -> Hue.Black
                r == 2 && g == 2 && b == 2 -> Hue.White
                r > 0 && g == 0 && b == 0 -> Hue.Red
                r == 0 && g > 0 && b == 0 -> Hue.Green
                r == 0 && g == 0 && b > 0 -> Hue.Blue
                r == 0 && g > 0 && b > 0 -> Hue.Cyan
                else -> Hue.Other
            }
        }

        /** [asset] from [inUs] for [lengthUs], shown at [startUs]. */
        fun clip(id: String, asset: MediaAsset, startUs: Long, inUs: Long, lengthUs: Long) = Clip(
            id,
            ClipType.Video,
            startUs,
            lengthUs,
            MediaRef(asset.id, inUs, inUs + lengthUs),
        )
    }
}
