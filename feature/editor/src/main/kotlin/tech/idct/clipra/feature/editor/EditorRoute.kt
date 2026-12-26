package tech.idct.clipra.feature.editor

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.adaptive.LocalWindowLayout
import tech.idct.clipra.core.designsystem.adaptive.WindowLayout
import tech.idct.clipra.core.designsystem.component.RenameProjectDialog
import tech.idct.clipra.core.designsystem.feel.rememberHaptics
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.core.model.Cells
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.transformAt
import tech.idct.clipra.feature.editor.find.Names
import tech.idct.clipra.feature.editor.layers.MotionPath
import tech.idct.clipra.feature.editor.layers.TransformOverlay
import tech.idct.clipra.feature.editor.layers.isVisual
import tech.idct.clipra.feature.editor.layers.rememberDrawnPart
import tech.idct.clipra.feature.editor.layers.sourceSize
import tech.idct.clipra.feature.editor.mine.LocalMine
import tech.idct.clipra.feature.editor.mine.startMode
import tech.idct.clipra.feature.editor.panel.PanelActions
import tech.idct.clipra.feature.editor.tablet.InspectorActions
import tech.idct.clipra.feature.editor.tablet.TabletEditorActions
import tech.idct.clipra.feature.editor.tablet.TabletEditorScreen
import tech.idct.clipra.feature.editor.timeline.Filmstrip
import tech.idct.clipra.feature.editor.timeline.FilmstripLoader
import tech.idct.clipra.feature.editor.timeline.LayerHeaderActions
import tech.idct.clipra.feature.editor.timeline.TimelineGeometry
import tech.idct.clipra.feature.editor.timeline.WaveformLoader
import tech.idct.clipra.feature.editor.track.TrackPictures

/** How long the sheet waits for the editor to look at the files again once it is back. */
private const val FIND_MISSING_WAIT_MS = 3_000L

@Composable
internal fun EditorRoute(
    actions: EditorActions,
    pickMedia: Boolean = false,
    autoCaptions: Boolean = false,
    findMissing: Boolean = false,
    onFindMissingShown: () -> Unit = {},
    shared: List<String> = emptyList(),
    startMode: CosmosMode? = null,
    viewModel: EditorViewModel = hiltViewModel(),
) {
    // The playhead and the zoom change many times a second while playing, scrubbing or pinching.
    // Nothing here is composed for them: what shows them reads them itself.
    val now = viewModel.state.collectAsStateWithLifecycle()
    val mine by viewModel.mine.state.collectAsStateWithLifecycle()
    val state by remember(now) {
        derivedStateOf { now.value.copy(playheadUs = 0, dpPerSecond = 1f) }
    }
    // Back closes the editor as Close does, saving first (#402). The boards and the voiceover
    // panel below register their own Back later, so while one is open, Back closes it first.
    BackHandler { viewModel.close(actions.onClose) }
    val pickers = rememberEditorPickers(viewModel, pickMedia, autoCaptions, shared)
    // Nothing is laid out before it is known how: a moment, while the project is read as well.
    val own = mine ?: return
    val host = rememberEditorHost(viewModel, startMode ?: own.startMode)
    host.actions = actions
    host.newText = stringResource(R.string.editor_new_text)
    // Rename project (#421), over the phone's and the tablet's editor alike.
    var renaming by rememberSaveable { mutableStateOf(false) }

    // Saves when the app goes to the background, so a killed app loses nothing (#10).
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        host.playing = false
        // A voiceover keeps what was recorded (the microphone stops in the background).
        viewModel.stopRecording()
        viewModel.flush()
    }
    // Files can go while Cosmos is in the background, the system can clear the proxies, and a
    // picker (often a sheet that only pauses the editor) can give access back: the editor looks
    // at the media again each time it resumes (#213).
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.recheckMedia() }
    // Back from Export's Find files (#212): the sheet opens once the editor knows what is
    // missing. It looks again on resume, so a file that came back meanwhile opens nothing.
    LaunchedEffect(findMissing) {
        if (!findMissing) return@LaunchedEffect
        val missing = withTimeoutOrNull(FIND_MISSING_WAIT_MS) {
            viewModel.state.first { it.missingMedia.isNotEmpty() }
        }
        if (missing != null) host.missingSheet = true
        onFindMissingShown()
    }

    if (state.loaded && state.project == null) {
        // The project is gone (deleted elsewhere): back to Home.
        LaunchedEffect(Unit) { actions.onClose() }
        return
    }
    val project = state.project ?: return
    // The picked media brought sound (Home's "Auto captions", #231): on to Auto captions, with
    // the editor below for Back.
    if (state.captionsNext) {
        LaunchedEffect(Unit) {
            viewModel.captionsOpened()
            host.playing = false
            actions.onTool(EditorTool.Captions, ToolTarget(project.id, null, host.state.playheadUs))
        }
    }
    val selected = state.selectedClipId?.let { project.findClip(it)?.second }
    val board = host.board
    if (board != null && selected != null) {
        ClipraTheme(mode = host.mode) {
            EditorBoardScreen(host, board, project, selected, now.value.playheadUs)
        }
        return
    }
    if (board != null) host.closeBoard()
    if (state.voiceover != null) {
        BackHandler {
            if (host.recording) viewModel.stopRecording() else viewModel.closeVoiceover()
        }
    }
    if (selected == null) host.panel = null
    CompositionLocalProvider(LocalMine provides own) {
        EditorWindow(now, state, project, selected, host, pickers) { renaming = true }
    }
    EditorSheets(state, project, host, pickers)
    if (renaming) {
        RenameProjectDialog(
            current = project.name,
            onRename = {
                viewModel.rename(it)
                renaming = false
            },
            onDismiss = { renaming = false },
        )
    }
}

