package tech.idct.clipra.feature.home

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import tech.idct.clipra.core.data.project.ProjectSummary
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.model.AspectRatio
import tech.idct.clipra.core.model.Layout
import tech.idct.clipra.core.model.Resolution
import java.util.Locale
import java.util.TimeZone

/** The phone's home beside docs/ref/ui-1, at three widths and with larger text. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [34])
class HomeScreenshotTest(private val width: Int, private val fontScale: Float) {
    @get:Rule
    val compose = createComposeRule()

    // Friday, 25 December 2026, 12:00 UTC.
    private val now = 1_798_200_000_000L
    private val day = 86_400_000L
    private val calls = mutableListOf<String>()

    private val projects = listOf(
        summary("1", "Vườn cánh bướm", 24, now, "pink"),
        summary("2", "Hoa trắng sau mưa", 41, now - day, "white"),
        summary("3", "Chữ bay mở đầu", 6, now - 2 * day, "white"),
        summary("4", "Trời xanh cuối năm", 65, now - 4 * day, "pink"),
    )

    /** The two flowers of the reference's project cards. */
    private object Flowers : ProjectPictures {
        override suspend fun picture(projectId: String, mediaId: String): ImageBitmap {
            val sheet = BitmapFactory.decodeFile("../../docs/ref/ui-1-home-edit-petal-color.png")
            val x = if (mediaId == "pink") 36 else 218
            return Bitmap.createBitmap(sheet, x, 482, 160, 100).asImageBitmap()
        }
    }

    private val zone = TimeZone.getDefault()

    // "today" depends on the local day.
    @Before
    fun setUp() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        RuntimeEnvironment.setQualifiers("vi-w${width}dp-h844dp-xhdpi")
    }

    @After
    fun restoreZone() = TimeZone.setDefault(zone)

    private fun show(recent: () -> List<ProjectSummary>) {
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(
                LocalDensity provides Density(density, fontScale),
                LocalProjectPictures provides Flowers,
            ) {
                ClipraTheme {
                    HomeScreen(
                        recent = recent(),
                        nowMillis = now,
                        actions = HomeActions(
                            onNewProject = { calls += "new" },
                            onMosaic = { calls += "mosaic" },
                            onAutoCaptions = { calls += "captions" },
                            onTextCard = { calls += "text" },
                            onOpenProject = { calls += "open $it" },
                            onModels = { calls += "models" },
                            onSettings = { calls += "settings" },
                            onNewEffect = { calls += "effect" },
                        ),
                        projectActions = ProjectActions(
                            {},
                            {},
                            {},
                            onImport = { calls += "import" },
                        ),
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    private fun save(name: String) {
        val at = "${width}_${(fontScale * 10).toInt()}"
        compose.onRoot().captureRoboImage("src/test/screenshots/phone_${name}_$at.png")
        compose.assertNoTextCut()
    }

    @Test
    fun home() {
        show { projects }
        save("home")
    }

    @Test
    fun homeWithoutProjects() {
        show { emptyList() }
        save("home_empty")
    }

    @Test
    fun theVersionIsUnderTheName() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app.packageManager).getInternalMutablePackageInfo(app.packageName).versionName =
            "1.2.3"
        show { projects }
        compose.onNodeWithTag("home-version").assertTextEquals("1.2.3")
        save("home_version")
    }

    /** Everything the old home led to is one or two taps away. */
    @Test
    fun everythingIsReachable() {
        show { projects }
        listOf("new-project", "new-effect", "project:2").forEach {
            compose.onNodeWithTag(it).performClick()
        }
        listOf("captions", "text", "mosaic", "import", "models", "settings").forEach {
            compose.onNodeWithTag("home-more").performClick()
            compose.onNodeWithTag("menu:$it").performClick()
        }
        val expected = "new, effect, open 2, captions, text, mosaic, import, models, settings"
        assertEquals(expected, calls.joinToString())
    }

    /** More than six projects wait behind "All". */
    @Test
    fun allShowsTheRest() {
        var recent by mutableStateOf(projects)
        show { recent }
        compose.onNodeWithTag("all-projects").assertDoesNotExist()
        recent = List(8) { summary("p$it", "P$it", 6, now, "pink") }
        compose.waitForIdle()
        compose.onNodeWithTag("all-projects").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("all-projects").assertDoesNotExist()
    }

    private fun summary(id: String, name: String, seconds: Long, updated: Long, picture: String) =
        ProjectSummary(
            id,
            name,
            AspectRatio.Portrait9x16,
            Layout.Single,
            Resolution.FHD,
            seconds * 1_000_000,
            updated,
            listOf(picture),
        )

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}dp x{1}")
        fun sizes(): List<Array<Any>> =
            listOf(arrayOf(360, 1.3f), arrayOf(390, 1f), arrayOf(430, 1f))
    }
}
