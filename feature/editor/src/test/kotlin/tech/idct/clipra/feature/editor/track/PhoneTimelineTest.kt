package tech.idct.clipra.feature.editor.track

import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.core.engine.preview.PreviewTuning
import tech.idct.clipra.core.model.edit.Edge
import tech.idct.clipra.feature.editor.EditorCallbacks
import tech.idct.clipra.feature.editor.EditorScreen
import tech.idct.clipra.feature.editor.EditorTool
import tech.idct.clipra.feature.editor.EditorUiState
import tech.idct.clipra.feature.editor.PhoneScene
import tech.idct.clipra.feature.editor.timeline.TimelineActions
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/** What a finger does on the phone's timeline, in the whole editor. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class PhoneTimelineTest {
    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()
    private var playhead by mutableLongStateOf(8_000_000L)
    private var state by mutableStateOf(PhoneScene.state.copy(playheadUs = 0))
    private var trimmedTo = 0L
    private var spent = 0f

    private val callbacks = EditorCallbacks(
        onClose = {}, onExport = {}, onPlayPause = {}, onUndo = {}, onRedo = {},
        onPickVisual = {}, onPickAudio = {}, onPickReplacement = {}, onSplit = {},
        onDuplicate = {}, onFreeze = {}, onLayers = {}, onCrop = {}, onDismissMessage = {},
        onTool = { calls += "tool:$it" },
        onDelete = { calls += "delete" },
        onExtract = { calls += "extract" },
        onPanel = { calls += "panel:$it" },
        onSplitAt = { id, at -> calls += "split $id at $at" },
        onEffect = { calls += "effect" },
        onMoveLayer = { id, to -> calls += "layer:$id to $to" },
        onHideLayer = { id, on -> calls += "hide:$id $on" },
        onLockLayer = { id, on -> calls += "lock:$id $on" },
        onAddShape = { calls += "shape" },
        timeline = TimelineActions(
            onSeek = { playhead = it.coerceIn(0, 24_000_000) },
            onZoom = { calls += "zoom" },
            onSelect = {
                calls += "select:$it"
                state = state.copy(selectedClipId = it)
            },
            onMove = { id, _, _ -> calls += "move:$id" },
            onTrim = { id, edge, to ->
                calls += "trim:$id:$edge"
                trimmedTo = to
            },
            onAddMedia = { calls += "add" },
        ),
    )

    private var mode by mutableStateOf(CosmosMode.Edit)

    private fun show(selected: String? = null) {
        state = state.copy(selectedClipId = selected)
        val time = { playhead }
        val zoom = { 40f }
        compose.setContent {
            ClipraTheme(mode = mode) {
                EditorScreen(
                    state = state,
                    playing = false,
                    callbacks = callbacks,
                    preview = {},
                    playheadUs = time,
                    dpPerSecond = zoom,
                )
            }
        }
        compose.waitForIdle()
    }

    private val mainY = PhoneScene.MAIN_Y.dp

    private fun touch(block: TouchInjectionScope.() -> Unit) =
        compose.onNodeWithTag("tracks").performTouchInput(block).also { compose.waitForIdle() }

    private fun TouchInjectionScope.at(x: Float) = Offset(x.dp.toPx(), mainY.toPx())

    private fun TouchInjectionScope.drag(from: Offset, byDp: Float, steps: Int = 20) {
        down(from)
        // What told the drag from a tap, which it does not move by.
        val slop = viewConfiguration.touchSlop / 1.dp.toPx()
        val step = byDp / steps
        spent = ceil(slop / abs(step)) * abs(step)
        repeat(steps) { moveBy(Offset(byDp.dp.toPx() / steps, 0f), delayMillis = 16) }
        // Rests before it lifts, so nothing is flung.
        repeat(8) { moveBy(Offset.Zero, delayMillis = 30) }
        up()
    }

    @Test
    fun aTapChoosesAClipAndATapBesideThemChoosesNone() {
        show()
        touch { click(at(195f)) }
        touch { click(Offset(195.dp.toPx(), 10.dp.toPx())) }
        assertEquals(listOf("select:middle", "select:null"), calls)
    }

    /** Hold, slide, release: each of the six petals runs its own command. */
    @Test
    fun aHoldAndASlideRunEachPetal() {
        show()
        val expected = listOf(
            "split middle at 8000000",
            "panel:Speed",
            "extract",
            "tool:${EditorTool.Cutout}",
            "delete",
            "effect",
        )
        expected.forEachIndexed { petal, command ->
            calls.clear()
            touch {
                down(at(195f))
                advanceEventTime(300)
                // Clockwise from the top.
                val angle = Math.toRadians(petal * 60.0 - 90)
                repeat(10) {
                    moveBy(Offset(cos(angle).toFloat(), sin(angle).toFloat()) * (8.dp.toPx()), 16)
                }
                up()
            }
            assertEquals(command, calls.last())
        }
    }

    /** At either edge the flower moves in, so every petal is whole on the screen. */
    @Test
    fun petalsStayOnTheScreenAtTheEdges() {
        listOf(3f, 195f, 387f).also { show() }.forEach { x ->
            touch {
                down(at(x))
                advanceEventTime(300)
                move()
                up()
            }
            val screen = compose.onRoot().getUnclippedBoundsInRoot()
            val ids = listOf("split", "speed", "extract", "cutout", "delete", "effect")
            ids.forEach { id ->
                val petal = compose.onNodeWithTag("petal:$id", useUnmergedTree = true)
                    .getUnclippedBoundsInRoot()
                assertTrue(
                    "$id at $x: $petal",
                    petal.left >= screen.left && petal.right <= screen.right &&
                        petal.top >= screen.top && petal.bottom <= screen.bottom,
                )
            }
            // A tap far from the petals closes them.
            compose.onNodeWithTag("petal-menu").performTouchInput { click(Offset(4f, 4f)) }
            compose.waitForIdle()
            compose.onNodeWithTag("petal-menu").assertDoesNotExist()
        }
    }

    /** One drag of a handle is one edit, however many steps it takes: one undo step. */
    @Test
    fun aTrimIsOneEditAndSnapsToThePlayhead() {
        show("middle")
        // middle ends at 10.2 s, 88 dp right of the playhead.
        touch { drag(at(195 + 88 + 12f), byDp = -40f) }
        assertEquals(listOf("trim:middle:${Edge.End}"), calls)
        assertEquals(10_200_000.0 - (40 - spent) * 25_000, trimmedTo.toDouble(), 60_000.0)

        calls.clear()
        touch { drag(at(195 + 88 + 12f), byDp = -(88f + spent - 3)) }
        assertEquals(listOf("trim:middle:${Edge.End}"), calls)
        assertEquals("caught by the playhead", 8_000_000L, trimmedTo)
    }

    @Test
    fun theGripMovesTheClipOnce() {
        show("middle")
        val grip = 195 + ((5.8f + 10.2f) / 2 - 8f) * 40
        touch { drag(at(grip), byDp = -90f) }
        assertEquals(listOf("move:middle"), calls)
    }

    /** Scrubbing moves the time by exactly the finger's way, less what told it from a tap. */
    @Test
    fun aDragScrubs() {
        show()
        touch { drag(at(100f), byDp = 80f) }
        assertEquals(8_000_000.0 - (80 - spent) * 25_000, playhead.toDouble(), 60_000.0)
        assertTrue(calls.isEmpty())
    }

    /** Nothing is composed while the timeline is scrubbed or a handle dragged, only drawn. */
    @Test
    fun nothingComposesWhileDragging() = composesNothing(at(195 + 88 + 12f, PhoneScene.MAIN_Y))

    @Test
    fun nothingComposesWhileDraggingInEffect() {
        mode = CosmosMode.Effect
        // The end of the chosen clip, on the lowest row, beside the names.
        composesNothing(at(118 + 136 + 88 + 12f, 24 + 3 * 44 + 18))
    }

    /** With the switches of P12 not even the clock. */
    @Test
    fun notEvenTheClockComposesWithReadyPictures() {
        PreviewTuning.set("Sheets,Clock")
        composesNothing(at(195 + 88 + 12f, PhoneScene.MAIN_Y), clock = 0)
        // A screen reader hears the time once it stands still.
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithTag("timecode").assertTextEquals(clockTenths(playhead))
    }

    @After
    fun switchesOff() = PreviewTuning.set("")

    private fun at(x: Float, y: Int) = x to y

    /** The middle of row [row] in Effect. */
    private fun TouchInjectionScope.row(x: Float, row: Int) =
        Offset(x.dp.toPx(), (24 + row * 44 + 18).dp.toPx())

    /** A name chooses its layer; held, it is carried to another place. */
    @Test
    fun aNameChoosesAndCarriesItsLayer() {
        mode = CosmosMode.Effect
        show()
        // From the top: the title (L4), the picture (L3), the music (L2), the videos (L1).
        touch { click(row(60f, 3)) }
        assertEquals(listOf("select:middle"), calls)
        calls.clear()
        touch {
            down(row(60f, 0))
            advanceEventTime(300)
            repeat(10) { moveBy(Offset(0f, 9.dp.toPx()), delayMillis = 16) }
            up()
        }
        assertEquals(listOf("layer:L4 to 1"), calls)
        assertNull(compose.onAllNodesWithTag("petal-menu").fetchSemanticsNodes().firstOrNull())
    }

    @Test
    fun theSignsOfAHiddenAndLockedLayerUndoThem() {
        mode = CosmosMode.Effect
        val project = PhoneScene.project
        val layers = project.layers.map {
            if (it.id == "L3") it.copy(hidden = true, locked = true) else it
        }
        state = state.copy(project = project.copy(layers = layers))
        show()
        touch { click(row(103f, 1)) }
        touch { click(row(70f, 1)) }
        assertEquals(listOf("lock:L3 false", "hide:L3 false"), calls)
    }

    /** The chosen bar is its own grip in Effect. */
    @Test
    fun theChosenBarMovesInEffect() {
        mode = CosmosMode.Effect
        show("over")
        // It plays from 8.4 s, just right of the playhead.
        touch { drag(row(254 + 70f, 1), byDp = 40f) }
        assertEquals(listOf("move:over"), calls)
    }

    /** The button under the layers opens six things to add. */
    @Test
    fun theAddButtonOpensItsPetals() {
        mode = CosmosMode.Effect
        show()
        compose.onNodeWithTag("add-media").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("petal-menu").assertExists()
        val shape = compose.onNodeWithTag("petal:add-shape", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        compose.onNodeWithTag("petal-menu").performTouchInput {
            click(
                Offset(
                    ((shape.left + shape.right) / 2).toPx(),
                    ((shape.top + shape.bottom) / 2).toPx(),
                ),
            )
        }
        assertEquals(listOf("shape"), calls)
    }

    @OptIn(InternalComposeTracingApi::class)
    private fun composesNothing(edge: Pair<Float, Int>, clock: Int? = null) {
        show("middle")
        val (x, y) = edge
        val composed = mutableListOf<String>()
        var tracing = false
        Composer.setTracer(
            object : CompositionTracer {
                override fun isTraceInProgress() = tracing

                override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) {
                    composed += info
                }

                override fun traceEventEnd() = Unit
            },
        )
        try {
            tracing = true
            touch {
                down(Offset(x.dp.toPx(), y.dp.toPx()))
                repeat(30) { moveBy(Offset(-1.dp.toPx(), 0f), delayMillis = 16) }
            }
            val trimming = composed.filter { "feature.editor" in it }
            touch { up() }
            assertEquals("while trimming", emptyList<String>(), trimming)

            state = state.copy(selectedClipId = null)
            compose.waitForIdle()
            assertTrue("the tracer sees compositions", composed.any { "EditorScreen" in it })
            composed.clear()
            val before = playhead
            touch {
                down(Offset(150.dp.toPx(), 10.dp.toPx()))
                repeat(30) { moveBy(Offset(2.dp.toPx(), 0f), delayMillis = 16) }
            }
            // Only the clock's text, ten times a second of the video.
            val (time, scrubbing) = composed.filter { "feature.editor" in it }
                .partition { "PlayheadTime" in it || "(TransportTime.kt" in it }
            println("the clock composed ${time.size} times in 30 moves")
            if (clock != null) assertEquals("the clock", clock, time.size)
            touch { up() }
            assertTrue("it scrubbed", abs(playhead - before) > 1_000_000)
            assertEquals("while scrubbing", emptyList<String>(), scrubbing)
        } finally {
            tracing = false
        }
    }
}
