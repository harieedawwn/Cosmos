package tech.idct.clipra.feature.text

import android.os.Looper
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import tech.idct.clipra.core.data.db.ProjectIndexDao
import tech.idct.clipra.core.data.db.ProjectIndexEntry
import tech.idct.clipra.core.data.project.OpenProjects
import tech.idct.clipra.core.data.project.ProjectFiles
import tech.idct.clipra.core.data.project.ProjectRepository
import tech.idct.clipra.core.engine.media.MediaCache
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.Recordings
import tech.idct.clipra.core.model.SharedCopies
import java.io.File

/** Text added from the Text library is over the video, plain and chosen. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class TextViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun addedTextIsPlainAndChosen() {
        val board = open()
        board.awaitState { it.project != null }
        val addedId = board.addText("Ngày một", 500_000L)
        val clip = board.awaitState { it.clip?.id == addedId }.clip!!
        assertEquals(ClipType.Text, clip.type)
        assertEquals(500_000L, clip.startUs)
        assertEquals("Ngày một", clip.text?.text)
        assertNull(clip.text?.effect)
        assertNull(clip.text?.background)
    }

    /** A [TextViewModel] over a new project, as the Text board gets it. */
    private fun open(): TextViewModel {
        val project = Project(id = "p", name = "p")
        val files = ProjectFiles(folder.newFolder("projects")).apply { write(project) }
        val copies = SharedCopies(File(folder.root, "shared"))
        val recordings = Recordings(File(folder.root, Recordings.FOLDER))
        val repository =
            ProjectRepository(files, NoIndex, { 0L }, Dispatchers.IO, copies, recordings)
        return TextViewModel(
            projects = OpenProjects(repository, scope),
            mediaCache = MediaCache(folder.newFolder("cache")),
            appScope = scope,
            savedState = SavedStateHandle(mapOf("projectId" to project.id)),
        )
    }

    /** Runs the main looper until [done], while the board's own work off it ends. */
    private fun TextViewModel.awaitState(done: (TextUiState) -> Boolean): TextUiState {
        repeat(300) {
            shadowOf(Looper.getMainLooper()).idle()
            if (state.value.loaded && done(state.value)) return state.value
            Thread.sleep(10)
        }
        error("The board never got there: ${state.value}")
    }

    /** Home's index, which the Text board doesn't read. */
    private object NoIndex : ProjectIndexDao {
        override fun observeAll(): Flow<List<ProjectIndexEntry>> = flowOf(emptyList())

        override suspend fun get(id: String): ProjectIndexEntry? = null

        override suspend fun upsert(entry: ProjectIndexEntry) = Unit

        override suspend fun delete(id: String) = Unit
    }
}
