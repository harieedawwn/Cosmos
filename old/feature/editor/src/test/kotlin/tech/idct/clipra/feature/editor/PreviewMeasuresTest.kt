package tech.idct.clipra.feature.editor

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.engine.preview.PreviewWatch

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "vi")
class PreviewMeasuresTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theTwoLinesSayWhatWasMeasured() {
        val reading = PreviewWatch.Reading(fps = 29, editMs = 41, cutMs = null)
        compose.setContent {
            ClipraTheme { MeasureLines(Measures(reading, 2, proxiesReady = 3, proxiesNeeded = 14)) }
        }
        compose.onNodeWithText("29 hình/giây · sửa 41 ms · chỗ cắt – ms").assertIsDisplayed()
        compose.onNodeWithText("Mở video trễ 2 · bản xem trước 3/14").assertIsDisplayed()
    }
}
