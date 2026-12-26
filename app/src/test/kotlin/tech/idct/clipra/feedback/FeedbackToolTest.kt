package tech.idct.clipra.feedback

import android.content.Context
import android.view.MotionEvent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import tech.idct.clipra.MainActivity
import tech.idct.clipra.core.model.OnScreen
import java.io.File

/** Góp ý through the real activity. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class FeedbackToolTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var activity: MainActivity
    private val tool get() = activity.feedback!!

    @Before
    fun start() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        controller.windowFocusChanged(true)
        activity = controller.get()
        tool.takePicture = { null }
        waitFor("screen:Main")
    }

    @After
    fun quiet() {
        OnScreen.playing = null
    }

    @Test
    fun aShakeKeepsTheScreenAndWhatIsSaid() {
        compose.runOnUiThread { tool.shaken() }
        waitFor("feedback")
        compose.onNodeWithTag("feedback-words").performTextInput("chữ khó đọc")
        compose.onNodeWithTag("feedback-save").performClick()
        waitFor("feedback", there = false)

        val note = feedbackFolder(context).listFiles()!!.single()
        val text = NoteJson.decodeFromString<NoteText>(File(note, "note.json").readText())
        assertEquals("chữ khó đọc", text.words)
        assertEquals("MainRoute", text.place.screen)
    }

    @Test
    fun aShakeWithAFingerDownOrWhilePlayingIsOnlyAMovement() {
        fun touch(action: Int) = MotionEvent.obtain(0, 0, action, 5f, 5f, 0)
        compose.runOnUiThread {
            tool.onTouch(touch(MotionEvent.ACTION_DOWN))
            tool.shaken()
            tool.onTouch(touch(MotionEvent.ACTION_UP))
            OnScreen.playing = { true }
            tool.shaken()
        }
        compose.waitForIdle()
        compose.onNodeWithTag("feedback").assertDoesNotExist()

        OnScreen.playing = { false }
        compose.runOnUiThread { tool.shaken() }
        waitFor("feedback")
    }

    private fun waitFor(tag: String, there: Boolean = true) = compose.waitUntil(WAIT_MS) {
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() == there
    }

    private companion object {
        /** Long, because the app can start slowly on a busy machine (#499). */
        const val WAIT_MS = 60_000L
    }
}
