package app.absentmotion.ui.cosmos

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import app.absentmotion.editor.EditorState
import app.absentmotion.editor.MainTrack
import app.absentmotion.engine.EngineThread
import app.absentmotion.library.AppSettings
import app.absentmotion.library.ProjectSaver
import app.absentmotion.library.ProjectStore
import app.absentmotion.library.Recovery
import app.absentmotion.model.Scene
import app.absentmotion.model.withTracksTimeline
import app.absentmotion.ui.editor.Drag
import app.absentmotion.ui.editor.Hit
import app.absentmotion.ui.editor.TimelineView
import app.absentmotion.ui.theme.CosmosSide
import app.absentmotion.ui.theme.UiFontHost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.concurrent.Executors

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "vi-rVN-w360dp-h800dp-xhdpi")
class CosmosEditTouchTest {
    @get:Rule
    val compose = createComposeRule()

    private fun makeState(lookOnly: Boolean = false): EditorState {
        CosmosSideStore.clearMemoryForTest()
        val context = RuntimeEnvironment.getApplication()
        val root = File(context.filesDir, "p23-${System.nanoTime()}").apply { mkdirs() }
        val store = ProjectStore(root)
        val recovery = Recovery(File(root, "rec").apply { mkdirs() })
        val id = "p23-${System.nanoTime()}"
        val saver = ProjectSaver(id, store, recovery, failed = {}, executor = Executors.newSingleThreadScheduledExecutor())
        val settings = AppSettings(context)
        val engine = EngineThread(background = 0)
        val scene = Scene.parse(
            """
            <scene title="Touch" width="1080" height="1920" fps="30" totalTime="9000" bgcolor="#ff121113" mainTrack="true">
              <shape id="1" label="A" startTime="0" endTime="2999" fillType="color" s=".rect"/>
              <shape id="2" label="B" startTime="3000" endTime="5999" fillType="color" s=".rect"/>
              <shape id="3" label="C" startTime="6000" endTime="8999" fillType="color" s=".rect"/>
            </scene>
            """.trimIndent(),
        ).withTracksTimeline(true)
        return EditorState(id, scene, store, engine, settings, saver, lookOnly = lookOnly)
    }

    @Test
    fun splitViaCutToolRowSplitsMainClipWithoutGap() {
        val state = makeState(lookOnly = true)
        state.selectedId = 2L
        state.frame = 135 // 4500ms, middle of clip B (3000..5999)
        val cosmos = CosmosEditorState(state, RuntimeEnvironment.getApplication(), CosmosSide.Edit)
        compose.setContent {
            val scope = rememberCoroutineScope()
            UiFontHost(state.settings) {
                androidx.compose.runtime.CompositionLocalProvider(
                    app.absentmotion.ui.editor.LocalEditorScope provides scope,
                ) {
                    Box(Modifier.size(360.dp, 300.dp)) {
                        CosmosCutToolRow(state, cosmos, CosmosSide.Edit, onDone = {})
                    }
                }
            }
        }
        compose.onNodeWithText("Tách").performClick()
        compose.waitForIdle()
        val clips = MainTrack.clips(state.scene)
        assertEquals(4, clips.size)
        for (i in 0 until clips.lastIndex) {
            assertEquals(clips[i].endTime + 1, clips[i + 1].startTime)
        }
    }

    @Test
    fun petalClampsInsideBothEdgesAndHitTestsAllSixClockwise() {
        val area = Size(360f, 800f)
        val left = CosmosPetalGeometry.place(Offset(10f, 600f), area)
        val right = CosmosPetalGeometry.place(Offset(350f, 600f), area)
        assertTrue(left.x >= CosmosPetalGeometry.REACH_ACROSS + CosmosPetalGeometry.MARGIN - 0.01f)
        assertTrue(right.x <= area.width - CosmosPetalGeometry.REACH_ACROSS - CosmosPetalGeometry.MARGIN + 0.01f)

        // All 6 petals hit-test clockwise starting from top (0 = Split, 5 = OpenEffect).
        for (i in 0 until CosmosPetalGeometry.COUNT) {
            val dir = CosmosPetalGeometry.direction(i)
            val hit = CosmosPetalGeometry.petalAt(dir * CosmosPetalGeometry.LABEL_AT)
            assertEquals("petal $i", i, hit)
        }
        // Center heart and far outside return null.
        assertNull(CosmosPetalGeometry.petalAt(Offset(5f, 5f)))
        assertNull(CosmosPetalGeometry.petalAt(Offset(0f, -250f)))

        val state = CosmosPetalMenuState()
        val fired = mutableListOf<CosmosPetalId>()
        val items = CosmosPetalId.entries.map { id ->
            CosmosPetal(id, id.name, enabled = true, effectLining = id == CosmosPetalId.OpenEffect) {
                fired += id
            }
        }
        state.area = area
        state.openAtDp(Offset(180f, 400f), 1L, "0:03", items)
        assertTrue(state.isOpen)
        val effectPos = state.center!! + CosmosPetalGeometry.direction(5) * CosmosPetalGeometry.LABEL_AT
        state.tap(effectPos)
        assertEquals(listOf(CosmosPetalId.OpenEffect), fired)
        assertTrue(!state.isOpen)
    }

