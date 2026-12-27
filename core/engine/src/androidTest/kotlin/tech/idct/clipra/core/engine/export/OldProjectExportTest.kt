package tech.idct.clipra.core.engine.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.net.Uri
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
import tech.idct.clipra.core.model.ProjectJson
import tech.idct.clipra.core.model.Resolution
import tech.idct.clipra.core.model.export.ExportSettings
import java.io.File
import kotlin.math.abs

/**
 * A project from before the ready-made looks went (schema 2), with a cube between its pictures, an
 * effect and a text template, opens and exports: the cube is a dissolve and the effect is gone.
 */
@RunWith(AndroidJUnit4::class)
class OldProjectExportTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val folder = File(context.cacheDir, "old-project-test").apply { mkdirs() }

    private fun picture(name: String, color: Int): Uri {
        val file = File(folder, name)
        val bitmap = Bitmap.createBitmap(360, 640, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(color)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return Uri.fromFile(file)
    }

    private fun old(red: String, blue: String) = """
        {"version":2,"id":"old","name":"Old","layers":[
          {"id":"L1","clips":[
            {"id":"a","type":"Photo","startUs":0,"durationUs":2000000,
             "source":{"mediaId":"$red","inPointUs":0,"outPointUs":2000000},
             "effects":[{"type":"mono","strength":1.0}]},
            {"id":"b","type":"Photo","startUs":2000000,"durationUs":2000000,
             "source":{"mediaId":"$blue","inPointUs":0,"outPointUs":2000000}}]},
          {"id":"L2","clips":[
            {"id":"t","type":"Text","startUs":0,"durationUs":4000000,
             "transform":{"value":{"y":0.35}},
             "text":{"text":"Ngày hai","size":0.08,"effect":"neon"},
             "animation":{"enter":"typewriter","exit":"wave"}}]}],
         "transitions":[{"id":"x","layerId":"L1","cutTimeUs":2000000,"type":"cube",
           "durationUs":1000000}]}
    """

    @Test
    fun opensAndExports() = runBlocking {
        val red = MediaInspector.inspect(context, picture("red.png", Color.RED))
        val blue = MediaInspector.inspect(context, picture("blue.png", Color.BLUE))
        val project = ProjectJson().decode(old(red.id, blue.id)).copy(media = listOf(red, blue))
        val renderer = ExportRenderer(context, MediaCache(File(folder, "cache")))

        val rendered = renderer.render(
            project,
            ExportSettings(resolution = Resolution.HD),
            PauseGate(),
        ) {}

        try {
            MediaMetadataRetriever().use { video ->
                video.setDataSource(rendered.file.path)
                val length = video.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                assertEquals(4_000.0, length!!.toDouble(), 100.0)
                fun middle(atUs: Long): Int {
                    val frame =
                        video.getFrameAtTime(atUs, MediaMetadataRetriever.OPTION_CLOSEST)!!
                    return frame.getPixel(frame.width / 2, frame.height / 2)
                }
                assertNear(Color.RED, middle(500_000))
                assertNear(Color.rgb(128, 0, 128), middle(2_000_000))
                assertNear(Color.BLUE, middle(3_500_000))
            }
        } finally {
            rendered.file.delete()
            folder.deleteRecursively()
        }
        Unit
    }

    private fun assertNear(expected: Int, actual: Int) {
        val apart = maxOf(
            abs(Color.red(expected) - Color.red(actual)),
            abs(Color.green(expected) - Color.green(actual)),
            abs(Color.blue(expected) - Color.blue(actual)),
        )
        assertTrue(
            "#%06X, not #%06X".format(actual and 0xFFFFFF, expected and 0xFFFFFF),
            apart < 40,
        )
    }
}
