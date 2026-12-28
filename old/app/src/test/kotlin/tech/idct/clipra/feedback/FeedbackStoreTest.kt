package tech.idct.clipra.feedback

import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowActivityManager.ApplicationExitInfoBuilder
import java.io.File

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FeedbackStoreTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val before = Thread.getDefaultUncaughtExceptionHandler()
    private val notes get() = feedbackFolder(app).listFiles().orEmpty().toList()

    @Before
    fun aProject() {
        File(app.filesDir, "projects/p1").mkdirs()
        File(app.filesDir, "projects/p1/project.json").writeText("""{"id":"p1"}""")
        lastPlace = Place()
    }

    @After
    fun handBack() = Thread.setDefaultUncaughtExceptionHandler(before)

    private val editor = Place(
        "EditorRoute",
        mapOf("projectId" to "p1", "mode" to "Effect", "playheadUs" to "3200000"),
    )

    private fun aNote(folder: File, words: String): File {
        val log = File(app.cacheDir, "log").apply { writeText("a line of ours") }
        val picture = createBitmap(200, 400).apply { eraseColor(Color.BLACK) }
            .withStrokes(listOf(listOf(Offset(0.2f, 0.5f), Offset(0.8f, 0.5f))))
        val text = NoteText(words = words, place = editor, phone = phoneState(app))
        return FeedbackStore(folder).save(text, NoteFiles(picture, log, editor.project(app)))
    }

    @Test
    fun aNoteHoldsEveryPartAndOutlivesARestart() {
        aNote(feedbackFolder(app), "Nút này\nbé quá")
        // The next start tidies up and leaves it alone.
        installFeedback(app, on = true)!!.join()

        val note = notes.single()
        val text = NoteJson.decodeFromString<NoteText>(File(note, "note.json").readText())
        assertEquals("Nút này\nbé quá", text.words)
        assertEquals(editor, text.place)
        assertTrue(text.phone.keys.containsAll(listOf("app", "phone", "android", "freeSpaceMb")))
        assertEquals("a line of ours", File(note, "log.txt").readText())
        assertEquals("""{"id":"p1"}""", File(note, "project.json").readText())
        val picture: Bitmap = BitmapFactory.decodeFile(File(note, "screen.png").path)
        assertEquals(StrokeColor.toArgb(), picture.getPixel(100, 200))
        assertEquals(Color.BLACK, picture.getPixel(100, 20))
        val line = File(note, "line.txt").readText()
        assertTrue(line, line.contains("Editor · Effect · 3200 ms · \"Nút này bé quá\""))
        assertTrue(line, line.contains(note.name))
    }

    @Test
    fun aNoteTakenToTheComputerAndAHalfOneGo() {
        File(aNote(feedbackFolder(app), "đã lấy"), FeedbackStore.PULLED).createNewFile()
        File(feedbackFolder(app), "half").mkdirs()
        File(feedbackFolder(app), "half/line.txt").writeText("half")

        installFeedback(app, on = true)!!.join()

        assertEquals(emptyList<File>(), notes)
    }

    @Test
    fun aCrashMakesANoteOnTheNextStart() {
        var heard: Throwable? = null
        Thread.setDefaultUncaughtExceptionHandler { _, error -> heard = error }
        installFeedback(app, on = true)!!.join()
        lastPlace = editor
        val crash = IllegalStateException("hỏng rồi")
        Thread.getDefaultUncaughtExceptionHandler()!!
            .uncaughtException(Thread.currentThread(), crash)

        assertSame("Android still hears of it", crash, heard)
        assertEquals(emptyList<File>(), notes)
        installFeedback(app, on = true)!!.join()
        installFeedback(app, on = true)!!.join()

        val note = notes.single()
        val text = NoteJson.decodeFromString<NoteText>(File(note, "note.json").readText())
        assertEquals(NoteKind.Crash, text.kind)
        assertEquals(editor, text.place)
        assertTrue(File(note, "crash.txt").readText().contains("hỏng rồi"))
        assertTrue(File(note, "project.json").isFile)
    }

    @Test
    fun aFreezeMakesOneNote() {
        val exit = ApplicationExitInfoBuilder.newBuilder()
            .setReason(ApplicationExitInfo.REASON_ANR)
            .setDescription("Input dispatching timed out")
            .setTimestamp(5_000)
            .setPid(1)
            .setProcessStateSummary("EditorRoute|p1".toByteArray())
            .build()
        shadowOf(app.getSystemService(ActivityManager::class.java)).addApplicationExitInfo(exit)

        installFeedback(app, on = true)!!.join()
        installFeedback(app, on = true)!!.join()

        val note = notes.single()
        val text = NoteJson.decodeFromString<NoteText>(File(note, "note.json").readText())
        assertEquals(NoteKind.Freeze, text.kind)
        assertEquals(5_000L, text.time)
        assertEquals("EditorRoute", text.place.screen)
        assertTrue(File(note, "project.json").isFile)
    }

    @Test
    fun switchedOffItLeavesNothing() {
        val handler = Thread.getDefaultUncaughtExceptionHandler()

        assertNull(installFeedback(app, on = false))

        assertSame(handler, Thread.getDefaultUncaughtExceptionHandler())
        assertFalse(feedbackFolder(app).exists())
        assertFalse(pendingFolder(app).exists())
    }

    /** For `scripts/feedback/pull.sh --from app/build/feedback-sample`, as a phone would have. */
    @Test
    fun aFolderToPullFrom() {
        val sample = File("build/feedback-sample").apply { deleteRecursively() }
        aNote(sample, "Nút này bé quá")
        aNote(sample, "")
        File(sample, "20260101-000000-abcd").mkdirs()

        assertEquals(2, sample.listFiles { note -> File(note, FeedbackStore.TEXT).isFile }!!.size)
    }
}
