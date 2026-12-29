package app.absentmotion.ui.cosmos

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import app.absentmotion.editor.EditorState
import app.absentmotion.effects.EffectCatalog
import app.absentmotion.engine.EngineThread
import app.absentmotion.library.AppSettings
import app.absentmotion.library.ProjectSaver
import app.absentmotion.library.ProjectStore
import app.absentmotion.library.Recovery
import app.absentmotion.model.PropRef
import app.absentmotion.model.Scene
import app.absentmotion.ui.theme.CosmosSide
import app.absentmotion.ui.theme.UiFontHost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "vi-rVN-w360dp-h800dp-xhdpi")
class CosmosEffectTouchTest {
    @get:Rule
    val compose = createComposeRule()

    private fun makeState(): EditorState {
        CosmosSideStore.clearMemoryForTest()
        val context = RuntimeEnvironment.getApplication()
        val root = File(context.filesDir, "p24-${System.nanoTime()}").apply { mkdirs() }
        val store = ProjectStore(root)
        val recovery = Recovery(File(root, "rec").apply { mkdirs() })
        val id = "p24-${System.nanoTime()}"
        val saver = ProjectSaver(id, store, recovery, failed = {}, executor = Executors.newSingleThreadScheduledExecutor())
        val settings = AppSettings(context)
        val engine = EngineThread(background = 0)
        val scene = Scene.parse(
            """
            <scene title="Effect" width="1080" height="1920" fps="30" totalTime="10000" bgcolor="#ff0e0e15">
              <text id="3" label="Sáng nay" startTime="0" endTime="10000" fillType="color">
                <transform>
                  <location value="540.0,960.0,0.0"/>
                  <scale value="1.0,1.0"/>
                </transform>
                <opacity value="1.0"/>
                <content>Sáng nay</content>
              </text>
            </scene>
            """.trimIndent(),
        )
        return EditorState(id, scene, store, engine, settings, saver, lookOnly = true).apply {
            selectedId = 3L
            frame = 0
        }
    }

    @Test
    fun twoKeyframesViaTouchesInterpolatePositionSizeAndOpacity() {
        val state = makeState()
        compose.setContent {
            val scope = rememberCoroutineScope()
            UiFontHost(state.settings) {
                androidx.compose.runtime.CompositionLocalProvider(
                    app.absentmotion.ui.editor.LocalEditorScope provides scope,
                ) {
                    Box(Modifier.size(360.dp, 312.dp)) {
                        CosmosMotionPanel(state = state, side = CosmosSide.Effect, onDone = {})
                    }
                }
            }
        }

        // --- POSITION: key at start (0ms), drag dot pad, move to end (5000ms), drag dot pad ---
        state.frame = 0
        compose.waitForIdle()
        compose.onNodeWithTag("cosmos-kf-toggle").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("cosmos-dot-pad").performTouchInput {
            down(center)
            moveBy(Offset(-100f, -60f), delayMillis = 12)
            moveBy(Offset(-100f, -60f), delayMillis = 12)
            up()
        }
        compose.waitForIdle()
        val posStart = state.scene.layerAt(3L, 0)!!.location.copyOf()

        state.frame = 150 // 5000ms
        compose.waitForIdle()
        compose.onNodeWithTag("cosmos-dot-pad").performTouchInput {
            down(center)
            moveBy(Offset(140f, 80f), delayMillis = 12)
            moveBy(Offset(140f, 80f), delayMillis = 12)
            up()
        }
        compose.waitForIdle()
        val posEnd = state.scene.layerAt(3L, 5000)!!.location.copyOf()
        val posMid = state.scene.layerAt(3L, 2500)!!.location.copyOf()

        assertEquals(2, state.scene.layer(3L)!!.keyframes(PropRef.Location).size)
        assertNotEquals("Position should differ between start and end", posStart[0], posEnd[0])
        assertTrue(
            "Mid X ($posMid[0]) should lie between start (${posStart[0]}) and end (${posEnd[0]})",
            posMid[0] in minOf(posStart[0], posEnd[0])..maxOf(posStart[0], posEnd[0]) &&
                abs(posMid[0] - posStart[0]) > 1f && abs(posEnd[0] - posMid[0]) > 1f,
        )

        // Prev/Next keyframe arrows jump in one tap.
        compose.onNodeWithTag("cosmos-kf-prev").performClick()
        compose.waitForIdle()
        assertEquals(0, state.frame)
        compose.onNodeWithTag("cosmos-kf-next").performClick()
        compose.waitForIdle()
        assertEquals(150, state.frame)

        // --- SIZE: switch to Cỡ tab, key at 0, drag ruler, move to 150, drag ruler ---
        compose.onNodeWithText("Cỡ").performClick()
        state.frame = 0
        compose.waitForIdle()
        compose.onNodeWithTag("cosmos-kf-toggle").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("cosmos-ruler").performTouchInput {
            down(center)
            moveBy(Offset(-90f, 0f), delayMillis = 12)
            moveBy(Offset(-90f, 0f), delayMillis = 12)
            up()
        }
        compose.waitForIdle()
        val sizeStart = state.scene.layerAt(3L, 0)!!.scale[0]

        state.frame = 150
        compose.waitForIdle()
        compose.onNodeWithTag("cosmos-ruler").performTouchInput {
            down(center)
            moveBy(Offset(140f, 0f), delayMillis = 12)
            moveBy(Offset(140f, 0f), delayMillis = 12)
            up()
        }
        compose.waitForIdle()
        val sizeEnd = state.scene.layerAt(3L, 5000)!!.scale[0]
        val sizeMid = state.scene.layerAt(3L, 2500)!!.scale[0]
        assertEquals(2, state.scene.layer(3L)!!.keyframes(PropRef.Scale).size)
        assertTrue(
            "Mid size ($sizeMid) should interpolate between $sizeStart and $sizeEnd",
            sizeMid > minOf(sizeStart, sizeEnd) && sizeMid < maxOf(sizeStart, sizeEnd),
        )

        // --- OPACITY: switch to Mờ tab, key at 0, drag ruler, move to 150, drag ruler ---
        compose.onNodeWithText("Mờ").performClick()
        state.frame = 0
        compose.waitForIdle()
        compose.onNodeWithTag("cosmos-kf-toggle").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("cosmos-ruler").performTouchInput {
            down(center)
            moveBy(Offset(-120f, 0f), delayMillis = 12)
            moveBy(Offset(-120f, 0f), delayMillis = 12)
            up()
        }
        compose.waitForIdle()
        val alphaStart = state.scene.layerAt(3L, 0)!!.opacity

        state.frame = 150
        compose.waitForIdle()
        compose.onNodeWithTag("cosmos-ruler").performTouchInput {
            down(center)
            moveBy(Offset(80f, 0f), delayMillis = 12)
            moveBy(Offset(80f, 0f), delayMillis = 12)
            up()
        }
        compose.waitForIdle()
        val alphaEnd = state.scene.layerAt(3L, 5000)!!.opacity
        val alphaMid = state.scene.layerAt(3L, 2500)!!.opacity
        assertEquals(2, state.scene.layer(3L)!!.keyframes(PropRef.Opacity).size)
        assertTrue(
            "Start ($alphaStart) and end ($alphaEnd) opacity should differ, mid=$alphaMid",
            abs(alphaEnd - alphaStart) > 0.02f &&
                alphaMid in minOf(alphaStart, alphaEnd)..maxOf(alphaStart, alphaEnd),
        )
    }

