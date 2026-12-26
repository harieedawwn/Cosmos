package tech.idct.clipra.core.designsystem.petal

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.feel.LocalTalkBack
import tech.idct.clipra.core.designsystem.icon.ClipraIcons

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp-xhdpi")
class PetalMenuTest {
    @get:Rule
    val compose = createComposeRule()

    private val ran = mutableListOf<String>()
    private val ids = listOf("split", "speed", "sound", "cutout", "delete", "effect")
    private val state = PetalMenuState()

    private fun petals(off: Set<String> = emptySet()) = ids.map { id ->
        Petal(id, id, ClipraIcons.SplitClip, enabled = id !in off) { ran += id }
    }

    private fun open(at: Offset, off: Set<String> = emptySet()): Offset {
        state.area = Size(360f, 640f)
        state.open(at, "3,2 s", petals(off))
        return state.center!!
    }

    @Test
    fun slidingOntoEachPetalAndLiftingRunsIt() {
        ids.forEachIndexed { index, id ->
            val middle = open(Offset(180f, 320f))
            state.slide(middle + PetalGeometry.direction(index) * PetalGeometry.LABEL_AT)
            state.release()
            assertEquals(id, ran.last())
            assertFalse(state.isOpen)
        }
        assertEquals(ids, ran)
    }

    @Test
    fun everyPetalStaysOnScreenAtTheEdges() {
        val places = listOf(0f, 20f, 180f, 340f, 360f).flatMap { x ->
            listOf(0f, 30f, 320f, 610f, 640f).map { y -> Offset(x, y) }
        }
        for (place in places) {
            val middle = open(place)
            val path = PetalGeometry.petal(1f).getBounds()
            ids.indices.forEach { index ->
                val way = PetalGeometry.direction(index)
                // The four corners of the petal's widest part and its far end, turned with it.
                val points = listOf(
                    Offset(0f, path.top),
                    Offset(path.left, -108f),
                    Offset(path.right, -108f),
                ).map { Offset(-it.y * way.x - it.x * way.y, it.y * -way.y + it.x * way.x) }
                points.map { middle + it }.forEach {
                    assertTrue("petal $index from $place at $it", it.x in 0f..360f)
                    assertTrue("petal $index from $place at $it", it.y in 0f..640f)
                }
            }
            state.close()
        }
    }

    @Test
    fun aPetalThatOpenedUnderTheFingerIsNotRunByLifting() {
        open(Offset(5f, 320f))
        state.slide(Offset(6f, 321f))
        state.release()
        assertTrue(ran.isEmpty())
        assertTrue(state.isOpen)
    }

    @Test
    fun aPetalThatIsOffDoesNothing() {
        val middle = open(Offset(180f, 320f), off = setOf("sound"))
        val at = middle + PetalGeometry.direction(2) * PetalGeometry.LABEL_AT
        state.tap(at)
        assertTrue(ran.isEmpty())
        assertTrue(state.isOpen)
    }

    @Test
    fun tappingAPetalRunsItAndTappingOutsideCloses() {
        compose.setContent { ClipraTheme { PetalMenu(state) } }
        compose.runOnIdle { state.open(Offset(180f, 320f), "3,2 s", petals()) }
        ids.forEach {
            compose.onNodeWithTag("petal:$it", useUnmergedTree = true).assertIsDisplayed()
        }
        val at = PetalGeometry.direction(4) * PetalGeometry.LABEL_AT
        compose.onNodeWithTag("petal-menu").performTouchInput { click(center + at * density) }
        compose.runOnIdle { assertEquals(listOf("delete"), ran) }

        compose.runOnIdle { state.open(Offset(180f, 320f), "3,2 s", petals()) }
        compose.onNodeWithTag("petal-menu").performTouchInput { click(Offset(4f, 4f)) }
        compose.runOnIdle {
            assertFalse(state.isOpen)
            assertEquals(listOf("delete"), ran)
        }
    }

    @Test
    fun aScreenReaderGetsAList() {
        compose.setContent {
            CompositionLocalProvider(LocalTalkBack provides true) {
                ClipraTheme { PetalMenu(state) }
            }
        }
        compose.runOnIdle { state.open(Offset(180f, 320f), "3,2 s", petals()) }
        compose.onNodeWithTag("petal-row:speed").performClick()
        compose.runOnIdle { assertEquals(listOf("speed"), ran) }
    }
}
