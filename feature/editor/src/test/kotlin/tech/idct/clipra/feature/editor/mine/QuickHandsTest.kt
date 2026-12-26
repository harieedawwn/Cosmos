package tech.idct.clipra.feature.editor.mine

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import tech.idct.clipra.core.data.mine.AddSide
import tech.idct.clipra.core.data.mine.Arrangement
import tech.idct.clipra.core.data.mine.Bar
import tech.idct.clipra.core.data.mine.Hold
import tech.idct.clipra.core.data.mine.MyCosmos
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.feature.editor.EditorCallbacks
import tech.idct.clipra.feature.editor.EditorMessage
import tech.idct.clipra.feature.editor.EditorScreen
import tech.idct.clipra.feature.editor.PhoneScene
import tech.idct.clipra.feature.editor.timeline.TimelineActions
import kotlin.math.abs

/** The user's own editor: quick hands, the line, the arranged bars and the search. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "vi-w390dp-h844dp-xhdpi")
class QuickHandsTest {
    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()
    private var mine by mutableStateOf(MyCosmos())
    private var state by mutableStateOf(PhoneScene.state)
    private var mode by mutableStateOf(CosmosMode.Edit)

    private val callbacks = EditorCallbacks(
        onClose = {}, onExport = {}, onPlayPause = { calls += "play" },
        onUndo = { calls += "undo" }, onRedo = { calls += "redo" },
        onPickVisual = {}, onPickAudio = {}, onPickReplacement = {}, onSplit = {},
        onDuplicate = {}, onFreeze = {}, onLayers = {}, onCrop = {}, onDismissMessage = {},
        onTool = { calls += "tool:$it" },
        onDelete = {},
        onExtract = {},
        onPanel = { calls += "panel:$it" },
        timeline = TimelineActions(
            onSeek = { calls += "seek" },
            onZoom = { calls += "zoom" },
            onSelect = {
                calls += "select:$it"
                state = state.copy(selectedClipId = it)
            },
            onMove = { _, _, _ -> },
            onTrim = { _, _, _ -> },
            onAddMedia = {},
        ),
        quick = QuickActions(
            onLastPanel = { calls += "last:$it" },
            onOriginal = { calls += "original:$it" },
            onLoop = { calls += "loop" },
            onJump = { calls += "jump:$it" },
            onEffect = { calls += "effect:$it" },
            onTransition = { calls += "transition:$it" },
            onSay = { calls += "say:$it" },
            onChange = { mine = it(mine) },
        ),
    )

    private val playhead = { PhoneScene.state.playheadUs }
    private val zoom = { PhoneScene.state.dpPerSecond }

    private fun show() {
        compose.setContent {
            CompositionLocalProvider(LocalMine provides mine) {
                ClipraTheme(mode = mode) {
                    EditorScreen(
                        state = state,
                        playing = false,
                        callbacks = callbacks,
                        preview = { Box(Modifier.fillMaxSize()) },
                        // The same ones all along, as the route gives them.
                        playheadUs = playhead,
                        dpPerSecond = zoom,
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    private fun on(tag: String, block: TouchInjectionScope.() -> Unit) {
        compose.onNodeWithTag(tag).performTouchInput(block)
        compose.waitForIdle()
    }

    private fun TouchInjectionScope.fingers(count: Int, spread: Float = 0f) {
        repeat(count) { down(it, center + Offset((it - 1) * 60.dp.toPx(), 0f)) }
        repeat(4) { step ->
            repeat(count) { updatePointerBy(it, Offset((it - 0.5f) * spread, 0f)) }
            move(16)
        }
        repeat(count) { up(it) }
    }

    @Test
    fun twoFingersUndoAndThreeRedoOnce() {
        show()
        for (place in listOf("tracks", "preview")) {
            calls.clear()
            on(place) { fingers(2) }
            assertEquals(place, listOf("undo"), calls)
            calls.clear()
            on(place) { fingers(3) }
            assertEquals(place, listOf("redo"), calls)
        }
    }

    @Test
    fun aPinchZoomsAndUndoesNothing() {
        show()
        on("tracks") { fingers(2, spread = 20.dp.toPx()) }
        assertTrue("zoom" in calls)
        assertTrue(calls.none { it == "undo" || it == "redo" })
        calls.clear()
        on("preview") { fingers(2, spread = 20.dp.toPx()) }
        assertEquals(emptyList<String>(), calls)
    }

    /** One finger scrubs, another joins it: that was no tap, however short the second was. */
    @Test
    fun aDragOfTheTimelineIsNoneOfThem() {
        show()
        on("tracks") {
            down(0, center)
            repeat(10) { moveBy(0, Offset(6.dp.toPx(), 0f), 8) }
            down(1, center + Offset(80f, 0f))
            move(8)
            up(1)
            up(0)
        }
        assertTrue("seek" in calls)
        assertTrue(calls.none { it == "undo" || it.startsWith("last") || it.startsWith("jump") })
        // Two drags one after the other are no double tap.
        calls.clear()
        repeat(2) {
            on("tracks") {
                down(center)
                repeat(4) { moveBy(Offset(12.dp.toPx(), 0f), 8) }
                up()
            }
        }
        assertTrue(calls.none { it.startsWith("last") || it.startsWith("jump") })
    }

    @Test
    fun aDoubleTapOpensTheClipsLastPanel() {
        show()
        on("tracks") { twice(Offset(centerX, PhoneScene.MAIN_Y.dp.toPx())) }
        assertEquals(listOf("select:middle", "last:middle"), calls)
    }

    @Test
    fun aDoubleTapBesideTheClipsJumps() {
        show()
        on("tracks") { twice(Offset(30.dp.toPx(), 10.dp.toPx())) }
        assertEquals(listOf("select:null", "jump:false"), calls)
        calls.clear()
        on("tracks") {
            advanceEventTime(1_000)
            twice(Offset(width - 90.dp.toPx(), 10.dp.toPx()))
        }
        assertEquals(listOf("select:null", "jump:true"), calls)
    }

    private fun TouchInjectionScope.twice(at: Offset) {
        click(at)
        advanceEventTime(80)
        click(at)
    }

    @Test
    fun withThemOffATapIsATap() {
        mine = MyCosmos(gestures = false)
        show()
        on("tracks") { twice(Offset(centerX, PhoneScene.MAIN_Y.dp.toPx())) }
        on("tracks") { fingers(2) }
        on("preview") { fingers(2) }
        on("preview") {
            down(center)
            advanceEventTime(600)
            move()
            up()
        }
        assertTrue(calls.toString(), calls.none { it == "undo" || ":true" in it || "last" in it })
    }

    @Test
    fun restingOnThePreviewShowsTheOriginalUntilItLifts() {
        show()
        on("preview") {
            down(center)
            advanceEventTime(400)
            move()
        }
        assertEquals(listOf("original:true"), calls)
        on("preview") { up() }
        assertEquals(listOf("original:true", "original:false"), calls)
        calls.clear()
        on("preview") { click() }
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun holdingPlayLoopsTheChosenClip() {
        state = state.copy(selectedClipId = "middle")
        show()
        on("play") {
            down(center)
            advanceEventTime(700)
            move()
            up()
        }
        assertEquals(listOf("loop"), calls)
        on("play") { click() }
        assertEquals(listOf("loop", "play"), calls)
    }

    private val previewHeight get() = compose.onNodeWithTag(
        "preview",
    ).getUnclippedBoundsInRoot().height

    @Test
    fun theLineIsKeptForUprightAndADoubleTapBringsItBack() {
        show()
        val usual = previewHeight
        val left = Offset(20f, 40f)
        on("line") {
            down(left)
            repeat(20) { moveBy(Offset(0f, -8.dp.toPx()), 16) }
            up()
        }
        assertTrue("$usual $previewHeight", previewHeight < usual - 100.dp)
        assertEquals(setOf(Hold.Upright), mine.shares.keys)
        // Close to where it was it catches, and nothing is kept.
        val gone = usual - previewHeight - 4.dp
        on("line") {
            down(left)
            moveBy(Offset(0f, viewConfiguration.touchSlop), 16)
            repeat(20) { moveBy(Offset(0f, gone.toPx() / 20), 16) }
            up()
        }
        assertEquals(usual, previewHeight)
        assertEquals(emptyMap<Hold, Float>(), mine.shares)

        mine = mine.copy(shares = mapOf(Hold.Upright to 0.25f))
        compose.waitForIdle()
        assertTrue(previewHeight < usual)
        on("line") { twice(left) }
        assertEquals(usual, previewHeight)
    }

    @Test
    fun theLineComposesNeitherTimeline() {
        show()
        composesNothing()
        mode = CosmosMode.Effect
        compose.waitForIdle()
        composesNothing()
    }

    @OptIn(InternalComposeTracingApi::class)
    private fun composesNothing() {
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
        val before = previewHeight
        try {
            tracing = true
            on("line") {
                down(Offset(20f, 40f))
                repeat(30) { moveBy(Offset(0f, -3.dp.toPx()), 16) }
            }
            val dragged = composed.filter { "feature.editor" in it }
            assertTrue(abs((previewHeight - before).value) > 50)
            assertEquals("$mode", emptyList<String>(), dragged)
        } finally {
            tracing = false
            on("line") { up() }
        }
        mine = MyCosmos()
        compose.waitForIdle()
    }

    @Test
    fun theAddButtonStandsOnTheChosenSide() {
        show()
        val x = { compose.onNodeWithTag("add-media").getUnclippedBoundsInRoot().left }
        assertTrue(x() > 195.dp)
        mine = MyCosmos(addSide = AddSide.Left)
        compose.waitForIdle()
        assertTrue(x() < 100.dp)
    }

    /** A tool put away is gone from the bar at once, and the search still has it. */
    @Test
    fun aToolInTheDrawerIsStillFound() {
        state = state.copy(selectedClipId = "middle")
        mine = MyCosmos(bars = mapOf(Bar.Clip to Arrangement(listOf("delete"), listOf("cutout"))))
        show()
        compose.onNodeWithTag("tool:cutout").assertDoesNotExist()
        compose.onNodeWithTag("find-open").performClick()
        compose.onNodeWithTag("find-field").performTextInput("tach nen")
        compose.waitForIdle()
        compose.onNodeWithTag("found:tool:cutout").performClick()
        compose.waitForIdle()
        assertEquals(listOf("tool:Cutout"), calls)
        assertEquals(listOf("tool:cutout"), mine.recent)
        compose.onNodeWithTag("find").assertDoesNotExist()
    }

    @Test
    fun aCommandSaysWhatItNeeds() {
        show()
        compose.onNodeWithTag("find-open").performClick()
        compose.onNodeWithTag("find-field").performTextInput("dao nguoc")
        compose.waitForIdle()
        compose.onNodeWithTag("found:tool:reverse").performClick()
        assertEquals(listOf("say:${EditorMessage.SelectMoving}"), calls)
        compose.waitForIdle()
        compose.onNodeWithTag("find-open").performClick()
        compose.onNodeWithTag("find-field").performTextInput("dissolve")
        compose.waitForIdle()
        compose.onNodeWithTag("found:transition:dissolve").performClick()
        assertEquals("transition:dissolve", calls.last())
    }

    @Test
    fun holdingTheBarArrangesIt() {
        show()
        on("tray") {
            down(center)
            advanceEventTime(700)
            move()
            up()
        }
        compose.onNodeWithTag("arrange").assertIsDisplayed()
        assertTrue(calls.toString(), calls.isEmpty())
        // A tap puts a tool away; dragged to the front, another comes first.
        on("arrange-board") { click(place("arrange:text")) }
        assertTrue("text" in mine.bars.getValue(Bar.Edit).hidden)
        val to = place("arrange:cut")
        val from = place("arrange:color")
        on("arrange-board") {
            down(from)
            advanceEventTime(200)
            move()
            repeat(20) { moveBy((to - from) / 20f, 16) }
            up()
        }
        assertEquals("color", mine.bars.getValue(Bar.Edit).shown.first())
        compose.onNodeWithTag("arrange-reset").performClick()
        compose.waitForIdle()
        assertEquals(emptyMap<Bar, Arrangement>(), mine.bars)
        compose.onNodeWithTag("arrange-done").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("group:text").assertExists()
    }

    /** Two petals change places with two taps; there are six whatever happens. */
    @Test
    fun petalsAreSwapped() {
        show()
        compose.onNodeWithTag("tray").performTouchInput { longPress() }
        compose.waitForIdle()
        compose.onNodeWithTag("tab:${Bar.EditPetals.name}").performClick()
        compose.waitForIdle()
        for (id in listOf("split", "volume")) {
            compose.onNodeWithTag("arrange:$id").performSemanticsClick()
        }
        val shown = mine.bars.getValue(Bar.EditPetals).shown
        assertEquals("volume", shown.first())
        assertEquals(6, shown.size)
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.performSemanticsClick() {
        fetchSemanticsNode().config[SemanticsActions.OnClick].action!!.invoke()
        compose.waitForIdle()
    }

    private fun TouchInjectionScope.longPress() {
        down(center)
        advanceEventTime(700)
        move()
        up()
    }

    /** The middle of a tool, in the board. */
    private fun place(tag: String): Offset {
        val board = compose.onNodeWithTag("arrange-board").fetchSemanticsNode().positionInRoot
        val tool = compose.onNodeWithTag(tag).fetchSemanticsNode()
        return tool.positionInRoot - board +
            Offset(tool.size.width / 2f, tool.size.height / 2f)
    }
}