    @Test
    fun tappingChosenCurveOpensHandlesInSameSlot() {
        val state = makeState()
        state.edit { s ->
            s.update(3L) { l ->
                l.withKeyframeToggled(PropRef.Location, "540.0,960.0,0.0")
            }
        }
        state.frame = 150
        state.editSelected { it.withTransform("location", 700f, 800f, 0f) }
        state.frame = 75 // middle of stretch

        compose.setContent {
            UiFontHost(state.settings) {
                Box(Modifier.size(360.dp, 312.dp)) {
                    CosmosMotionPanel(state = state, side = CosmosSide.Effect, onDone = {})
                }
            }
        }
        // Pick curve #2 (EaseIn) once to apply it, then tap it again to open handles.
        compose.onNodeWithTag("cosmos-curve-2").performClick()
        compose.waitForIdle()
        assertEquals(2, cosmosCurvePresetIndex(state.selected!!.easing(PropRef.Location)))

        compose.onNodeWithTag("cosmos-curve-2").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("cosmos-curve-handles").assertIsDisplayed()
    }

    @Test
    fun curatedEffectsMatchSixGroupsAndSplitPrimaryParams() {
        val effectsDir = generateSequence(File(System.getProperty("user.dir") ?: ".")) { it.parentFile }
            .map { File(it, "shared/assets/effects") }
            .firstOrNull { File(it, "index.json").isFile }
            ?: File("shared/assets/effects")
        val catalog = EffectCatalog.parse("en") { name -> File(effectsDir, name).inputStream() }
        assertEquals(6, CosmosEffectGroup.entries.size)
        val allIds = CosmosEffectGroup.entries.flatMap { it.ids }
        assertEquals(40, allIds.size)
        for (id in allIds) {
            assertTrue("Missing curated effect $id in catalog", catalog.find(id) != null)
        }
        val blurDef = catalog.find("absent.gaussianblur")!!
        val (primary, _) = splitEffectParams(blurDef, blurDef.instance(), 0f, maxPrimary = 3)
        assertTrue("Expected 1..3 primary params for blur, got ${primary.size}", primary.size in 1..3)

        val glitchDef = catalog.find("absent.wavewarp")!!
        val (gp, gr) = splitEffectParams(glitchDef, glitchDef.instance(), 0f, maxPrimary = 3)
        assertEquals(3, gp.size)
        assertTrue("Expected extra params behind Thêm for wavewarp", gr.isNotEmpty())
    }
}
