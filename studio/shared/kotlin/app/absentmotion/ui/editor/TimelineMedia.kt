package app.absentmotion.ui.editor

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import app.absentmotion.editor.MultiSelect
import app.absentmotion.media.VideoProxies
import app.absentmotion.media.videoUris
import app.absentmotion.ui.theme.Motion
import kotlinx.coroutines.flow.collectLatest

/**
 * Holds timeline draw-phase facts in snapshot state so updating thumbnails, proxy progress,
 * or grip appearance only redraws the Canvas without recomposing Timeline chrome.
 */
@Stable
internal class TimelineFacts(
    val picturesState: MutableState<Map<Long, StripPicture>>,
    val proxies: State<Map<String, Float>>,
    val proxiedState: MutableState<Set<String>>,
    val appear: State<Float>,
) {
    val pictures: Map<Long, StripPicture> get() = picturesState.value
    val proxied: Set<String> get() = proxiedState.value
}

@Composable
internal fun rememberTimelineFacts(view: TimelineView): TimelineFacts {
    val state = view.state
    val picturesState = remember(view) { mutableStateOf<Map<Long, StripPicture>>(emptyMap()) }
    val proxies = VideoProxies.progress.collectAsState()
    val proxiedState = remember(view) { mutableStateOf<Set<String>>(emptySet()) }
    val appear = remember(state.selectedId) { mutableFloatStateOf(if (state.selectedId == null) 1f else 0f) }

    LaunchedEffect(appear) { Animatable(appear.floatValue).animateTo(1f, Motion.enter()) { appear.floatValue = value } }
    LaunchedEffect(view, state.playing) { if (state.playing) view.followPlayback() }
    if (!state.lookOnly && !view.cosmosMode) LaunchedEffect(view) {
        val reveal = Animatable(lockReveal)
        snapshotFlow { state.selectedId != null || MultiSelect.active && MultiSelect.ids.isNotEmpty() }.collectLatest { on ->
            reveal.animateTo(if (on) 1f else 0f, tween(180)) { lockReveal = value }
        }
    }
    return remember(view, proxies, appear) { TimelineFacts(picturesState, proxies, proxiedState, appear) }
}

/**
 * Leaf composable that loads video strip pictures and waveforms off-thread.
 * Kept isolated so crossing a 2 s strip bucket never recomposes the Timeline container.
 */
@Composable
internal fun TimelineMediaLoader(view: TimelineView, facts: TimelineFacts) {
    val state = view.state
    val strips by remember(view) { derivedStateOf { view.stripWindow() } }
    val proxyRevision by VideoProxies.revision.collectAsState()
    val context = app.absentmotion.platform.LocalContext.current.applicationContext
    val videos = remember(state.scene.node) { state.scene.videoUris() }
    val proxied by produceState(emptySet<String>(), videos, proxyRevision) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { VideoProxies.among(context, videos) }
    }
    facts.proxiedState.value = proxied
    val mediaPictures = buildMap {
        for (layer in strips.clips?.mapNotNull { state.scene.layer(it) } ?: strips.rows.mapNotNull { view.layerAt(it) }) {
            val info = layer.mediaFill?.let { state.scene.media(it.uri) }
            val turned = info?.orientation == 90 || info?.orientation == 270
            val width = (if (turned) info.height else info?.width)?.coerceAtLeast(1) ?: 1
            val height = (if (turned) info.width else info?.height)?.coerceAtLeast(1) ?: 1
            val tileMs = (if (view.cosmosMode) 40f else 23f) * width / height * 1000 / view.dpPerSecond
            key(layer.id) { mediaStripPicture(layer, state.scene, state.engine, strips.fromMs, strips.toMs, tileMs)?.let { put(layer.id, it) } }
        }
    }
    facts.picturesState.value = mediaPictures
    LoadWaveforms(state.scene)
}
