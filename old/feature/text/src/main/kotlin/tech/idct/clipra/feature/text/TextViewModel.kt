package tech.idct.clipra.feature.text

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tech.idct.clipra.core.data.di.ApplicationScope
import tech.idct.clipra.core.data.project.OpenProjects
import tech.idct.clipra.core.data.project.ProjectSession
import tech.idct.clipra.core.engine.media.MediaCache
import tech.idct.clipra.core.model.Animation
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.TextColors
import tech.idct.clipra.core.model.TextFonts
import tech.idct.clipra.core.model.TextSpec
import tech.idct.clipra.core.model.edit.AddText
import tech.idct.clipra.core.model.edit.SetAnimation
import tech.idct.clipra.core.model.edit.SetText
import tech.idct.clipra.core.model.edit.randomId
import javax.inject.Inject

/** What the Text screen shows: the text clip being edited. */
data class TextUiState(
    val project: Project? = null,
    val clip: Clip? = null,
    val loaded: Boolean = false,
)

@HiltViewModel
class TextViewModel @Inject constructor(
    private val projects: OpenProjects,
    val mediaCache: MediaCache,
    @param:ApplicationScope private val appScope: CoroutineScope,
    savedState: SavedStateHandle,
) : ViewModel() {
    private val projectId: String? = savedState["projectId"]

    /** The text clip being edited; the tablet editor's panels (#70) follow its selection. */
    private val clipId = MutableStateFlow<String?>(savedState["clipId"])

    /** Where the editor's playhead was; the preview shows this moment. */
    val playheadUs: Long = savedState["playheadUs"] ?: 0L

    private var session: ProjectSession? = null
    private val mutableState = MutableStateFlow(TextUiState())

    val state: StateFlow<TextUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            val opened = projectId?.let { projects.acquire(it) }
            session = opened
            if (opened == null) {
                mutableState.update { it.copy(loaded = true) }
                return@launch
            }
            combine(opened.state, clipId, ::Pair).collect { (session, id) ->
                mutableState.update {
                    it.copy(
                        project = session.project,
                        clip = id?.let { session.project.findClip(it)?.second }
                            ?.takeIf { clip -> clip.text != null },
                        loaded = true,
                    )
                }
            }
        }
    }

    /** Edits [id] from now on, or nothing (the tablet editor's selection, #70). */
    fun select(id: String?) {
        clipId.value = id
    }

    /**
     * Adds [words] at [atUs] for three seconds over the video, on the first free layer above, as
     * the editor's own new text looks; returns its id, or null when it couldn't be added.
     */
    fun addText(words: String, atUs: Long): String? {
        val session = session ?: return null
        val clip = Clip(
            id = randomId(),
            type = ClipType.Text,
            startUs = atUs.coerceAtLeast(0),
            durationUs = NEW_TEXT_US,
            text = TextSpec(
                text = words,
                font = TextFonts.BRICOLAGE,
                weight = 800,
                size = 0.08f,
                color = TextColors.WHITE,
            ),
        )
        if (session.edit(AddText(clip)) != null) return null
        select(clip.id)
        return clip.id
    }

    /** Commits a change to the words or the style. */
    fun setSpec(spec: TextSpec) {
        val clip = state.value.clip ?: return
        if (clip.text != spec) session?.edit(SetText(clip.id, spec))
    }

    /**
     * Commits [words] as the words of [clipId], whichever clip is edited now: what was typed into
     * a clip lands in it even when the selection has moved on (#70).
     */
    fun setWords(clipId: String, words: String) {
        val session = session ?: return
        val spec = session.state.value.project.findClip(clipId)?.second?.text ?: return
        if (spec.text != words) session.edit(SetText(clipId, spec.copy(text = words)))
    }

    /** Commits the text's animation in and out (#33). */
    fun setAnimation(animation: Animation) {
        val clip = state.value.clip ?: return
        if (clip.animation != animation) session?.edit(SetAnimation(clip.id, animation))
    }

    override fun onCleared() {
        if (session != null && projectId != null) appScope.launch { projects.release(projectId) }
    }

    private companion object {
        /** New text lasts three seconds, as the editor's own. */
        const val NEW_TEXT_US = 3_000_000L
    }
}
