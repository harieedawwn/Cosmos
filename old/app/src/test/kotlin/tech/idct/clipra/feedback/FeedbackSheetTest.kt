package tech.idct.clipra.feedback

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Density
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tech.idct.clipra.core.designsystem.ClipraTheme
import java.io.File

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class, qualifiers = "vi-w360dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FeedbackSheetTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var said: String? = null
    private var drawn = emptyList<List<Offset>>()

    private fun show(fontScale: Float = 1f, failed: Boolean = false) {
        // Home as the reference draws it stands in for the screen kept.
        val sheet = BitmapFactory.decodeFile("../docs/ref/ui-1-home-edit-petal-color.png")
        val picture = Bitmap.createBitmap(sheet, 0, 0, 400, 860).asImageBitmap()
        compose.setContent {
            val density = Density(LocalDensity.current.density, fontScale)
            CompositionLocalProvider(LocalDensity provides density) {
                ClipraTheme(porcelain = true) {
                    FeedbackSheet(
                        picture = picture,
                        saving = false,
                        failed = failed,
                        onSave = { words, strokes ->
                            said = words
                            drawn = strokes
                        },
                        onClose = {},
                    )
                }
            }
        }
    }

    private fun circle() = compose.onNodeWithTag("feedback-picture").performTouchInput {
        val points = listOf(0.3f to 0.3f, 0.7f to 0.28f, 0.75f to 0.4f, 0.4f to 0.43f, 0.3f to 0.3f)
        down(percentOffset(points[0].first, points[0].second))
        points.drop(1).forEach { moveTo(percentOffset(it.first, it.second)) }
        up()
    }

    @Test
    fun whatIsDrawnAndWrittenIsSaved() {
        show()
        compose.onNodeWithContentDescription("Xoá nét vừa vẽ").assertIsNotEnabled()
        circle()
        compose.onNodeWithTag("feedback-picture").performTouchInput {
            swipe(percentOffset(0.1f, 0.9f), percentOffset(0.9f, 0.9f))
        }
        compose.onNodeWithContentDescription("Xoá nét vừa vẽ").assertIsEnabled().performClick()
        compose.onNodeWithTag("feedback-words").performTextInput("bé quá")
        compose.onNodeWithTag("feedback-save").performClick()

        assertEquals("bé quá", said)
        assertEquals(0.3f, drawn.single().first().x, 0.01f)
        assertTrue(drawn.single().size > 4)
    }

    @Test
    fun smallPhoneWithLargeText() = picture("Phone360", fontScale = 1.3f)

    @Test
    fun largePhone() = picture("Phone430", "vi-w430dp-h932dp-xhdpi")

    @Test
    fun tablet() = picture("Tablet", "vi-w1280dp-h800dp-land-mdpi")

    @Test
    fun sideways() = picture("Sideways", "vi-w800dp-h360dp-land-xhdpi", failed = true)

    private fun picture(
        name: String,
        size: String? = null,
        fontScale: Float = 1f,
        failed: Boolean = false,
    ) {
        if (size != null) {
            RuntimeEnvironment.setQualifiers(size)
            compose.activityRule.scenario.recreate()
        }
        show(fontScale, failed)
        circle()
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        val bitmap = createBitmap(view.width, view.height)
        compose.runOnUiThread { view.draw(Canvas(bitmap)) }
        File("src/test/screenshots").mkdirs()
        File("src/test/screenshots/device_feedback_$name.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
