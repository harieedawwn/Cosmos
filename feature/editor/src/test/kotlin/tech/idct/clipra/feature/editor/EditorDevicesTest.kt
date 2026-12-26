package tech.idct.clipra.feature.editor

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import tech.idct.clipra.core.data.mine.MyCosmos
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.core.testing.Device
import tech.idct.clipra.core.testing.before
import tech.idct.clipra.feature.editor.mine.LocalMine
import tech.idct.clipra.feature.editor.mine.QuickActions
import tech.idct.clipra.feature.editor.panel.EditorPanel

/** The phone's editor in Vietnamese in every window it has to fit (P06); the tablet has its own. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [34])
class EditorDevicesTest(private val device: Device) {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(before { device.use() }).around(compose)

    @get:Rule
    val folder = TemporaryFolder()

    private var mine by mutableStateOf(MyCosmos())

    private fun show(
        state: EditorUiState = PhoneScene.state,
        mode: CosmosMode = CosmosMode.Edit,
        panel: EditorPanel? = null,
        givingLook: Boolean = false,
    ) {
        val context: Context = ApplicationProvider.getApplicationContext()
        val pictures = PhoneScene.pictures(context, folder.newFolder())
        compose.setContent {
            val density = Density(LocalDensity.current.density, device.fontScale)
            CompositionLocalProvider(
                LocalDensity provides density,
                LocalMine provides mine,
            ) {
                ClipraTheme(mode = mode) {
                    EditorScreen(
                        state = state,
                        playing = false,
                        callbacks = PhoneScene.callbacks(
                            quick = QuickActions(onChange = { mine = it(mine) }),
                        ),
                        preview = { PhoneScene.Preview() },
                        pictures = pictures,
                        panel = panel,
                        givingLook = givingLook,
                    )
                }
            }
        }
        compose.runOnUiThread { device.cover(compose.activity) }
        settle()
    }

    /** The frames come from files, off the main thread. */
    private fun settle() {
        repeat(20) {
            compose.waitForIdle()
            Thread.sleep(15)
        }
        compose.waitForIdle()
    }

    private fun save(name: String) {
        compose.onRoot().captureRoboImage("src/test/screenshots/device_${name}_$device.png")
        assertEquals(emptyList<String>(), compose.textsCut(within = "screen:Editor"))
    }

    private val effect = PhoneScene.state.copy(project = PhoneScene.effectProject)

    /** The ruler, the main track and the tools are in view, whatever the window. */
    @Test
    fun editor() {
        show()
        save("editor")
        val tracks = compose.onNodeWithTag("tracks").getUnclippedBoundsInRoot()
        assertTrue("$tracks", tracks.height >= 76.dp)
        compose.onNodeWithTag("export").assertIsDisplayed()
    }

    @Test
    fun effect() {
        show(effect.copy(selectedClipId = "headline"), CosmosMode.Effect)
        save("effect")
    }

    @Test
    fun effects() {
        show(effect.copy(selectedClipId = "rose"), CosmosMode.Effect, EditorPanel.Effects)
        save("effects")
    }

    @Test
    fun color() {
        show(PhoneScene.state.copy(selectedClipId = "middle"), panel = EditorPanel.Color)
        save("color")
    }

    @Test
    fun givingLook() {
        show(PhoneScene.state.copy(selectedClipId = "middle"), givingLook = true)
        save("look")
    }

    @Test
    fun arranging() {
        show()
        compose.onNodeWithTag("tray").performTouchInput {
            down(center)
            advanceEventTime(700)
            move()
            up()
        }
        settle()
        save("arrange")
        compose.onNodeWithTag("tab:EditPetals").performScrollTo().performClick()
        settle()
        save("petals")
    }

    @Test
    fun finding() {
        show()
        compose.onNodeWithTag("find-open").performClick()
        compose.onNodeWithTag("find-field").performTextInput("chuyen")
        settle()
        save("find")
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun devices(): List<Device> = Device.entries - Device.Tablet
    }
}
