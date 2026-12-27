package tech.idct.clipra.feature.editor.track

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import tech.idct.clipra.core.data.mine.AddSide
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.ClipraIcon
import tech.idct.clipra.core.designsystem.component.SmallAction
import tech.idct.clipra.core.designsystem.feel.Feel
import tech.idct.clipra.core.designsystem.feel.isTalkBackOn
import tech.idct.clipra.core.designsystem.feel.pressScale
import tech.idct.clipra.core.designsystem.feel.rememberHaptics
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.engine.preview.PreviewTuning
import tech.idct.clipra.core.engine.preview.PreviewTuning.Switch
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.ShapeKind
import tech.idct.clipra.core.model.edit.Edge
import tech.idct.clipra.core.model.edit.LayerTarget
import tech.idct.clipra.core.model.edit.Snapping
import tech.idct.clipra.core.model.edit.linkedChain
import tech.idct.clipra.core.model.edit.randomId
import tech.idct.clipra.feature.editor.EditorUiState
import tech.idct.clipra.feature.editor.R
import tech.idct.clipra.feature.editor.mine.LocalMine
import tech.idct.clipra.feature.editor.mine.scale
import tech.idct.clipra.feature.editor.panel.look
import tech.idct.clipra.feature.editor.timeline.TimelineActions
import tech.idct.clipra.feature.editor.timeline.clipName
import kotlin.math.roundToInt

/** What only the phone's timeline does. */
class TrackActions(
    val timeline: TimelineActions,
    /** A clip was held at [timeUs]; [root] is the finger in the window's root, in pixels. */
    val onHold: (clipId: String, timeUs: Long, root: Offset) -> Unit = { _, _, _ -> },
    /** The holding finger went on, and lifted (or was taken away). */
    val onHoldMoved: (root: Offset) -> Unit = {},
    val onHoldEnded: (cancelled: Boolean) -> Unit = {},
    /** A keyframe was tapped: it opens in Effect. */
    val onKeyframe: (clipId: String, timeUs: Long) -> Unit = { _, _ -> },
    /** What the layers' names do in Effect. */
    val layers: LayerRowActions = LayerRowActions(),
    /** Adds something; the button is at the end of the main track or under the layers. */
    val onAdd: (root: Offset) -> Unit = { timeline.onAddMedia() },
    /** Quick hands: null while the user has them off. */
    val quick: QuickTouch? = null,
)

/** Two taps in a row, and taps with more fingers than one. */
class QuickTouch(
    val onClip: (clipId: String) -> Unit = {},
    /** Beside the clips, on the side [later] of the playhead; null while that does nothing. */
    val onBeside: ((later: Boolean) -> Unit)? = null,
    val onFingers: (Int) -> Unit = {},
)

class LayerRowActions(
    /** Moves a layer to [toIndex], counted from the lowest. */
    val onMove: (layerId: String, toIndex: Int) -> Unit = { _, _ -> },
    val onHidden: (layerId: String, Boolean) -> Unit = { _, _ -> },
    val onMuted: (layerId: String, Boolean) -> Unit = { _, _ -> },
    val onLocked: (layerId: String, Boolean) -> Unit = { _, _ -> },
)

/**
 * The phone's timeline: one surface that is drawn, with no composable for a clip. The playhead
 * stands in the middle. Above the main track lie the other layers, the highest on top; under it
 * the sounds. [playheadUs] and [dpPerSecond] are read only while drawing and touching, so
 * neither scrubbing nor zooming composes anything here.
 */
