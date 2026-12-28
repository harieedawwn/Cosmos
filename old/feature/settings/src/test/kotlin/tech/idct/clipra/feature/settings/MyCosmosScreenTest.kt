package tech.idct.clipra.feature.settings

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import tech.idct.clipra.core.data.mine.AddSide
import tech.idct.clipra.core.data.mine.Arrangement
import tech.idct.clipra.core.data.mine.Bar
import tech.idct.clipra.core.data.mine.MyCosmos
import tech.idct.clipra.core.data.mine.OpenIn
import tech.idct.clipra.core.data.mine.PadPace
import tech.idct.clipra.core.data.mine.PreviewLook
import tech.idct.clipra.core.data.mine.TrackHeight
import tech.idct.clipra.core.designsystem.adaptive.ProvideWindowLayout
import tech.idct.clipra.core.model.AspectRatio
import tech.idct.clipra.core.model.FrameRate
import tech.idct.clipra.core.testing.Device
import tech.idct.clipra.core.testing.assertNoTextCut
import tech.idct.clipra.core.testing.before

/** Cosmos của tôi: each choice is what holds as soon as it is touched. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "vi-w390dp-h844dp-xhdpi")
class MyCosmosScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var mine by mutableStateOf(MyCosmos())

    @Composable
    private fun Screen() = SettingsGround {
        MyCosmosScreen(mine, { mine = it(mine) }, { mine = MyCosmos() }, {})
    }

    private fun choose(group: String, option: String) {
        val inside = hasText(option) and hasAnyAncestor(hasTestTag("mine-$group"))
        compose.onNode(inside).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun touch(tag: String) {
        compose.onNodeWithTag(tag).performScrollTo().performClick()
        compose.waitForIdle()
    }

    @Test
    fun everyChoiceHoldsAtOnce() {
        compose.setContent { Screen() }
        choose("track-height", "Lớn")
        choose("add-side", "Trái")
        choose("photo", "5")
        choose("transition", "dissolve")
        choose("pad", "Nhanh")
        choose("open-in", "Effect")
        choose("ratio", "1:1")
        choose("frame-rate", "60")
        choose("preview", "Nhẹ")
        listOf("snapping", "haptics", "loop", "jump", "recent", "gestures", "measures").forEach {
            touch("mine-$it")
        }
        touch("accent:amber")
        touch("accent:sky")
        val all = MyCosmos(
            trackHeight = TrackHeight.Large,
            padPace = PadPace.Fast,
            snapping = false,
            haptics = false,
            addSide = AddSide.Left,
            gestures = false,
            holdToLoop = false,
            jumpToCut = false,
            recentCommands = false,
            photoSeconds = 5,
            transition = "dissolve",
            ratio = AspectRatio.Square1x1,
            frameRate = FrameRate.Fps60,
            openIn = OpenIn.Effect,
            preview = PreviewLook.Light,
            measures = true,
            editAccent = "amber",
            effectAccent = "sky",
        )
        assertEquals(all, mine)
        choose("ratio", "Hỏi")
        assertEquals(null, mine.ratio)
    }

    @Test
    fun resetAsksFirstAndTakesEverything() {
        mine = MyCosmos(
            snapping = false,
            bars = mapOf(Bar.Edit to Arrangement(listOf("cut"), listOf("text"))),
        )
        compose.setContent { Screen() }
        touch("mine-reset")
        assertEquals(false, mine.snapping)
        compose.onNodeWithTag("mine-reset-confirm").performClick()
        compose.waitForIdle()
        assertEquals(MyCosmos(), mine)
    }
}

/** The same screen in every window it has to fit. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [34])
class MyCosmosDevicesTest(private val device: Device) {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(before { device.use() }).around(compose)

    @Test
    fun mine() {
        compose.setContent {
            val density = Density(LocalDensity.current.density, device.fontScale)
            CompositionLocalProvider(LocalDensity provides density) {
                ProvideWindowLayout {
                    SettingsGround { MyCosmosScreen(MyCosmos(), {}, {}, {}) }
                }
            }
        }
        compose.runOnUiThread { device.cover(compose.activity) }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/device_mine_$device.png")
        compose.assertNoTextCut()
        compose.onNodeWithTag("mine-reset").performScrollTo()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/device_mine_end_$device.png")
        compose.assertNoTextCut()
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun devices(): List<Device> = Device.entries
    }
}