/** The editor itself, as the window has room for it: the phone's or the tablet's. */
@Composable
private fun EditorWindow(
    now: State<EditorUiState>,
    state: EditorUiState,
    project: Project,
    selected: Clip?,
    host: EditorHost,
    pickers: EditorPickers,
    onRename: () -> Unit,
) {
    val viewModel = host.viewModel
    val context = LocalContext.current
    val filmstrips = remember { FilmstripLoader(context.applicationContext, viewModel.mediaCache) }
    val waveforms = remember { WaveformLoader(context.applicationContext, viewModel.mediaCache) }
    val haptics = rememberHaptics()
    val callbacks = remember(host, pickers, haptics) {
        editorCallbacks(host, pickers, haptics.tick, onRename)
    }
    // The tablet's timeline is wider at the same zoom (#69), and its filmstrips follow.
    val tablet = LocalWindowLayout.current == WindowLayout.Tablet
    SideEffect { viewModel.mainTrackOnly = !tablet }
    val previewOverlay: @Composable () -> Unit = {
        PreviewHandles(host, project, selected) { now.value.playheadUs }
    }
    if (tablet) {
        val all = now.value
        val timelineDps = all.dpPerSecond * TimelineGeometry.TABLET_DP_PER_SECOND /
            TimelineGeometry.DEFAULT_DP_PER_SECOND
        val pictureVersions by filmstrips.versions.collectAsStateWithLifecycle()
        TabletEditorScreen(
            state = all,
            playing = host.playing,
            callbacks = callbacks,
            actions = tabletActions(host),
            preview = { PreviewSurface(player = host.player) },
            previewOverlay = previewOverlay,
            filmstrip = { clip, width, height ->
                Filmstrip(filmstrips, project, clip, width, height, timelineDps)
            },
            waveforms = waveforms,
            thumbnail = { filmstrips.thumbnail(project, it) },
            pictureVersions = pictureVersions,
            panels = host.actions.tabletPanels,
        )
        return
    }
    val pictures = remember { TrackPictures(filmstrips, waveforms) }
    // Pictures whose old files were deleted (ADR 0009) are asked for again.
    LaunchedEffect(pictures) { filmstrips.versions.drop(1).collect { pictures.forget() } }
    ClipraTheme(mode = host.mode) {
        EditorScreen(
            state = state,
            playing = host.playing,
            callbacks = callbacks,
            preview = { PreviewSurface(player = host.player) },
            previewOverlay = previewOverlay,
            playheadUs = remember(now) { { now.value.playheadUs } },
            dpPerSecond = remember(now) { { now.value.dpPerSecond } },
            pictures = pictures,
            panel = host.panel,
            panelActions = remember(host) { panelActions(host) },
            names = remember(host.actions) {
                Names(host.actions.effectName, host.actions.transitionName)
            },
            givingLook = host.lookFrom != null,
        )
    }
}

