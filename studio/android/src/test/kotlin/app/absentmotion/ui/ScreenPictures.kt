package app.absentmotion.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import app.absentmotion.library.AppSettings
import app.absentmotion.library.ProjectStore
import app.absentmotion.ui.editor.LocalTablet
import app.absentmotion.ui.editor.LocalWide
import app.absentmotion.ui.home.HomeScreen
import app.absentmotion.ui.theme.UiFontHost
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xhdpi")
class ScreenPictures {
    @get:Rule
    val compose = createComposeRule()

    private fun pictureFile(name: String): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        val studioDir = if (cwd.name == "android") cwd.parentFile ?: cwd else cwd
        return studioDir.resolve("build/pictures/$name").apply { parentFile?.mkdirs() }
    }

    @Test fun homeScreen() {
        val context = RuntimeEnvironment.getApplication()
        val store = ProjectStore(context)
        val settings = AppSettings(context)
        if (store.list().isEmpty()) {
            store.create(app.absentmotion.model.Scene.parse("""<scene title="Vlog Đà Lạt" width="1080" height="1920" fps="60" totalTime="12000" bgcolor="#ff141418"/>"""))
            store.create(app.absentmotion.model.Scene.parse("""<scene title="Intro Cosmos" width="1920" height="1080" fps="30" totalTime="5000" bgcolor="#ff141418"/>"""))
            store.create(app.absentmotion.model.Scene.parse("""<scene title="Nháp chuyển cảnh" width="1080" height="1920" fps="60" totalTime="8000" bgcolor="#ff141418"/>"""))
        }

        compose.setContent {
            UiFontHost(settings) {
                CompositionLocalProvider(LocalWide provides false, LocalTablet provides false) {
                    Box(Modifier.fillMaxSize()) {
                        HomeScreen(store = store, settings = settings, onOpen = {})
                    }
                }
            }
        }
        compose.waitForIdle()

        val out = pictureFile("home.png")
        compose.onRoot().captureRoboImage(
            filePath = out.absolutePath,
            roborazziOptions = RoborazziOptions(taskType = RoborazziTaskType.Record),
        )
        assertTrue("Expected rendered picture at ${out.absolutePath}", out.isFile && out.length() > 0L)
    }
}
