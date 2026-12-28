package tech.idct.clipra.feature.models

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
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
import tech.idct.clipra.core.models.ModelCatalog
import tech.idct.clipra.core.models.ModelState
import tech.idct.clipra.core.models.ModelStatus
import tech.idct.clipra.core.testing.Device
import tech.idct.clipra.core.testing.assertNoTextCut
import tech.idct.clipra.core.testing.before

/** The AI models in Vietnamese in every window they have to fit. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [34])
class ModelsDevicesTest(private val device: Device) {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(before { device.use() }).around(compose)

    @Test
    fun models() = picture("models") {
        ModelsScreen(
            ModelsUiState(
                models = ModelCatalog.all.mapIndexed { index, model ->
                    ModelState(
                        model,
                        when {
                            index == 0 -> ModelStatus.Downloading(38_845_857, 77_691_713)
                            index == 1 -> ModelStatus.Installed(model.installedBytes)
                            model == ModelCatalog.rnnoise -> ModelStatus.BuiltIn
                            else -> ModelStatus.Missing()
                        },
                    )
                },
            ),
            ModelsActions({}, {}, {}, {}, {}),
        )
    }

    private fun picture(name: String, content: @Composable () -> Unit) {
        compose.setContent {
            val density = Density(LocalDensity.current.density, device.fontScale)
            CompositionLocalProvider(LocalDensity provides density) {
                ProvideWindowLayout { ModelsGround(content) }
            }
        }
        compose.runOnUiThread { device.cover(compose.activity) }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/device_${name}_$device.png")
        compose.assertNoTextCut()
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun devices(): List<Device> = Device.entries
    }
}
