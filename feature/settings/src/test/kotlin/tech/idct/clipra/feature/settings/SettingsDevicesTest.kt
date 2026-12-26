package tech.idct.clipra.feature.settings

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import tech.idct.clipra.core.designsystem.adaptive.ProvideWindowLayout
import tech.idct.clipra.core.testing.Device
import tech.idct.clipra.core.testing.assertNoTextCut
import tech.idct.clipra.core.testing.before

/** Settings in Vietnamese in every window it has to fit. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsDevicesTest(private val device: Device) {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(before { device.use() }).around(compose)

    @Test
    fun settings() {
        compose.setContent {
            val density = Density(LocalDensity.current.density, device.fontScale)
            CompositionLocalProvider(LocalDensity provides density) {
                ProvideWindowLayout {
                    SettingsGround {
                        SettingsScreen(
                            SettingsUiState(
                                cacheBytes = 1_240_000_000,
                                modelBytes = 156_540_774,
                                version = "0.1.0 (1)",
                            ),
                            SettingsActions({}, {}, {}, {}, {}),
                        )
                    }
                }
            }
        }
        compose.runOnUiThread { device.cover(compose.activity) }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/device_settings_$device.png")
        compose.assertNoTextCut()
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun devices(): List<Device> = Device.entries
    }
}