@Composable
fun PhoneTimeline(
    state: EditorUiState,
    playheadUs: () -> Long,
    dpPerSecond: () -> Float,
    actions: TrackActions,
    pictures: TrackPictures,
    modifier: Modifier = Modifier,
    look: TrackLook = TrackLook.Tracks,
    /** Shows the button that adds; it would lie over the chosen clip next to a panel. */
    adds: Boolean = true,
) {
    val project = state.project ?: return
    val mine = LocalMine.current
    val scale = if (look == TrackLook.Strip) 1f else mine.trackHeight.scale
    val colors = ClipraTheme.colors
    val type = ClipraTheme.typography
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val words = nameless()
    val only = state.selectedClipId.takeIf { look == TrackLook.Strip }
    val model = remember(
        project,
        state.missingMedia,
        state.previewOnlyMedia,
        state.beats,
        words,
        look,
        only,
        scale,
    ) {
        TrackModel.of(
            project,
            state.missingMedia,
            state.previewOnlyMedia,
            state.beats,
            look,
            only,
            scale,
        ) { clip ->
            clipName(project, clip).ifEmpty {
                words[clip.shape?.kind]
                    ?: words.getValue(null)
            }
        }
    }
    val choice = remember(project, state.selectedClipId) {
        TrackChoice(
            state.selectedClipId,
            state.selectedClipId?.let { project.linkedChain(it) }.orEmpty(),
        )
    }
    val track = remember(playheadUs, dpPerSecond, look) {
        TrackState(playheadUs, dpPerSecond, look)
    }
    val missing = stringResource(R.string.editor_missing_media)
    val original = stringResource(R.string.editor_original_missing)
    val gutter = if (look == TrackLook.Layers) rememberGutterPainter(measurer) else null
    val painter = remember(colors, type, measurer, pictures, missing, original, gutter) {
        TrackPainter(colors, type, measurer, pictures, missing, original, gutter)
    }
    val sheets = if (PreviewTuning.isOn(Switch.Sheets)) rememberTrackSheets() else null
    SideEffect { track.rowsHeight = model.height }
    LaunchedEffect(model, track, state.selectedClipId) {
        // The main track is in view when the editor opens; a chosen clip stays in view, also
        // while the line over the timeline moves.
        val row = model.clip(state.selectedClipId)?.let { model.rows[it.row] } ?: model.main
        snapshotFlow { track.size }.collect { row?.let { track.reveal(it, model.rows) } }
    }
    LoadPictures(model, track, pictures)
    val touch = rememberTouch(model, state, track, actions)
    val density = LocalDensity.current.density
    Box(
        modifier = modifier
            .background(colors.timelineBackground)
            .clipToBounds()
            .onGloballyPositioned {
                track.corner = it.positionInRoot()
                track.size = Size(it.size.width / density, it.size.height / density)
            }
            .testTag("timeline"),
    ) {
        Spacer(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    // A panel can leave a strip too low to show a track: better nothing in it.
                    if (look == TrackLook.Strip || size.height >= LEAST_DP * density) {
                        if (sheets != null) {
                            with(sheets) { draw(painter, model, track, choice) }
                        } else {
                            with(painter) { draw(model, track, choice) }
                        }
                    }
                }
                .pointerInput(track) { trackGestures(track) { touch() } }
                .testTag("tracks"),
        )
        if (isTalkBackOn()) {
            ClipNodes(model, track, state.selectedClipId, choice.linked, actions)
            if (look == TrackLook.Layers) LayerNodes(model, track, actions)
        }
        if (look == TrackLook.Strip || !adds) return@Box
        val main = model.main.takeIf { look == TrackLook.Tracks }
        val left = mine.addSide == AddSide.Left
        AddMedia(
            onClick = { actions.onAdd(track.corner + it) },
            label = if (main != null) R.string.editor_add_media else R.string.editor_add,
            modifier = Modifier
                .align(if (left) Alignment.TopStart else Alignment.TopEnd)
                .offset {
                    val middle = when {
                        look == TrackLook.Layers -> track.size.height - ADD / 2 - 4
                        main == null -> track.size.height / 2
                        else -> track.y(main.top + main.height / 2)
                    }
                    val top = (middle - ADD / 2) * density
                    val side = (12 * density).roundToInt()
                    IntOffset(if (left) side else -side, top.roundToInt())
                },
        )
    }
}

