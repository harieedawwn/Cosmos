package tech.idct.clipra.feature.export

import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.adaptive.ProvideWindowLayout
import tech.idct.clipra.core.engine.export.ExportFailure
import tech.idct.clipra.core.engine.export.ExportState
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Layer
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.export.ExportSettings
import tech.idct.clipra.core.testing.Device
import tech.idct.clipra.core.testing.assertNoTextCut
import tech.idct.clipra.core.testing.before

/** Export in Vietnamese in every window it has to fit. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [34])
class ExportDevicesTest(private val device: Device) {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(before { device.use() }).around(compose)

    @Test
    fun export() = picture("export") {
        ExportScreen(
            project = project,
            settings = ExportSettings(),
            support = EncoderSupport(),
            onChange = {},
            onExport = {},
            onBack = {},
            preview = ExportPreview(cover, List(12) { cover }),
            seconds = { it.estimatedMegabytes(project.durationUs).toInt() },
        )
    }

    @Test
    fun noRoomOnThePhone() = picture("export_full") {
        ClipraTheme(porcelain = true) {
            ExportProgressScreen(
                ExportState.Failed(project.id, ExportFailure.Storage),
                {},
                {},
                {},
                {},
            )
        }
    }

    private fun picture(name: String, content: @Composable () -> Unit) {
        compose.setContent {
            val density = Density(LocalDensity.current.density, device.fontScale)
            CompositionLocalProvider(LocalDensity provides density) {
                ProvideWindowLayout(content = content)
            }
        }
        compose.runOnUiThread { device.cover(compose.activity) }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/device_${name}_$device.png")
        compose.assertNoTextCut()
    }

    /** The reference's own picture: 24 seconds of flowers. */
    private val project = Project(
        id = "flowers",
        name = "Vườn cánh bướm",
        layers = listOf(Layer("L1", clips = listOf(Clip("c", ClipType.Photo, 0, 24_000_000)))),
    )
    private val cover: Bitmap by lazy {
        val sheet = BitmapFactory.decodeFile("../../docs/ref/ui-2-effect-motion-export.png")
        Bitmap.createBitmap(sheet, 918, 96, 186, 330)
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun devices(): List<Device> = Device.entries
    }
}
