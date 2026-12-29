package app.absentmotion.ui.cosmos

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.absentmotion.ui.theme.CosmosMotion
import app.absentmotion.ui.theme.UiFontHost
import app.absentmotion.library.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "vi-rVN-w360dp-h800dp-xhdpi")
class CosmosMotionAndStateTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun cosmosMotionMatchesDesignTable() {
        assertEquals(260, CosmosMotion.ModeTurnMs)
        assertEquals(200, CosmosMotion.ModeLineMs)
        assertEquals(220, CosmosMotion.TrayOpenMs)
        assertEquals(100, CosmosMotion.TrayContentDelayMs)
        assertEquals(120, CosmosMotion.TrayContentMs)
        assertEquals(160, CosmosMotion.TrayCloseMs)
        assertEquals(200, CosmosMotion.ScreenEnterMs)
        assertEquals(160, CosmosMotion.ScreenExitMs)
        assertEquals(12.dp, CosmosMotion.ScreenRise)
        assertEquals(80, CosmosMotion.SilkPressMs)
        assertEquals(0.06f, CosmosMotion.SilkPressAlpha, 0.0001f)
        assertEquals(120, CosmosMotion.SelectMs)
        assertEquals(15, CosmosMotion.PetalStaggerMs)
        assertEquals(180, CosmosMotion.PetalOpenMs)
        assertEquals(0f, CosmosMotion.SilkEasing.transform(0f), 0.0001f)
        assertEquals(1f, CosmosMotion.SilkEasing.transform(1f), 0.0001f)
        // Starts quickly and settles slowly (concave down: f(0.5) > 0.5)
        assertTrue(CosmosMotion.SilkEasing.transform(0.5f) > 0.7f)
    }

    @Test
    fun motionKtContainsOnlyMovementTable() {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        val studio = if (cwd.name == "android") cwd.parentFile ?: cwd else cwd
        val src = studio.resolve("shared/kotlin/app/absentmotion/ui/theme/Motion.kt").readText()
        assertFalse(src.contains("fun Modifier.enterZoom"))
        assertFalse(src.contains("object ThemeFade"))
        assertFalse(src.contains("fun FadeOver"))
        assertFalse(src.contains("class PressIndication"))
        assertFalse(src.contains("object Motion {"))
    }

    @Test
    fun landscapeLowerSlotLeavesUsablePreviewHeight() {
        val portrait = cosmosLowerSlotHeight(available = 800.dp, headerTop = 34.dp)
        assertEquals(325.dp, portrait)

        val landscape = cosmosLowerSlotHeight(available = 360.dp, headerTop = 12.dp)
        val preview = 360.dp - (12.dp + 34.dp + 16.dp) - landscape
        assertTrue("Expected landscape preview >= 120dp, got $preview", preview >= 120.dp)
        assertTrue("Expected landscape lower slot >= 148dp, got $landscape", landscape >= 148.dp)
    }

    @Test
    fun allSevenUnifiedStatesDisplayMessageAndInvokeAction() {
        val context = RuntimeEnvironment.getApplication()
        val settings = AppSettings(context)
        var clicks = 0
        val holder = androidx.compose.runtime.mutableStateOf(CosmosNoticeState.NoVideosAllowed)

        compose.setContent {
            UiFontHost(settings) {
                CosmosStateScreen(
                    state = holder.value,
                    onAction = { clicks++ },
                    dark = false,
                    animate = false,
                )
            }
        }
        CosmosNoticeState.entries.forEachIndexed { idx, s ->
            compose.runOnIdle { holder.value = s }
            compose.onNodeWithText(context.getString(s.messageRes)).assertIsDisplayed()
            compose.onNodeWithText(context.getString(s.actionRes)).assertIsDisplayed().performClick()
            assertEquals("Action click count mismatch for ${s.name}", idx + 1, clicks)
        }
    }
}
