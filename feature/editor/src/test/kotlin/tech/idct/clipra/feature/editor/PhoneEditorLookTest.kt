package tech.idct.clipra.feature.editor

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.core.model.Filters
import tech.idct.clipra.core.model.transformAt
import tech.idct.clipra.feature.editor.layers.MotionPath
import tech.idct.clipra.feature.editor.layers.TransformOverlay
import tech.idct.clipra.feature.editor.layers.rememberDrawnPart
import tech.idct.clipra.feature.editor.panel.EditorPanel
import tech.idct.clipra.feature.editor.panel.EffectActions
import tech.idct.clipra.feature.editor.panel.PanelActions
import java.util.Locale

/** The phone's editor beside docs/ref/ui-1, at three widths and with larger text. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [34])
class PhoneEditorLookTest(private val width: Int, private val fontScale: Float) {
    @get:Rule
    val folder = TemporaryFolder()

    @get:Rule
    val compose = createComposeRule()

    private val at = "${width}_${(fontScale * 10).toInt()}"

    private fun show(state: EditorUiState = PhoneScene.state, panel: EditorPanel? = null) =
        show(state, panel, CosmosMode.Edit)

    private fun show(state: EditorUiState, panel: EditorPanel?, mode: CosmosMode) {
        RuntimeEnvironment.setQualifiers("vi-w${width}dp-h844dp-xhdpi")
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        val context: Context = ApplicationProvider.getApplicationContext()
        val pictures = PhoneScene.pictures(context, folder.newFolder())
        compose.setContent {
            PhoneScene.Scaled(fontScale, mode) {
                EditorScreen(
                    state = state,
                    playing = false,
                    callbacks = PhoneScene.callbacks(),
                    preview = { PhoneScene.Preview() },
                    pictures = pictures,
                    panel = panel,
                    panelActions = PanelActions(
                        onClose = {},
                        effects = EffectActions(
                            name = { filterNames[it] ?: it },
                            pictures = { _, _, _ ->
                                Filters.all.associateWith { PhoneScene.effectPicture }
                            },
                        ),
                    ),
                    previewOverlay = { if (mode == CosmosMode.Effect) Handles(state) },
                )
            }
        }
        // The frames come from files, off the main thread.
        repeat(20) {
            compose.waitForIdle()
            Thread.sleep(15)
        }
        compose.waitForIdle()
    }

    private fun save(name: String) {
        compose.onRoot().captureRoboImage("src/test/screenshots/phone_${name}_$at.png")
        assertEquals(emptyList<String>(), compose.textsCut(within = "screen:Editor"))
    }

    private fun hold(xDp: Float) = compose.onNodeWithTag("tracks").performTouchInput {
        // The middle of the main track: the ruler, the words, the picture above it, then it.
        down(Offset(xDp.dp.toPx(), PhoneScene.MAIN_Y.dp.toPx()))
        advanceEventTime(400)
        move()
        up()
    }

    @Test
    fun edit() {
        show()
        compose.onNodeWithTag("main-tools").assertIsDisplayed()
        save("edit")
    }

    @Test
    fun clipChosen() {
        show(PhoneScene.state.copy(selectedClipId = "middle"))
        compose.onNodeWithTag("clip-tools").assertIsDisplayed()
        save("clip")
    }

    @Test
    fun petalsInTheMiddle() {
        show()
        hold(width / 2f)
        save("petals_middle")
    }

    @Test
    fun petalsAtTheLeftEdge() {
        show()
        hold(6f)
        save("petals_left")
    }

    @Test
    fun petalsAtTheRightEdge() {
        show()
        hold(width - 6f)
        save("petals_right")
    }

    @Test
    fun volume() {
        show(PhoneScene.state.copy(selectedClipId = "middle"), EditorPanel.Volume)
        save("volume")
    }

    /** What the editor's route lays over the preview for a chosen clip. */
    @Composable
    private fun Handles(state: EditorUiState) {
        val project = state.project!!
        val clip = state.selectedClipId?.let { project.findClip(it)?.second } ?: return
        val frame = project.format.outputSize
        MotionPath(clip, project.format)
        TransformOverlay(
            transform = clip.transformAt(state.playheadUs - clip.startUs),
            frame = frame,
            source = frame,
            onChange = {},
            onCommit = {},
            content = rememberDrawnPart(clip, frame),
        )
    }

    private val effect = PhoneScene.state.copy(project = PhoneScene.effectProject)

    @Test
    fun effect() {
        show(effect.copy(selectedClipId = "headline"), null, CosmosMode.Effect)
        save("effect")
    }

    @Test
    fun motion() {
        show(effect.copy(selectedClipId = "headline"), EditorPanel.Motion, CosmosMode.Effect)
        save("motion")
    }

    @Test
    fun shape() {
        show(effect.copy(selectedClipId = "circle"), EditorPanel.Shape, CosmosMode.Effect)
        save("shape")
    }

    @Test
    fun effects() {
        show(effect.copy(selectedClipId = "rose"), EditorPanel.Effects, CosmosMode.Effect)
        save("effects")
    }

    @Test
    fun blend() {
        show(effect.copy(selectedClipId = "daisy"), EditorPanel.Blend, CosmosMode.Effect)
        save("blend")
    }

    @Test
    fun color() {
        show(PhoneScene.state.copy(selectedClipId = "middle"), EditorPanel.Color)
        compose.onNodeWithTag("adjust:contrast").performClick()
        save("color")
    }

    companion object {
        private val filterNames = mapOf("mosaic" to "Ô vuông", "blur" to "Mờ", "glitch" to "Nhiễu")

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}dp {1}")
        fun sizes(): List<Array<Any>> = listOf(
            arrayOf(360, 1f),
            arrayOf(360, 1.3f),
            arrayOf(390, 1f),
            arrayOf(430, 1f),
            arrayOf(430, 1.3f),
        )
    }
}
