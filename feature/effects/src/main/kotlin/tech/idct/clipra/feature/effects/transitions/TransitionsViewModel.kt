package tech.idct.clipra.feature.effects.transitions

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tech.idct.clipra.core.data.di.ApplicationScope
import tech.idct.clipra.core.data.project.OpenProjects
import tech.idct.clipra.core.data.project.ProjectSession
import tech.idct.clipra.core.engine.media.MediaCache
import tech.idct.clipra.core.model.Cut
import tech.idct.clipra.core.model.Easing
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.Transition
import tech.idct.clipra.core.model.Transitions
import tech.idct.clipra.core.model.cutAfter
import tech.idct.clipra.core.model.edit.ApplyTransitionToAll
import tech.idct.clipra.core.model.edit.SetTransition
import tech.idct.clipra.core.model.transitionOn
import javax.inject.Inject

/**
 * What the Transitions screen shows: the cut after the editor's clip and its transition, if
 * any.
 */
data class TransitionsUiState(
    val project: Project? = null,
    val cut: Cut? = null,
    val transition: Transition? = null,
    val loaded: Boolean = false,
)

@HiltViewModel
class TransitionsViewModel @Inject constructor(
    private val projects: OpenProjects,
    val mediaCache: MediaCache,
    @param:ApplicationScope private val appScope: CoroutineScope,
    savedState: SavedStateHandle,
) : ViewModel() {
    private val projectId: String? = savedState["projectId"]

    // The clip before the cut.
    private val clipId: String? = savedState["clipId"]

    private var session: ProjectSession? = null
    private val mutableState = MutableStateFlow(TransitionsUiState())

    val state: StateFlow<TransitionsUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            val opened = projectId?.let { projects.acquire(it) }
            session = opened
            if (opened == null) {
                mutableState.update { it.copy(loaded = true) }
                return@launch
            }
            opened.state.collect { session ->
                val cut = clipId?.let { session.project.cutAfter(it) }
                mutableState.update {
                    it.copy(
                        project = session.project,
                        cut = cut,
                        transition = cut?.let { c -> session.project.transitionOn(c) },
                        loaded = true,
                    )
                }
            }
        }
    }

    /** Puts transition [type] on the cut (null removes it), keeping its duration and easing. */
    fun pick(type: String?) {
        val cut = state.value.cut ?: return
        val current = state.value.transition
        session?.edit(
            SetTransition(
                cut.layerId,
                cut.timeUs,
                type,
                current?.durationUs ?: Transitions.DEFAULT_DURATION_US,
                current?.easing ?: Easing.EaseInOut,
            ),
        )
    }

    fun setDuration(durationUs: Long) = change { it.copy(durationUs = durationUs) }

    fun setEasing(easing: Easing) = change { it.copy(easing = easing) }

    /** Puts this cut's transition on every cut. */
    fun applyToAll() {
        val current = state.value.transition
        session?.edit(
            ApplyTransitionToAll(
                current?.type,
                current?.durationUs ?: Transitions.DEFAULT_DURATION_US,
                current?.easing ?: Easing.EaseInOut,
            ),
        )
    }

    override fun onCleared() {
        if (session != null && projectId != null) appScope.launch { projects.release(projectId) }
    }

    private fun change(edit: (Transition) -> Transition) {
        val current = state.value.transition ?: return
        val next = edit(current)
        session?.edit(
            SetTransition(next.layerId, next.cutTimeUs, next.type, next.durationUs, next.easing),
        )
    }
}