private const val ADD = 48f

/** The ruler and most of a track, in dp. */
private const val LEAST_DP = 56

/** How far the clip is from [timeUs]; 0 when it plays then. */
private fun TrackClip.away(timeUs: Long): Long =
    maxOf(clip.startUs - timeUs, timeUs - clip.endUs, 0L)

/** What a clip without a name of its own is called, by its kind of shape; null for any other. */
@Composable
private fun nameless(): Map<ShapeKind?, String> {
    val shapes = ShapeKind.entries.map { stringResource(it.look.first) }
    val adjustment = stringResource(R.string.editor_clip_adjustment)
    return remember(shapes, adjustment) {
        ShapeKind.entries.zip(shapes).toMap() + (null to adjustment)
    }
}

/** Adds to the project. It floats at the edge, over whatever passes under it. */
@Composable
private fun AddMedia(onClick: (Offset) -> Unit, @StringRes label: Int, modifier: Modifier) {
    val colors = ClipraTheme.colors
    var middle by remember { mutableStateOf(Offset.Zero) }
    SmallAction(
        onClick = { onClick(middle) },
        label = stringResource(label),
        color = colors.accent,
        drawn = 40.dp,
        modifier = modifier
            .size(ADD.dp)
            .onGloballyPositioned { middle = it.boundsInParent().center }
            .testTag("add-media"),
    ) {
        ClipraIcon(ClipraIcons.Add, contentDescription = null, tint = colors.onAccent, size = 21.dp)
    }
}

/** Keeps the frames and waves around the playhead loaded as it moves. */
@Composable
private fun LoadPictures(model: TrackModel, track: TrackState, pictures: TrackPictures) {
    LaunchedEffect(model, track, pictures) {
        snapshotFlow {
            // Half a screen at a time: a small move asks for nothing new.
            val half = track.duration(track.size.width / 2).coerceAtLeast(1)
            Triple(track.playheadUs() / half, half, track.size)
        }.collectLatest { (step, half, size) ->
            if (size.width > 0f) pictures.load(model, (step - 1) * half, (step + 2) * half)
        }
    }
}

