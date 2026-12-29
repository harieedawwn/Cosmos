package app.absentmotion.ui.cosmos

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.test.junit4.createComposeRule
import app.absentmotion.editor.EditorState
import app.absentmotion.engine.EngineThread
import app.absentmotion.library.AppSettings
import app.absentmotion.library.ProjectSaver
import app.absentmotion.library.ProjectStore
import app.absentmotion.library.Recovery
import app.absentmotion.model.Scene
import app.absentmotion.model.withTracksTimeline
import app.absentmotion.ui.editor.AddLibrary
import app.absentmotion.ui.editor.LocalRail
import app.absentmotion.ui.editor.LocalTablet
import app.absentmotion.ui.editor.LocalWide
import app.absentmotion.ui.theme.UiFontHost
import org.junit.After
import org.junit.Assert.assertEquals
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
class CosmosRecompositionTest {
    @get:Rule
    val compose = createComposeRule()

    @After
    fun tearDown() {
        cosmosRecompCounter = null
    }

    @Test
    fun movingPlayhead100StepsDoesNotRecomposeHeaderTransportTrayOrTracks() {
        val context = RuntimeEnvironment.getApplication()
        val root = File(context.filesDir, "recomp-${System.nanoTime()}").apply { mkdirs() }
        val store = ProjectStore(root)
        val recovery = Recovery(File(root, "recovery").apply { mkdirs() })
        val saver = ProjectSaver("recomp", store, recovery, failed = {}, executor = Executors.newSingleThreadScheduledExecutor())
        val settings = AppSettings(context)
        val engine = EngineThread(background = 0)
        val scene = Scene.parse(
            """
            <scene title="Sáng nay" width="1080" height="1920" fps="60" totalTime="10000" bgcolor="#ff121113">
              <shape id="1" startTime="0" endTime="5000" label="Clip 1"/>
              <shape id="2" startTime="5000" endTime="10000" label="Clip 2"/>
              <text id="3" startTime="1000" endTime="6000" label="Sáng nay"/>
            </scene>
            """.trimIndent(),
        ).withTracksTimeline(true)
        val state = EditorState("recomp", scene, store, engine, settings, saver, lookOnly = true)
        val cosmos = CosmosEditorState(state, context)
        val counts = LinkedHashMap<String, Int>()
        var drawTicks = 0
        var lastSeenFrame = -1

        cosmosRecompCounter = { key ->
            counts[key] = (counts[key] ?: 0) + 1
        }

        var rootView: android.view.View? = null
        val bitmap = android.graphics.Bitmap.createBitmap(360, 800, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)

        compose.setContent {
            rootView = androidx.compose.ui.platform.LocalView.current
            UiFontHost(settings) {
                CompositionLocalProvider(LocalWide provides false, LocalTablet provides false, LocalRail provides false) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .drawBehind {
                                if (state.playheadFrame != lastSeenFrame) {
                                    lastSeenFrame = state.playheadFrame
                                    drawTicks++
                                }
                            },
                    ) {
                        CosmosEditorFrame(
                            state = state,
                            cosmos = cosmos,
                            addLibrary = AddLibrary(),
                            onExit = {},
                            animate = false,
                            previewSlot = { Box(Modifier.fillMaxSize()) },
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.runOnUiThread { rootView?.draw(canvas) }
        // Baseline after initial composition and first draw settled
        val baselineHeader = counts["header"] ?: 0
        val baselineTransport = counts["transport"] ?: 0
        val baselineTray = counts["tray"] ?: 0
        val baselineTracks = counts["tracks"] ?: 0
        val baselineDraws = drawTicks

        assertTrue("Expected initial header composition", baselineHeader >= 1)
        assertTrue("Expected initial transport composition", baselineTransport >= 1)
        assertTrue("Expected initial tray composition", baselineTray >= 1)
        assertTrue("Expected initial tracks composition", baselineTracks >= 1)

        // Advance playhead 100 individual steps, flushing composition and draw after each step.
        for (step in 1..100) {
            compose.runOnUiThread {
                Snapshot.withMutableSnapshot {
                    state.frame = step
                }
            }
            compose.waitForIdle()
            compose.runOnUiThread { rootView?.draw(canvas) }
        }
        bitmap.recycle()

        val headerDelta = (counts["header"] ?: 0) - baselineHeader
        val transportDelta = (counts["transport"] ?: 0) - baselineTransport
        val trayDelta = (counts["tray"] ?: 0) - baselineTray
        val tracksDelta = (counts["tracks"] ?: 0) - baselineTracks
        val drawDelta = drawTicks - baselineDraws

        assertEquals("Header must not recompose while playhead moves", 0, headerDelta)
        assertEquals("Transport must not recompose while playhead moves", 0, transportDelta)
        assertEquals("Tray must not recompose while playhead moves", 0, trayDelta)
        assertEquals("Tracks (Timeline) must not recompose while playhead moves", 0, tracksDelta)
        assertEquals("Draw phase must observe every playhead step", 100, drawDelta)
    }
}
