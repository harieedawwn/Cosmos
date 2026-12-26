package tech.idct.clipra

import android.provider.Settings
import androidx.activity.BackEventCompat
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.IntSize
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

/**
 * Moving between screens through the real app, looked at frame by frame: whatever way a screen
 * is left, nothing that holds a screen is ever scaled or given another size (docs/DESIGN.md,
 * Motion), and with the system's animations off a change takes no time.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp")
class ScreenMotionTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private lateinit var activity: ActivityController<MainActivity>

    /** What was seen of a screen in any frame. */
    private data class Seen(val size: IntSize, val scale: Float)

    private val seen = mutableMapOf<String, MutableSet<Seen>>()

    @After
    fun endActivity() {
        activity.pause().stop().destroy()
    }

    @Test
    fun noScreenIsScaledOrResizedByAnyWayBack() {
        openEditor()
        Way.entries.forEach { way ->
            move("screen:Export", from = "screen:Editor") { tap("export") }
            move("screen:Editor", from = "screen:Export") { leave(way) }
        }
        move("screen:Main", from = "screen:Editor") { leave(Way.Arrow) }
        listOf(Way.Button, Way.Gesture).forEach { way ->
            move("screen:Editor", from = "screen:Main") { tapProject() }
            move("screen:Main", from = "screen:Editor") { leave(way) }
        }
        Way.entries.forEach { way ->
            tap("home-more")
            compose.waitForIdle()
            move("screen:Settings", from = "screen:Main") { tap("menu:settings") }
            move("screen:Main", from = "screen:Settings") { leave(way) }
        }
        val expected = setOf("screen:Main", "screen:Editor", "screen:Export", "screen:Settings")
        assertTrue("${seen.keys}", seen.keys.containsAll(expected))
        seen.forEach { (screen, states) ->
            assertEquals("$screen: $states", 1, states.map { it.size }.distinct().size)
            assertTrue("$screen: $states", states.all { it.scale in 0.999f..1.001f })
        }
    }

    @Test
    fun withAnimationsOffEveryChangeIsInstant() {
        openEditor()
        Settings.Global.putFloat(
            activity.get().contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            0f,
        )
        Way.entries.forEach { way ->
            val there = move("screen:Export", from = "screen:Editor") { tap("export") }
            val back = move("screen:Editor", from = "screen:Export") { leave(way) }
            assertTrue(
                "$way: both screens in $there and $back frames",
                maxOf(there, back) <= INSTANT_FRAMES,
            )
        }
    }

    @Test
    fun cosmosEffectOpensANewProjectInEffect() {
        openEditor()
        move("screen:Main", from = "screen:Editor") { leave(Way.Arrow) }
        tap("new-effect")
        waitFor("create-project")
        tap("create-project")
        waitFor("screen:Editor")
        compose.onNodeWithTag("mode:Effect").assertIsSelected()
    }

    private enum class Way { Arrow, Button, Gesture }

    private fun leave(way: Way) {
        val back = activity.get().onBackPressedDispatcher
        when (way) {
            Way.Arrow -> if (count("close") > 0) {
                tap("close")
            } else {
                compose.onNodeWithContentDescription("Back").performClick()
            }

            Way.Button -> compose.runOnUiThread { back.onBackPressed() }

            Way.Gesture -> {
                compose.runOnUiThread { back.dispatchOnBackStarted(swipe(0f)) }
                (1..9).forEach { step ->
                    compose.runOnUiThread { back.dispatchOnBackProgressed(swipe(step / 10f)) }
                    frame()
                }
                compose.runOnUiThread { back.onBackPressed() }
            }
        }
    }

    private fun swipe(progress: Float) =
        BackEventCompat(progress * 200, 400f, progress, BackEventCompat.EDGE_LEFT)

    /** Runs [change] frame by frame until only [to] is left; returns how many showed both. */
    private fun move(to: String, from: String, change: () -> Unit): Int {
        both = 0
        compose.mainClock.autoAdvance = false
        change()
        val end = System.currentTimeMillis() + WAIT_MS
        do {
            frame(from, to)
            // The project is saved and read off the main thread.
            Thread.sleep(1)
            check(System.currentTimeMillis() < end) { "$from never gave way to $to" }
        } while (count(from) > 0 || count(to) == 0)
        repeat(3) { frame() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        return both
    }

    private var both = 0

    private fun frame(from: String = "", to: String = "") {
        compose.mainClock.advanceTimeByFrame()
        val screens = compose.onAllNodes(isScreen, useUnmergedTree = true).fetchSemanticsNodes()
        screens.forEach { seen.getOrPut(it.tag) { mutableSetOf() } += it.look() }
        if (screens.any { it.tag == from } && screens.any { it.tag == to }) both++
    }

    private val SemanticsNode.tag get() = config[SemanticsProperties.TestTag]

    private val isScreen = SemanticsMatcher("is a screen") {
        it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("screen:") == true
    }

    /** The screen's own size, and how much larger or smaller than that it is drawn. */
    private fun SemanticsNode.look(): Seen {
        val at = layoutInfo.coordinates
        val width = at.localToRoot(Offset(at.size.width.toFloat(), 0f)).x -
            at.localToRoot(Offset.Zero).x
        return Seen(at.size, width / at.size.width)
    }

    private fun count(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().size

    private fun tap(tag: String) {
        compose.onNodeWithTag(tag).performClick()
    }

    private fun tapProject() {
        val project = SemanticsMatcher("is a project") {
            it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("project:") == true
        }
        compose.onNode(project).performClick()
    }

    private fun waitFor(tag: String) = compose.waitUntil(WAIT_MS) { count(tag) > 0 }

    /** Past onboarding, a new project from a text card, open in the editor. */
    private fun openEditor() {
        activity = Robolectric.buildActivity(MainActivity::class.java).setup()
        waitFor("screen:Onboarding")
        tap("onboarding-skip")
        waitFor("screen:Main")
        compose.waitForIdle()
        tap("home-more")
        tap("menu:text")
        waitFor("create-project")
        tap("create-project")
        waitFor("text-done")
        tap("text-done")
        waitFor("screen:Editor")
        compose.waitForIdle()
    }

    private companion object {
        const val WAIT_MS = 60_000L

        /** What the navigation library needs to settle, without any animation. */
        const val INSTANT_FRAMES = 3
    }
}