/** Turns what the finger does into edits, with the state as it is when it happens. */
@Composable
private fun rememberTouch(
    model: TrackModel,
    state: EditorUiState,
    track: TrackState,
    actions: TrackActions,
): () -> TrackTouch {
    val haptics = rememberHaptics()
    val currentModel by rememberUpdatedState(model)
    val currentState by rememberUpdatedState(state)
    val current by rememberUpdatedState(actions)
    val touch = remember(track, haptics) {
        object : TrackTouch {
            /** What a drag can catch on, found once as it begins. */
            private var targets: List<Long> = emptyList()

            override val model get() = currentModel
            override val selectedId get() = currentState.selectedClipId
            override val quick get() = current.quick

            override fun tap(hit: TrackHit) = when (hit) {
                is TrackHit.OnClip -> current.timeline.onSelect(hit.clip.id)

                is TrackHit.Grip -> Unit

                is TrackHit.Trim -> Unit

                is TrackHit.Transition -> current.timeline.onTransition(hit.clip.id)

                is TrackHit.Keyframe -> current.onKeyframe(hit.clip.id, hit.timeUs)

                is TrackHit.Missing -> {
                    current.timeline.onSelect(hit.clip.id)
                    hit.clip.clip.source?.let { current.timeline.onMissing(it.mediaId) }
                    Unit
                }

                is TrackHit.Name -> {
                    val now = track.playheadUs()
                    val clip = hit.row.clips.minByOrNull { it.away(now) }
                    current.timeline.onSelect(clip?.id)
                }

                is TrackHit.Flag -> {
                    val id = hit.row.layer?.id
                    when {
                        id == null -> Unit
                        hit.locked -> current.layers.onLocked(id, false)
                        hit.row.layer.hidden -> current.layers.onHidden(id, false)
                        else -> current.layers.onMuted(id, false)
                    }
                }

                TrackHit.Nothing -> current.timeline.onSelect(null)
            }

            override fun seek(timeUs: Long) = current.timeline.onSeek(timeUs)

            override fun zoom(factor: Float) = current.timeline.onZoom(factor)

            override fun hold(clip: TrackClip, timeUs: Long, root: Offset) {
                haptics.hold()
                current.onHold(clip.id, timeUs, root)
            }

            override fun holdMoved(root: Offset) = current.onHoldMoved(root)

            override fun holdReleased() = current.onHoldEnded(false)

            override fun holdCancelled() = current.onHoldEnded(true)

            override fun carry(order: RowOrder) {
                haptics.hold()
                track.order = order
            }

            override fun carried(order: RowOrder, top: Float) {
                val before = model.orderRow(order)
                order.top = top.coerceIn(0f, model.rows.last().top)
                if (model.orderRow(order) !== before) haptics.tick()
            }

            override fun put(order: RowOrder, cancelled: Boolean) {
                val target = model.orderRow(order)
                track.order = null
                val layer = order.row.layer ?: return
                if (cancelled || target.number == order.row.number) return
                current.layers.onMove(layer.id, target.number - 1)
            }

            override fun grab(drag: TrackDrag) {
                haptics.tick()
                val beats = currentState.beats.values.flatten()
                targets = if (currentState.snap) {
                    Snapping.targets(model.project, track.playheadUs(), drag.clip.id, beats)
                } else {
                    emptyList()
                }
                track.drag = drag
            }

            override fun dragged(drag: TrackDrag, timeUs: Long, top: Float) {
                val near = track.duration(Feel.SNAP_DP)
                val length = drag.clip.clip.durationUs
                val snapped = if (drag.grab == Grab.Move) {
                    Snapping.snapMove(timeUs.coerceAtLeast(0), length, targets, near)
                } else {
                    Snapping.snap(timeUs, targets, near)
                }
                val allowed = when (drag.grab) {
                    Grab.TrimStart -> drag.clip.trimStart(snapped)
                    Grab.TrimEnd -> drag.clip.trimEnd(snapped)
                    Grab.Move -> snapped.coerceAtLeast(0)
                    Grab.Keyframe -> snapped.coerceIn(drag.clip.clip.startUs, drag.clip.clip.endUs)
                }
                val caught = when {
                    allowed in targets -> allowed
                    drag.grab == Grab.Move && allowed + length in targets -> allowed + length
                    else -> -1L
                }
                if (caught >= 0 && caught != drag.snapUs) haptics.tick()
                drag.snapUs = caught
                drag.timeUs = allowed
                drag.top = top
            }

            override fun dropped(drag: TrackDrag, cancelled: Boolean) {
                val row = model.dropRow(drag)
                track.drag = null
                if (cancelled ||
                    (drag.timeUs == drag.fromUs && row?.number == model.rows[drag.clip.row].number)
                ) {
                    return
                }
                val id = drag.clip.id
                val on = current.timeline
                when (drag.grab) {
                    Grab.TrimStart -> on.onTrim(id, Edge.Start, drag.timeUs)

                    Grab.TrimEnd -> on.onTrim(id, Edge.End, drag.timeUs)

                    Grab.Keyframe -> {
                        val start = drag.clip.clip.startUs
                        on.onMoveKeyframe(id, drag.fromUs - start, drag.timeUs - start)
                    }

                    Grab.Move -> on.onMove(
                        id,
                        drag.timeUs,
                        row?.layer?.let { LayerTarget.Existing(it.id) }
                            ?: LayerTarget.NewOnTop(randomId()),
                    )
                }
            }
        }
    }
    return remember(touch) { { touch } }
}