/**
 * Handles on the selected clip while it is on screen and the preview is paused. An adjustment
 * clip (#23) has no picture of its own to move.
 */
@Composable
internal fun PreviewHandles(
    host: EditorHost,
    project: Project,
    selected: Clip?,
    playheadUs: () -> Long,
) {
    if (selected == null || !selected.isVisual() || selected.type == ClipType.Adjustment) return
    if (host.playing) return
    // An animated clip moves with the playhead; any other composes nothing while it is scrubbed.
    val shown by remember(selected) {
        derivedStateOf {
            val at = playheadUs()
            if (selected.contains(at)) selected.transformAt(at - selected.startUs) else null
        }
    }
    val frame = project.format.outputSize
    if (host.mode == CosmosMode.Effect) MotionPath(selected, project.format)
    TransformOverlay(
        transform = host.liveTransform ?: shown ?: return,
        frame = frame,
        content = rememberDrawnPart(selected, frame),
        source = sourceSize(project, selected),
        onChange = { host.transformLive(selected.id, it) },
        onCommit = { host.viewModel.setTransform(selected.id, it) },
        cell = Cells.rect(project.format, selected.cell),
    )
}

private fun tabletActions(host: EditorHost): TabletEditorActions {
    val viewModel = host.viewModel
    return TabletEditorActions(
        onAddMedia = { host.whenNotRecording { viewModel.addToTimeline(it) } },
        onSnap = viewModel::setSnap,
        onRipple = viewModel::setRipple,
        onAddLayer = viewModel::addLayer,
        onStabilize = { if (host.selected?.type == ClipType.Video) host.openStabilize() },
        layers = LayerHeaderActions(
            onHidden = viewModel::setHidden,
            onMuted = viewModel::setMuted,
            onLocked = viewModel::setLocked,
        ),
        inspector = InspectorActions(
            onTransform = viewModel::setTransform,
            onBlend = viewModel::setBlend,
            onColor = viewModel::setColor,
            onAutoColor = viewModel::autoColor,
            onPasteColor = viewModel::pasteColor,
            onAudio = viewModel::setAudio,
            onNormalize = viewModel::setNormalize,
            onSpeed = viewModel::setSpeed,
            onAnimation = viewModel::setAnimation,
            effectName = host.actions.effectName,
        ),
    )
}

/** What opens over the editor without leaving it: the layers, missing media, a relink question. */
@Composable
private fun EditorSheets(
    state: EditorUiState,
    project: Project,
    host: EditorHost,
    pickers: EditorPickers,
) {
    if (host.layersSheet) {
        LayersSheet(
            project = project,
            playheadUs = host.state.playheadUs,
            actions = layerActions(host.viewModel),
            onDismiss = { host.layersSheet = false },
        )
    }
    val missing = missingFiles(project, state.missingMedia)
    // Once every file is found again, the sheet has nothing left to show.
    if (host.missingSheet && missing.isEmpty()) host.missingSheet = false
    if (host.missingSheet) {
        MissingMediaSheet(
            files = missing,
            onFind = pickers.missing,
            onDismiss = { host.missingSheet = false },
        )
    }
    state.relinkCandidate?.let { candidate ->
        RelinkDialog(
            candidate = candidate,
            onUse = host.viewModel::confirmRelink,
            onCancel = host.viewModel::cancelRelink,
        )
    }
}
