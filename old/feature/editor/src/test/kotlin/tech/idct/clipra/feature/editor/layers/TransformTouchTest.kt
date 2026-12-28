package tech.idct.clipra.feature.editor.layers

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.center
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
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
import tech.idct.clipra.core.model.Size
import tech.idct.clipra.core.model.Transform
import kotlin.math.abs

/** A finger on the preview's handles: when it moves the clip and when it doesn't (P13). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class TransformTouchTest {
    @get:Rule
    val compose = createComposeRule()

    private val transform = mutableStateOf(Transform())
    private val live = mutableListOf<Transform>()
    private val committed = mutableListOf<Transform>()

    /** The overlay over a frame of 540 × 960 pixels, which it fills. */
    private fun show(start: Transform = Transform()) {
        transform.value = start
        compose.setContent {
            ClipraTheme {
                Box(Modifier.size(270.dp, 480.dp)) {
                    TransformOverlay(
                        transform = transform.value,
                        frame = Size(1080, 1920),
                        source = Size(1080, 1920),
                        onChange = { live += it },
                        onCommit = { committed += it },
                    )
                }
            }
        }
    }

    private fun touch(gesture: TouchInjectionScope.() -> Unit) {
        compose.onNodeWithTag("transform-overlay").performTouchInput(gesture)
        compose.waitForIdle()
    }

    @Test
    fun aLightTouchMovesNothing() {
        show(Transform(x = 0.2f, y = 0.1f, scale = 0.5f))
        touch {
            down(center)
            val part = viewConfiguration.touchSlop / 5
            repeat(4) { moveBy(Offset(part, 0f)) }
            up()
        }
        assertEquals(emptyList<Transform>(), live)
        assertEquals(emptyList<Transform>(), committed)
    }

    @Test
    fun twoFingersThatRestMoveNothing() {
        show(Transform(scale = 0.5f))
        touch {
            down(0, center - Offset(60f, 0f))
            down(1, center + Offset(60f, 0f))
            advanceEventTime(400)
            moveBy(1, Offset(viewConfiguration.touchSlop / 3, 0f))
            up(0)
            up(1)
        }
        assertEquals(emptyList<Transform>(), committed)
    }

    /** From the middle too, where the picture snaps. */
    @Test
    fun aDragStartsWithoutAJump() {
        show()
        var width = 0
        touch {
            width = this.width
            down(center)
            repeat(90) { moveBy(Offset(1f, 0f)) }
            up()
        }
        val steps = (listOf(Transform()) + live).zipWithNext { a, b -> (b.x - a.x) * width }
        assertTrue("moved ${live.size} times", live.size > 20)
        assertTrue("jumped by ${steps.max()} px", steps.all { abs(it) < 1.5f })
        // All that came after the touch slop.
        assertEquals(live.last(), committed.single())
        assertTrue(committed.single().x * width > 30f)
        assertEquals(0f, committed.single().y, 0f)
    }

    @Test
    fun aCornerStartsWithoutAJump() {
        show(Transform(scale = 0.5f))
        touch {
            // The lower right corner of a picture half the frame's size.
            down(Offset(width * 0.75f, height * 0.75f))
            repeat(90) { moveBy(Offset(1f, 1f)) }
            up()
        }
        val steps = (listOf(Transform(scale = 0.5f)) + live).zipWithNext { a, b ->
            b.scale - a.scale
        }
        assertTrue("jumped by ${steps.max()}", steps.all { it in 0f..0.005f })
        assertTrue(committed.single().scale > 0.55f)
    }
}
