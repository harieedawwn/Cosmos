package tech.idct.clipra.feature.editor

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.testing.Device
import tech.idct.clipra.core.testing.before

/** The phone's editor in Vietnamese in every window it has to fit (P06); the tablet has its own. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [34])
class EditorDevicesTest(private val device: Device) {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(before { device.use() }).around(compose)

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun editor() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val pictures = PhoneScene.pictures(context, folder.newFolder())
        compose.setContent {
            val density = Density(LocalDensity.current.density, device.fontScale)
            CompositionLocalProvider(LocalDensity provides density) {
                ClipraTheme {
                    EditorScreen(
                        state = PhoneScene.state,
                        playing = false,
                        callbacks = PhoneScene.callbacks(),
                        preview = { PhoneScene.Preview() },
                        pictures = pictures,
                        panel = null,
                    )
                }
            }
        }
        compose.runOnUiThread { device.cover(compose.activity) }
        // The frames come from files, off the main thread.
        repeat(20) {
            compose.waitForIdle()
            Thread.sleep(15)
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/device_editor_$device.png")
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun devices(): List<Device> = Device.entries - Device.Tablet
    }
}
