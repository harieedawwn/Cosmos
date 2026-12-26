package tech.idct.clipra.feature.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withTimeoutOrNull
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.core.engine.preview.PreviewPlayer
import tech.idct.clipra.core.engine.preview.PreviewTuning
import tech.idct.clipra.core.engine.preview.PreviewTuning.Switch
import tech.idct.clipra.core.model.Cut
import tech.idct.clipra.core.model.OnScreen

/**
 * The preview player (#14): the composition follows every edit; while playing, the player drives
 * the playhead, and while paused, the playhead (scrubbing) seeks the player.
 */
@Composable
internal fun rememberEditorHost(viewModel: EditorViewModel, startMode: CosmosMode): EditorHost {
    val context = LocalContext.current
    // Kept while a tool's screen lies over the editor, and when the app comes back.
    val mode = rememberSaveable { mutableStateOf(startMode) }
    val host = remember {
        EditorHost(viewModel, PreviewPlayer(context, viewModel.mediaCache), mode)
    }
    DisposableEffect(host) {
        host.player.onEnded = { host.playing = false }
        onDispose { host.player.release() }
    }
    // What a note made on the editor says of it; read only when one is made.
    DisposableEffect(host) {
        val details = { host.details() }
        OnScreen.details = details
        onDispose { if (OnScreen.details === details) OnScreen.details = null }
    }
    Playback(host)
    return host
}

private const val LOOP_BACK_MS = 1_000L

private fun EditorHost.details(): Map<String, String> = buildMap {
    put("mode", mode.name)
    put("playheadUs", state.playheadUs.toString())
    put("playing", playing.toString())
    selected?.let { put("selected", "${it.type} ${it.id}") }
    panel?.let { put("panel", it.toString()) }
    board?.let { put("board", it.toString()) }
}

@Composable
private fun Playback(host: EditorHost) {
    val viewModel = host.viewModel
    val player = host.player
    val state by viewModel.state.collectAsStateWithLifecycle()
    val project = remember { derivedStateOf { state.project } }.value
    val recording = remember { derivedStateOf { state.voiceover?.recording == true } }.value
    // A cleaned voice (#39) that becomes ready also rebuilds, so the preview plays it.
    val voiceVersion by viewModel.mediaCache.voiceVersion.collectAsStateWithLifecycle()
    LaunchedEffect(project, voiceVersion) {
        host.liveTransform = null
        host.liveOpacity = null
        if (project == null) return@LaunchedEffect
        // Edits come in bursts while dragging; rebuild once they settle.
        if (player.hasProject || !PreviewTuning.isOn(Switch.OpenAtOnce)) delay(150)
        player.setProject(project, host.state.playheadUs)
        if (host.playing) player.play()
    }
    LaunchedEffect(host.playing) {
        if (!host.playing) {
            player.pause()
            return@LaunchedEffect
        }
        player.play()
        while (host.playing) {
            withFrameNanos { }
            // Stopped during the frame, as by Cut left (#293): the playhead is the editor's now.
            if (!host.playing) break
            val loop = host.loop
            if (loop != null && player.positionUs >= loop.last) {
                player.seekTo(loop.first)
                viewModel.seek(loop.first)
                // The player says its old place until it is there.
                withTimeoutOrNull(LOOP_BACK_MS) {
                    while (player.positionUs >= loop.last) withFrameNanos { }
                }
                continue
            }
            viewModel.seek(player.positionUs)
        }
    }
    LaunchedEffect(host) {
        snapshotFlow { state.playheadUs to host.playing }.collectLatest { (playhead, playing) ->
            if (playing) return@collectLatest
            // The player keeps up with a fast scrub by itself; seeking it had to wait here.
            if (!PreviewTuning.isOn(Switch.Redraw)) delay(16)
            player.seekTo(playhead)
        }
    }
    // While a voiceover records (#41), the project plays along without sound, so the speaker
    // doesn't get into the recording.
    LaunchedEffect(recording) {
        player.setVolume(if (recording) 0f else 1f)
        host.playing = recording
    }
}
