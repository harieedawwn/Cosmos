package tech.idct.clipra.feature.home

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Looper
import android.provider.MediaStore
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import tech.idct.clipra.core.data.db.ProjectIndexDao
import tech.idct.clipra.core.data.db.ProjectIndexEntry
import tech.idct.clipra.core.data.project.OpenProjects
import tech.idct.clipra.core.data.project.ProjectFiles
import tech.idct.clipra.core.data.project.ProjectRepository
import tech.idct.clipra.core.data.project.WallClock
import tech.idct.clipra.core.engine.export.ProjectFileTransfer
import tech.idct.clipra.core.engine.media.MediaCache
import tech.idct.clipra.core.engine.preview.ProjectWarmUp
import tech.idct.clipra.core.model.Layer
import tech.idct.clipra.core.model.MediaAsset
import tech.idct.clipra.core.model.MediaKind
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.ProjectJson
import tech.idct.clipra.core.model.Recordings
import tech.idct.clipra.core.model.SharedCopies
import java.io.File

/**
 * What Save project file and Import project say, and the id Import hands on (#339, #383): the
 * only layer that decided this had no test of its own, and six regressions could slip through
 * with the unit tests green.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class HomeViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val models = mutableListOf<HomeViewModel>()
    private lateinit var files: ProjectFiles
    private lateinit var repository: ProjectRepository
    private lateinit var open: OpenProjects

    @After
    fun tearDown() {
        models.forEach { it.viewModelScope.cancel() }
        scope.cancel()
    }

    @Test
    fun aPickedProjectFileIsImported() {
        val model = viewModel()
        val project = Project(id = "source", name = "Lisbon weekend")
        val picked = pick(ProjectJson().encode(project))
        val imported = mutableListOf<String>()

        model.import(picked) { imported += it }
        await { imported.isNotEmpty() || model.said() }

        assertEquals(1, imported.size)
        assertEquals(imported, files.ids())
        assertNotNull(runBlocking { repository.load(imported.single()) })
        assertNull(model.problem.value)
    }

    @Test
    fun aFileFromANewerClipraGivesImportNewer() {
        val model = viewModel()
        val project = Project(id = "source", name = "Lisbon weekend")
        val text = ProjectJson().encode(project)
            .replace(Regex("\"version\":\\d+"), "\"version\":999")
        val imported = mutableListOf<String>()

        model.import(pick(text)) { imported += it }
        await { model.said() }

        assertEquals(HomeProblem.Newer, model.problem.value)
        assertEquals(emptyList<String>(), imported)
        assertEquals(emptyList<String>(), files.ids())
    }

    @Test
    fun aFileThatIsNotAProjectGivesImportFailed() {
        val model = viewModel()
        val imported = mutableListOf<String>()

        model.import(pick("{\"name\":\"No id\"}")) { imported += it }
        await { model.said() }

        assertEquals(HomeProblem.ImportFailed, model.problem.value)
        assertEquals(emptyList<String>(), imported)
        assertEquals(emptyList<String>(), files.ids())
    }

    @Test
    fun aProjectWithAMediaIdThatIsAPathGivesImportFailed() {
        val model = viewModel()
        val project = Project(
            id = "source",
            name = "Lisbon weekend",
            media = listOf(MediaAsset("../../files/x", "file:///x", MediaKind.Video)),
        )
        val imported = mutableListOf<String>()

        model.import(pick(ProjectJson().encode(project))) { imported += it }
        await { model.said() }

        assertEquals(HomeProblem.ImportFailed, model.problem.value)
        assertEquals(emptyList<String>(), imported)
        assertEquals(emptyList<String>(), files.ids())
    }

    @Test
    fun aFileLargerThanAProjectGivesImportFailed() {
        val model = viewModel()
        val big = folder.newFile().apply {
            writeBytes(ByteArray(33 * 1024 * 1024) { ' '.code.toByte() })
        }
        val imported = mutableListOf<String>()

        model.import(Uri.fromFile(big)) { imported += it }
        await { model.said() }

        assertEquals(HomeProblem.ImportFailed, model.problem.value)
        assertEquals(emptyList<String>(), imported)
        assertEquals(emptyList<String>(), files.ids())
    }

    @Test
    fun savingAProjectGivesItsSavedFileName() {
        val model = viewModel()
        val project = Project(id = "p1", name = "Lisbon weekend")
        files.write(project)

        model.saveFile(project.id)
        await { model.said() }

        assertEquals("lisbon-weekend.cosmos.json", model.saved.value)
    }

    @Test
    fun aSaveThatMediaStoreRefusesGivesSaveFailed() {
        Robolectric.setupContentProvider(RefusingMedia::class.java, MediaStore.AUTHORITY)
        val model = viewModel()
        val project = Project(id = "p1", name = "Lisbon weekend")
        files.write(project)

        model.saveFile(project.id)
        await { model.said() }

        assertEquals(HomeProblem.SaveFailed, model.problem.value)
    }

    @Test
    fun savingAProjectWhoseDocumentIsGoneGivesSaveFailed() {
        val model = viewModel()

        model.saveFile("missing")
        await { model.said() }

        assertEquals(HomeProblem.SaveFailed, model.problem.value)
    }

    @Test
    fun savingAProjectWhoseFileIsNotJsonGivesSaveFailed() {
        val model = viewModel()
        File(folder.root, "projects/broken").mkdirs()
        File(folder.root, "projects/broken/project.json").writeText("not json")

        model.saveFile("broken")
        await { model.said() }

        assertEquals(HomeProblem.SaveFailed, model.problem.value)
    }

    /**
     * Home's Delete goes through the open projects (#402): a session still open on the project,
     * as a transcription's or one kept because it couldn't be saved, is dropped with it and
     * writes nothing back.
     */
    @Test
    fun deletingAProjectStillOpenDropsItsSession() {
        val model = viewModel()
        files.write(Project(id = "p1", name = "Lisbon weekend"))
        val holder = runBlocking { open.acquire("p1") }!!

        model.delete("p1")
        await { files.ids().isEmpty() }
        holder.edit { it.copy(name = "Lisbon, day one") }
        runBlocking { holder.flush() }

        assertEquals(emptyList<String>(), files.ids())
        // Home's delete may still hold OpenProjects' lock here and needs the main looper to
        // let go of it, so this acquire must not block the main thread while it waits.
        val again = scope.async { open.acquire("p1") }
        await { again.isCompleted }
        assertTrue(again.isCompleted)
        assertNull(runBlocking { again.await() })
    }

    /**
     * Home's Rename goes through the open projects too (#407): a session still open on the
     * project, as a transcription's or one kept because it couldn't be saved, gets the new name,
     * trimmed, and its next save writes that name instead of the old one.
     */
    @Test
    fun renamingAProjectStillOpenRenamesItsSession() {
        val model = viewModel()
        files.write(Project(id = "p1", name = "Lisbon weekend"))
        val holder = runBlocking { open.acquire("p1") }!!

        model.rename("p1", " Porto trip ")
        await { holder.project.name == "Porto trip" }
        assertEquals("Porto trip", holder.project.name)
        holder.edit { it.copy(layers = it.layers + Layer("L2")) }
        // Not runBlocking (#404): the main thread must not block while this waits for a lock.
        val saved = scope.async { holder.flush() }
        await { saved.isCompleted }

        assertTrue(saved.isCompleted)
        assertTrue(runBlocking { saved.await() })
        val written = files.read("p1")!!
        assertEquals("Porto trip", written.name)
        assertEquals(listOf("L1", "L2"), written.layers.map { it.id })
    }

    /** A damaged project says so on Home; the editor, which it would have ended, stays shut. */
    @Test
    fun aDamagedProjectIsNotOpened() {
        val model = viewModel()
        File(folder.root, "projects/broken").mkdirs()
        File(folder.root, "projects/broken/project.json").writeText("not json")
        files.write(Project(id = "p1", name = "Lisbon weekend"))
        val opened = mutableListOf<String>()

        model.open("broken") { opened += it }
        await { model.said() }
        assertEquals(HomeProblem.OpenFailed, model.problem.value)

        model.open("p1") { opened += it }
        await { opened.isNotEmpty() }
        assertEquals(listOf("p1"), opened)
    }

    @Test
    fun aFullPhoneIsToldFromOtherFailures() {
        val full = java.io.IOException("write failed: ENOSPC (No space left on device)")
        assertEquals(HomeProblem.NoSpace, problemOf(RuntimeException(full), HomeProblem.NotDone))
        assertEquals(HomeProblem.NotDone, problemOf(RuntimeException("x"), HomeProblem.NotDone))
    }

    private fun HomeViewModel.said() = saved.value != null || problem.value != null

    /** The view model built with the real classes it uses in the app (#383's correction). */
    private fun viewModel(): HomeViewModel {
        val cache = MediaCache(folder.newFolder("cache"))
        files = ProjectFiles(folder.newFolder("projects"))
        val copies = SharedCopies(folder.newFolder(SharedCopies.FOLDER))
        val recordings = Recordings(File(folder.root, Recordings.FOLDER))
        repository =
            ProjectRepository(files, NoIndex, WallClock { 0L }, Dispatchers.IO, copies, recordings)
        open = OpenProjects(repository, scope)
        val model = HomeViewModel(
            projects = repository,
            open = open,
            transfer = ProjectFileTransfer(context),
            clock = WallClock { 0L },
            pictures = CachedProjectPictures(context, cache, repository),
            warmUp = ProjectWarmUp(context, cache),
        )
        models += model
        return model
    }

    /** A file a picker handed over, with [text] written into it. */
    private fun pick(text: String): Uri = Uri.fromFile(folder.newFile().apply { writeText(text) })

    /** Runs the main looper until [done], while the view model's work elsewhere ends. */
    private fun await(done: () -> Boolean) {
        repeat(500) {
            shadowOf(Looper.getMainLooper()).idle()
            if (done()) return
            Thread.sleep(10)
        }
    }

    /** Home's index, which this test doesn't read. */
    private object NoIndex : ProjectIndexDao {
        override fun observeAll(): Flow<List<ProjectIndexEntry>> = flowOf(emptyList())

        override suspend fun get(id: String): ProjectIndexEntry? = null

        override suspend fun upsert(entry: ProjectIndexEntry) = Unit

        override suspend fun delete(id: String) = Unit
    }

    /** A stand-in for MediaStore that refuses every save (A7). */
    private class RefusingMedia : ContentProvider() {
        override fun onCreate() = true

        override fun getType(uri: Uri): String? = null

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor? = null

        override fun insert(uri: Uri, values: ContentValues?): Uri =
            throw IllegalStateException("Refused")

        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?,
        ) = 0
    }
}
