package tech.idct.clipra.feature.home

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.isDialog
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
import tech.idct.clipra.core.data.project.ProjectSummary
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.adaptive.LocalWindowLayout
import tech.idct.clipra.core.designsystem.adaptive.ProvideWindowLayout
import tech.idct.clipra.core.designsystem.adaptive.WindowLayout
import tech.idct.clipra.core.model.AspectRatio
import tech.idct.clipra.core.model.Format
import tech.idct.clipra.core.model.Layout
import tech.idct.clipra.core.model.Resolution
import tech.idct.clipra.core.testing.Device
import tech.idct.clipra.core.testing.assertNoTextCut
import tech.idct.clipra.core.testing.before

/** Home in Vietnamese in every window it has to fit. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [34])
class HomeDevicesTest(private val device: Device) {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(before { device.use() }).around(compose)

    @Test
    fun home() = picture("home") { Home(projects) }

    @Test
    fun noProjectsYet() = picture("home_empty") { Home(emptyList()) }

    @Test
    fun newProject() = picture("new_project") {
        ClipraTheme(porcelain = true) { NewProjectScreen(Format(), {}, {}, {}, true) }
    }

    @Test
    fun aDamagedProject() {
        show {
            ClipraTheme(porcelain = true) { HomeProblemDialog(HomeProblem.OpenFailed, {}, {}) }
        }
        compose.onNode(isDialog())
            .captureRoboImage("src/test/screenshots/device_home_problem_$device.png")
    }

    private fun picture(name: String, content: @Composable () -> Unit) {
        show(content)
        compose.onRoot().captureRoboImage("src/test/screenshots/device_${name}_$device.png")
        compose.assertNoTextCut()
    }

    private fun show(content: @Composable () -> Unit) {
        compose.setContent {
            val density = Density(LocalDensity.current.density, device.fontScale)
            CompositionLocalProvider(LocalDensity provides density) {
                ProvideWindowLayout {
                    CompositionLocalProvider(LocalProjectPictures provides Flowers, content)
                }
            }
        }
        compose.runOnUiThread { device.cover(compose.activity) }
        compose.waitForIdle()
    }

    @Composable
    private fun Home(projects: List<ProjectSummary>) {
        val actions = HomeActions({}, {}, {}, {}, {}, {}, {})
        val menu = ProjectActions({}, {}, {})
        if (LocalWindowLayout.current == WindowLayout.Tablet) {
            val panel = NewProjectPanel(Format(), {}, {}, true, {}, {})
            TabletHomeScreen(projects, NOW, actions, menu, panel)
        } else {
            HomeScreen(projects, NOW, actions, menu)
        }
    }

    private val projects = listOf(
        summary("1", "Vườn cánh bướm", 24, 0, "pink"),
        summary("2", "Hoa trắng sau mưa", 41, 1, "white"),
        summary("3", "Chữ bay mở đầu", 6, 2, "white"),
        summary("4", "Trời xanh cuối năm", 65, 4, "pink"),
    )

    private fun summary(id: String, name: String, seconds: Long, daysAgo: Long, picture: String) =
        ProjectSummary(
            id,
            name,
            AspectRatio.Portrait9x16,
            Layout.Single,
            Resolution.FHD,
            seconds * 1_000_000,
            NOW - daysAgo * 86_400_000L,
            listOf(picture),
        )

    /** The two flowers of the reference's project cards. */
    private object Flowers : ProjectPictures {
        override suspend fun picture(projectId: String, mediaId: String): ImageBitmap {
            val sheet = BitmapFactory.decodeFile("../../docs/ref/ui-1-home-edit-petal-color.png")
            val x = if (mediaId == "pink") 36 else 218
            return Bitmap.createBitmap(sheet, x, 482, 160, 100).asImageBitmap()
        }
    }

    companion object {
        // Friday, 25 December 2026, 12:00 UTC.
        private const val NOW = 1_798_200_000_000L

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun devices(): List<Device> = Device.entries
    }
}
