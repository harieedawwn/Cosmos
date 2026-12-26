package tech.idct.clipra.core.designsystem.pad

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import tech.idct.clipra.core.designsystem.ClipraTheme
import kotlin.math.roundToInt

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class PrecisionPadTest {
    @get:Rule
    val compose = createComposeRule()

    private var value by mutableFloatStateOf(40f)
    private val commits = mutableListOf<Float>()

    private fun show() = compose.setContent {
        ClipraTheme {
            PrecisionPad(
                label = "Volume",
                value = value,
                axis = PadAxis(0f..200f, 100f, snaps = listOf(0f, 100f, 200f)),
                text = { "${it.roundToInt()} %" },
                onCommit = {
                    commits += it
                    value = it
                },
                modifier = Modifier.size(360.dp, 180.dp),
            )
        }
    }

    @Test
    fun touchingNeverMovesTheValue() {
        show()
        listOf(0.02f, 0.5f, 0.98f).forEach { across ->
            compose.onNodeWithTag("pad").performTouchInput {
                down(Offset(width * across, height / 2f))
                advanceEventTime(600)
                up()
                advanceEventTime(600)
            }
            compose.onNodeWithTag("pad-value").assertTextEquals("40 %")
        }
        assertTrue(commits.isEmpty())
    }

    @Test
    fun aSlowDragMovesALittleAndCommitsOnce() {
        show()
        compose.onNodeWithTag("pad").performTouchInput {
            down(center)
            // 20 dp at 25 dp/s: 3 units.
            repeat(50) { moveBy(Offset(0.4f * density, 0f), delayMillis = 16) }
            up()
        }
        compose.waitForIdle()
        assertEquals(listOf(43f), commits)
    }

    @Test
    fun aDoubleTapBringsTheDefaultBack() {
        show()
        compose.onNodeWithTag("pad").performTouchInput { doubleClick() }
        compose.waitForIdle()
        assertEquals(listOf(100f), commits)
    }

    @Test
    fun aTapOnTheNumberTypesIt() {
        show()
        compose.onNodeWithTag("pad-value").performClick()
        compose.onNodeWithTag("pad-field").performTextReplacement("137")
        compose.onNodeWithTag("pad-field").performImeAction()
        compose.waitForIdle()
        assertEquals(listOf(137f), commits)
    }
}
