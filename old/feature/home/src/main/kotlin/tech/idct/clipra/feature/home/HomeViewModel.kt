package tech.idct.clipra.feature.home

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import tech.idct.clipra.core.data.project.OpenProjects
import tech.idct.clipra.core.data.project.ProjectRepository
import tech.idct.clipra.core.data.project.ProjectSummary
import tech.idct.clipra.core.data.project.WallClock
import tech.idct.clipra.core.engine.export.ProjectFileTransfer
import tech.idct.clipra.core.engine.preview.ProjectWarmUp
import java.io.FileNotFoundException
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val projects: ProjectRepository,
    /**
     * Renames and deletes through the open projects, so a project kept open can't be written
     * back with its old name or after its delete (#402, #407).
     */
    private val open: OpenProjects,
    private val transfer: ProjectFileTransfer,
    private val clock: WallClock,
    /** The pictures in the project frames. */
    val pictures: CachedProjectPictures,
    /** Opens a tapped project's decoders while its screen is built. */
    private val warmUp: ProjectWarmUp,
) : ViewModel() {
    /** Recent projects, last edited first; null until the index has loaded. */
    val recent: StateFlow<List<ProjectSummary>?> = projects.observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The time "Edited … ago" is measured from, refreshed every minute. */
    val now: StateFlow<Long> = flow {
        while (true) {
            emit(clock.nowMillis())
            delay(60_000)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), clock.nowMillis())

    private val mutableSaved = MutableStateFlow<String?>(null)

    /** The project file just saved to Download/Cosmos, by name, until Home has said so. */
    val saved: StateFlow<String?> = mutableSaved.asStateFlow()

    fun dismissSaved() {
        mutableSaved.value = null
    }

    private val mutableProblem = MutableStateFlow<HomeProblem?>(null)

    /** What could not be done, until the user has seen it. */
    val problem: StateFlow<HomeProblem?> = mutableProblem.asStateFlow()

    /** Does again what [problem] is about; nothing where that can't help. */
    private var again: () -> Unit = {}

    fun dismissProblem() {
        mutableProblem.value = null
    }

    fun retry() = again()

    private val mutableImporting = MutableStateFlow(false)

    /** A picked project file is being read; one in the cloud takes a while. */
    val importing: StateFlow<Boolean> = mutableImporting.asStateFlow()

    fun rename(id: String, name: String): Job =
        attempt(HomeProblem.NotDone, { rename(id, name) }) { open.rename(id, name.trim()) }

    fun duplicate(id: String, name: String): Job =
        attempt(HomeProblem.NotDone, { duplicate(id, name) }) { projects.duplicate(id, name) }

    fun delete(id: String): Job = attempt(HomeProblem.NotDone, { delete(id) }) { open.delete(id) }

    private var opening: Job? = null

    /**
     * Hands project [id] to [onReady] once its document is known to be readable: a damaged one
     * says so here, on Home, instead of ending the app in the editor.
     */
    fun open(id: String, onReady: (String) -> Unit) {
        if (opening?.isActive == true) return
        opening = attempt(HomeProblem.OpenFailed) {
            val project = projects.load(id) ?: throw FileNotFoundException(id)
            // Beside the editor's first composition, which doesn't wait for it.
            viewModelScope.launch { warmUp.start(project) }
            onReady(id)
        }
    }

    /** Saves the project's file to Download/Cosmos (#339), to take it to another phone. */
    fun saveFile(id: String): Job = attempt(HomeProblem.SaveFailed, { saveFile(id) }) {
        val project = projects.load(id) ?: throw FileNotFoundException(id)
        mutableSaved.value = transfer.save(project)
    }

    /**
     * Imports the project file at [uri] (#339) and hands the new project's id to [onImported];
     * a file Cosmos can't read leaves the projects as they are and says so.
     */
    fun import(uri: Uri, onImported: (String) -> Unit): Job = attempt(HomeProblem.ImportFailed) {
        mutableImporting.value = true
        try {
            val project = projects.import(transfer.read(uri))
            onImported(project.id)
        } finally {
            mutableImporting.value = false
        }
    }

    /** Runs [work]; when it fails, says what the user can do, with [retry] behind its button. */
    private fun attempt(
        otherwise: HomeProblem,
        retry: () -> Unit = {},
        work: suspend () -> Unit,
    ): Job = viewModelScope.launch {
        try {
            work()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            again = retry
            mutableProblem.value = problemOf(error, otherwise)
        }
    }
}
