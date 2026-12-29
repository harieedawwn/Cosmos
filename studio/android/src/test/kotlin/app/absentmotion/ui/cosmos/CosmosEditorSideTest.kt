package app.absentmotion.ui.cosmos

import app.absentmotion.editor.EditorState
import app.absentmotion.engine.EngineThread
import app.absentmotion.library.AppSettings
import app.absentmotion.library.ProjectSaver
import app.absentmotion.library.ProjectStore
import app.absentmotion.library.Recovery
import app.absentmotion.model.Scene
import app.absentmotion.model.withTracksTimeline
import app.absentmotion.ui.theme.CosmosSide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.Executors

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CosmosEditorSideTest {

    @Before
    fun clearSides() {
        CosmosSideStore.clearMemoryForTest()
    }

    private fun makeEditor(tracksTimeline: Boolean, id: String = "p-${System.nanoTime()}"): Pair<EditorState, CosmosEditorState> {
        val context = RuntimeEnvironment.getApplication()
        val root = File(context.filesDir, "side-test-${System.nanoTime()}").apply { mkdirs() }
        val store = ProjectStore(root)
        val recovery = Recovery(File(root, "recovery").apply { mkdirs() })
        val saver = ProjectSaver(id, store, recovery, failed = {}, executor = Executors.newSingleThreadScheduledExecutor())
        val settings = AppSettings(context)
        val engine = EngineThread(background = 0)
        val scene = Scene.parse(
            """
            <scene title="Sáng nay" width="1080" height="1920" fps="30" totalTime="12000" bgcolor="#ff121113">
              <shape id="1" startTime="0" endTime="5000" label="Clip 1"/>
              <shape id="2" startTime="5000" endTime="12000" label="Clip 2"/>
              <text id="3" startTime="2000" endTime="7000" label="Sáng nay"/>
            </scene>
            """.trimIndent(),
        ).withTracksTimeline(tracksTimeline)
        val state = EditorState(id, scene, store, engine, settings, saver, lookOnly = true)
        val cosmos = CosmosEditorState(state, context)
        return state to cosmos
    }

    @Test
    fun switchingSidesKeepsSelectionPlayheadZoomUndoAndPlayback() {
        val context = RuntimeEnvironment.getApplication()
        val (state, cosmos) = makeEditor(tracksTimeline = true, id = "keep-state")

        // Perform one edit so undo history is non-empty and redo is empty.
        state.edit { it.withTitle("Đã sửa") }
        assertTrue(state.canUndo)
        assertFalse(state.canRedo)

        state.selectedId = 2L
        state.frame = 75
        state.timelineZoom = 185f
        state.playing = true

        assertEquals(CosmosSide.Edit, cosmos.side)

        cosmos.switchSide(CosmosSide.Effect)
        assertEquals(CosmosSide.Effect, cosmos.side)
        assertEquals(2L, state.selectedId)
        assertEquals(75, state.frame)
        assertEquals(185f, state.timelineZoom, 0.001f)
        assertTrue(state.canUndo)
        assertFalse(state.canRedo)
        assertTrue(state.playing)
        assertEquals("Đã sửa", state.scene.title)

        // Switching back preserves everything as well.
        cosmos.switchSide(CosmosSide.Edit)
        assertEquals(CosmosSide.Edit, cosmos.side)
        assertEquals(2L, state.selectedId)
        assertEquals(75, state.frame)
        assertEquals(185f, state.timelineZoom, 0.001f)
        assertTrue(state.canUndo)
        assertFalse(state.canRedo)
        assertTrue(state.playing)

        // Side preference persists per project without altering scene XML.
        cosmos.switchSide(CosmosSide.Effect)
        assertEquals(CosmosSide.Effect, CosmosSideStore.load(context, "keep-state"))
        val reopened = CosmosEditorState(state, context)
        assertEquals(CosmosSide.Effect, reopened.side)
    }

    @Test
    fun initialSideFollowsSceneTrackModeWhenUnstored() {
        val (_, editCosmos) = makeEditor(tracksTimeline = true, id = "fresh-edit")
        assertEquals(CosmosSide.Edit, editCosmos.side)

        val (_, effectCosmos) = makeEditor(tracksTimeline = false, id = "fresh-effect")
        assertEquals(CosmosSide.Effect, effectCosmos.side)
    }
}
