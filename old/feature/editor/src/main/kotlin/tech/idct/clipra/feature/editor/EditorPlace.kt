package tech.idct.clipra.feature.editor

import android.os.Bundle
import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * Where the user was in the project: the playhead, the clip selected and the zoom. Written only
 * when Android asks for the saved state, so a moving playhead costs nothing, and read back when
 * the editor returns after Android ended the app in the background.
 */
internal fun keepPlace(savedState: SavedStateHandle, state: MutableStateFlow<EditorUiState>) {
    savedState.get<Bundle>(PLACE)?.let { place ->
        state.update {
            it.copy(
                playheadUs = place.getLong(PLAYHEAD),
                selectedClipId = place.getString(SELECTED),
                dpPerSecond = place.getFloat(ZOOM, it.dpPerSecond),
            )
        }
    }
    savedState.setSavedStateProvider(PLACE) {
        Bundle().apply {
            putLong(PLAYHEAD, state.value.playheadUs)
            putString(SELECTED, state.value.selectedClipId)
            putFloat(ZOOM, state.value.dpPerSecond)
        }
    }
}

private const val PLACE = "place"
private const val PLAYHEAD = "playheadUs"
private const val SELECTED = "selectedClipId"
private const val ZOOM = "dpPerSecond"