    @Test
    fun mainTrackLiftAndDragReordersClipsAndEmptyTapClearsSelection() {
        val state = makeState()
        state.selectedId = 1L
        state.frame = 45 // 1500ms centered
        lateinit var view: TimelineView
        compose.setContent {
            val scope = rememberCoroutineScope()
            view = TimelineView(state, Density(1f), scope).apply {
                cosmosMode = true
                cosmosSide = CosmosSide.Edit
                resizeViewport(IntSize(360, 130))
            }
        }
        compose.waitForIdle()
        state.timelineZoom = 30f // 30 dp per second -> 3s clip = 90dp wide

        // Empty timeline tap clears selection.
        view.tap(Hit.Empty)
        assertNull(state.selectedId)

        // Lift clip 1 (0..2999ms) and drag horizontally past clips 2 & 3 (+240px).
        val startX = view.timeScale().x(1500f)
        val y = view.rowTop(0) + 20f
        assertTrue(view.lift(1L, Offset(startX, y), slop = 4f, moves = true))
        view.liftDrag(Offset(startX + 240f, y), pushing = true)
        assertEquals(2, view.mainLiftTargetIdx)
        assertTrue(view.mainLiftOffsets.isNotEmpty())
        view.endDrag(Drag.Lift, Velocity.Zero, lifted = true)

        assertEquals(listOf(2L, 3L, 1L), MainTrack.clips(state.scene).map { it.id })
        assertTrue(state.canUndo)
        state.undo()
        assertEquals(listOf(1L, 2L, 3L), MainTrack.clips(state.scene).map { it.id })
    }

    @Test
    fun rulerGainCurveMovesFineWhenSlowAndCoarseWhenFast() {
        val feel = CosmosPadFeel()
        val axis = CosmosPadAxis(range = -100f..100f, default = 0f, unit = 1f, snaps = emptyList(), step = 1f)

        // Slow drag: 60 dp total in 3000 ms (20 dp/s <= slowSpeed)
        val slowSpeed = CosmosPadSpeed { feel }
        val slowDrag = CosmosPadDrag(axis, 0f) { feel }
        repeat(60) {
            slowDrag.move(1f, slowSpeed.gain(1f, 0f, 50L))
        }

        // Fast drag: 60 dp total in 40 ms (1500 dp/s >= fastSpeed)
        val fastSpeed = CosmosPadSpeed { feel }
        val fastDrag = CosmosPadDrag(axis, 0f) { feel }
        repeat(6) {
            fastDrag.move(10f, fastSpeed.gain(10f, 0f, 6L))
        }

        assertTrue("Expected fast (${fastDrag.value}) > 3x slow (${slowDrag.value})", fastDrag.value > slowDrag.value * 3f)

        // Verify live Compose ruler updates value on drag.
        val state = makeState()
        var committed: Float? = null
        compose.setContent {
            UiFontHost(state.settings) {
                Box(Modifier.size(360.dp, 120.dp)) {
                    CosmosRulerControl(
                        label = "Tương phản",
                        value = 0f,
                        axis = axis,
                        format = { if (it > 0) "+${it.toInt()}" else "${it.toInt()}" },
                        side = CosmosSide.Edit,
                        hapticsEnabled = false,
                        onChange = {},
                        onCommit = { committed = it },
                    )
                }
            }
        }
        compose.onNodeWithTag("cosmos-ruler").performTouchInput {
            down(center)
            moveBy(Offset(80f, 0f), delayMillis = 16)
            moveBy(Offset(80f, 0f), delayMillis = 16)
            up()
        }
        compose.waitForIdle()
        assertNotNull("Expected ruler drag to commit a value", committed)
        assertTrue("Expected positive change after rightward drag, got $committed", (committed ?: 0f) > 0f)
    }
}
