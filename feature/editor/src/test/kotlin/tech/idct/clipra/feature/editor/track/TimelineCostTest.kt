package tech.idct.clipra.feature.editor.track

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.RenderNode
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.theme.ClipraColors
import tech.idct.clipra.core.designsystem.theme.ClipraTypography
import tech.idct.clipra.feature.editor.PhoneScene
import java.lang.management.ManagementFactory
import kotlin.math.abs
import androidx.compose.ui.geometry.Size as DrawSize

/**
 * What a frame of a drag costs the main thread, drawn as it is and from sheets: how many drawing
 * commands, and how many bytes. Counts of a JVM, not milliseconds of a phone.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class TimelineCostTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var colors: ClipraColors
    private lateinit var type: ClipraTypography
    private lateinit var measurer: TextMeasurer
    private lateinit var graphics: GraphicsContext
    private lateinit var pictures: TrackPictures
    private val model = TrackModel.of(PhoneScene.project)
    private var playheadUs = 0L

    /** Counts the commands; a sheet is one, as it is for the phone's main thread. */
    private class Counting(bitmap: Bitmap) : android.graphics.Canvas(bitmap) {
        var commands = 0

        override fun isHardwareAccelerated() = true

        override fun drawRenderNode(node: RenderNode) {
            commands++
        }

        override fun drawPath(path: Path, paint: Paint) = count()

        override fun drawRect(l: Float, t: Float, r: Float, b: Float, paint: Paint) = count()

        override fun drawRoundRect(
            l: Float,
            t: Float,
            r: Float,
            b: Float,
            rx: Float,
            ry: Float,
            paint: Paint,
        ) = count()

        override fun drawCircle(x: Float, y: Float, radius: Float, paint: Paint) = count()

        override fun drawLine(x0: Float, y0: Float, x1: Float, y1: Float, paint: Paint) = count()

        override fun drawBitmap(b: Bitmap, src: Rect?, dst: Rect, paint: Paint?) = count()

        override fun drawBitmap(b: Bitmap, src: Rect?, dst: RectF, paint: Paint?) = count()

        override fun clipPath(path: Path): Boolean {
            commands++
            return true
        }

        private fun count() {
            commands++
        }
    }

    private class Cost(val commands: Double, val bytes: Long, val recorded: Int)

    @Before
    fun setUp() {
        pictures = PhoneScene.pictures(
            ApplicationProvider.getApplicationContext<Context>(),
            folder.root,
        )
        var loaded = false
        compose.setContent {
            ClipraTheme {
                colors = ClipraTheme.colors
                type = ClipraTheme.typography
                measurer = rememberTextMeasurer(cacheSize = 0)
                graphics = LocalGraphicsContext.current
                LaunchedEffect(Unit) {
                    pictures.load(model, 0, 24_000_000)
                    loaded = true
                }
            }
        }
        compose.waitUntil(30_000) { loaded }
    }

    /** [FRAMES] frames of a drag at 2 dp each, after a first round that measures the texts. */
    private fun drag(sheets: TrackSheets?, selected: String?): Cost = compose.runOnIdle {
        val painter = TrackPainter(colors, type, measurer, pictures, "?", "?")
        val state = TrackState({ playheadUs }, { DPS })
        state.size = DrawSize(WIDTH / DENSITY, HEIGHT / DENSITY)
        val choice = TrackChoice(selected, emptySet())
        val canvas = Counting(Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888))
        val target = Canvas(canvas)
        val scope = CanvasDrawScope()
        val threads = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
        val thread = Thread.currentThread().threadId()
        val size = DrawSize(WIDTH.toFloat(), HEIGHT.toFloat())
        fun frame() {
            scope.draw(Density(DENSITY), LayoutDirection.Ltr, target, size) {
                if (sheets != null) {
                    with(sheets) { draw(painter, model, state, choice) }
                } else {
                    with(painter) { draw(model, state, choice) }
                }
            }
        }
        fun round() {
            for (i in 0 until FRAMES) {
                playheadUs = START_US + i * STEP_US
                frame()
            }
        }
        repeat(3) { round() }
        val recorded = sheets?.recorded ?: 0
        canvas.commands = 0
        round()
        val commands = canvas.commands.toDouble() / FRAMES
        // One place of the timeline, all of it ready: what a frame leaves for the collector.
        repeat(20) { frame() }
        val before = threads.getThreadAllocatedBytes(thread)
        repeat(FRAMES) {
            playheadUs += STEP_US / 100
            frame()
        }
        val bytes = (threads.getThreadAllocatedBytes(thread) - before) / FRAMES
        Cost(commands, bytes, (sheets?.recorded ?: 0) - recorded)
    }

    private fun compare(selected: String?) {
        val direct = drag(null, selected)
        val sheets = drag(TrackSheets(graphics), selected)
        println(
            "timeline drag, chosen=$selected: ${direct.commands} -> ${sheets.commands} commands, " +
                "${direct.bytes} -> ${sheets.bytes} bytes a frame, ${sheets.recorded} sheets",
        )
        assertTrue("${sheets.commands} commands", sheets.commands * 3 < direct.commands)
        assertTrue("${sheets.bytes} bytes", sheets.bytes * 2 < direct.bytes)
        // 240 dp of 390: a sheet or two, never one a frame.
        assertTrue("${sheets.recorded} sheets", sheets.recorded <= 4)
    }

    @Test
    fun aDragMovesReadyPictures() = compare(selected = null)

    @Test
    fun aDragWithAChosenClipMovesReadyPictures() = compare(selected = "middle")

    /** The same picture either way, wherever the playhead stands, chosen clip or not. */
    @Test
    fun sheetsLookLikeTheTimeline() = compose.runOnIdle {
        for (look in listOf(TrackLook.Tracks, TrackLook.Layers)) {
            for (project in listOf(PhoneScene.project, PhoneScene.effectProject)) {
                for (selected in listOf(null, "middle", "title", "circle")) {
                    val model = TrackModel.of(project, look = look, beats = mapOf("song" to BEATS))
                    if (selected != null && model.clip(selected) == null) continue
                    val linked = setOf(model.clips.first().id)
                    sameLook(model, TrackChoice(selected, linked))
                }
            }
        }
    }

    private fun sameLook(model: TrackModel, choice: TrackChoice) {
        val painter = TrackPainter(colors, type, measurer, pictures, "?", "?")
        val state = TrackState({ playheadUs }, { DPS }, model.look)
        state.size = DrawSize(WIDTH / DENSITY, HEIGHT / DENSITY)
        val sheets = TrackSheets(graphics)
        val scope = CanvasDrawScope()
        val size = DrawSize(WIDTH.toFloat(), HEIGHT.toFloat())
        for (i in 0..60) {
            // Whole pixels, where the sheets stand exactly where the clips would.
            playheadUs = 4_000_000L + i * 200_000L
            val direct = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
            val moved = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
            scope.draw(
                Density(DENSITY),
                LayoutDirection.Ltr,
                Canvas(android.graphics.Canvas(direct)),
                size,
            ) {
                with(painter) { draw(model, state, choice) }
            }
            scope.draw(
                Density(DENSITY),
                LayoutDirection.Ltr,
                Canvas(android.graphics.Canvas(moved)),
                size,
            ) {
                with(sheets) { draw(painter, model, state, choice) }
            }
            val different = different(direct, moved)
            assertTrue(
                "${model.look} ${choice.selectedId} at $playheadUs: $different pixels",
                different <= MOST_DIFFERENT,
            )
        }
        assertTrue("sheets were used", sheets.recorded >= 3)
    }

    /** Pixels that differ by more than the smoothing of an edge. */
    private fun different(a: Bitmap, b: Bitmap): Int {
        val one = IntArray(WIDTH * HEIGHT).also { a.getPixels(it, 0, WIDTH, 0, 0, WIDTH, HEIGHT) }
        val two = IntArray(WIDTH * HEIGHT).also { b.getPixels(it, 0, WIDTH, 0, 0, WIDTH, HEIGHT) }
        return one.indices.count { i ->
            (0..24 step 8).any { abs((one[i] shr it and 0xFF) - (two[i] shr it and 0xFF)) > 32 }
        }
    }

    private companion object {
        val BEATS = listOf(1_000_000L, 5_000_000L, 9_000_000L)

        /** Of 343 200. */
        const val MOST_DIFFERENT = 40
        const val DENSITY = 2f
        const val WIDTH = 780
        const val HEIGHT = 440
        const val DPS = 40f
        const val FRAMES = 120
        const val START_US = 6_000_000L

        /** 2 dp. */
        const val STEP_US = 50_000L
    }
}
