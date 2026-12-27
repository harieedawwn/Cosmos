package tech.idct.clipra.feature.editor

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.data.mine.Bar
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.feel.Feel
import tech.idct.clipra.core.designsystem.petal.PetalMenuState
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.edit.KeyframeTarget
import tech.idct.clipra.feature.editor.keys.KeyframeRow
import tech.idct.clipra.feature.editor.mine.LocalMine
import tech.idct.clipra.feature.editor.mine.LookBar
import tech.idct.clipra.feature.editor.panel.ClipPanel
import tech.idct.clipra.feature.editor.panel.EditorPanel
import tech.idct.clipra.feature.editor.panel.PanelActions
import tech.idct.clipra.feature.editor.panel.PanelScene
import tech.idct.clipra.feature.editor.tools.ToolTray
import tech.idct.clipra.feature.editor.tools.addPetals
import tech.idct.clipra.feature.editor.tools.clipPetals
import tech.idct.clipra.feature.editor.tools.petalNames
import tech.idct.clipra.feature.editor.track.LayerRowActions
import tech.idct.clipra.feature.editor.track.PhoneTimeline
import tech.idct.clipra.feature.editor.track.QuickTouch
import tech.idct.clipra.feature.editor.track.TrackActions
import tech.idct.clipra.feature.editor.track.TrackLook
import tech.idct.clipra.feature.editor.track.TrackPictures
import tech.idct.clipra.feature.editor.track.secondsText
import tech.idct.clipra.feature.editor.voiceover.VoiceoverPanel

/**
 * What lies under the transport: the timeline, and under it the tools, the voiceover or a panel.
 * A panel rises out of the tools; one that needs the room takes the timeline's too.
 */
@Composable
internal fun Bench(
    state: EditorUiState,
    playing: Boolean,
    playheadUs: () -> Long,
    dpPerSecond: () -> Float,
    callbacks: EditorCallbacks,
    pictures: TrackPictures,
    petals: PetalMenuState,
    panel: EditorPanel?,
    panelActions: PanelActions,
    givingLook: Boolean,
    onArrange: (Bar) -> Unit,
    modifier: Modifier,
) {
    val project = state.project ?: return
    val clip = state.selectedClipId?.let { project.findClip(it)?.second }
    val open = clip?.let { panel?.let { OpenPanel(panel, clip) } }
    val actions = rememberTrackActions(state, playheadUs, callbacks, petals)
    Column(modifier = modifier) {
        if (open?.panel?.whole != true) {
            PhoneTimeline(
                state = state,
                playheadUs = playheadUs,
                dpPerSecond = dpPerSecond,
                actions = actions,
                pictures = pictures,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                look = if (ClipraTheme.mode == CosmosMode.Effect) {
                    TrackLook.Layers
                } else {
                    TrackLook.Tracks
                },
                adds = open == null,
            )
            // Everything the clip has, or only what the open panel changes.
            val keys = if (open == null) KeyframeTarget.All else open.panel.keys
            if (clip != null && keys != null && state.voiceover == null && !givingLook) {
                KeyframeRow(
                    clip,
                    keys,
                    playheadUs,
                    callbacks.onKeyframe,
                    callbacks.timeline.onSeek,
                )
            }
        }
        AnimatedContent(
            targetState = open,
            contentKey = { it?.panel },
            transitionSpec = {
                val rise = tween<IntOffset>(Feel.PANEL_MS)
                (fadeIn(tween(Feel.PANEL_MS)) + slideInVertically(rise) { it / 10 })
                    .togetherWith(fadeOut(tween(Feel.PANEL_MS / 2)))
                    // The timeline is laid out once for the panel, not in every frame of it.
                    .using(SizeTransform(clip = false) { _, _ -> snap() })
            },
            label = "bench",
        ) { shown ->
            val voiceover = state.voiceover
            when {
                shown != null -> ClipPanel(
                    shown.panel,
                    PanelScene(
                        state,
                        shown.clip,
                        playing,
                        playheadUs,
                        dpPerSecond,
                        pictures,
                        actions,
                    ),
                    panelActions,
                    if (shown.panel.whole) {
                        Modifier.fillMaxHeight()
                    } else {
                        Modifier.leavesTracks(
                            shown.panel,
                        )
                    },
                )

                voiceover != null -> Box(Modifier.navigationBarsPadding()) {
                    VoiceoverPanel(voiceover, callbacks.voiceover)
                }

                givingLook -> LookBar(callbacks.quick)

                else -> ToolTray(
                    project,
                    state.selectedClipId,
                    state.canPaste,
                    callbacks,
                    // As high whatever room there is, so moving the line composes nothing here.
                    Modifier.layout { measurable, constraints ->
                        val free = constraints.copy(maxHeight = Constraints.Infinity)
                        val tray = measurable.measure(free)
                        layout(tray.width, tray.height) { tray.place(0, 0) }
                    },
                    onArrange,
                )
            }
        }
    }
}

/** The timeline's ruler and main track stay in reach over a panel, whose pad gives way for them. */
private fun Modifier.leavesTracks(panel: EditorPanel) = layout { measurable, constraints ->
    // Colour has a row of buttons over its pad, so it leaves the ruler and the clips' upper edge.
    val tracks = if (panel == EditorPanel.Color) TRACKS_LOW else TRACKS_HIGH
    val high = if (constraints.hasBoundedHeight) {
        (constraints.maxHeight - tracks.dp.roundToPx())
            .coerceIn(minOf(PANEL_LOW.dp.roundToPx(), constraints.maxHeight), constraints.maxHeight)
    } else {
        constraints.maxHeight
    }
    val placed = measurable.measure(constraints.copy(minHeight = 0, maxHeight = high))
    layout(placed.width, placed.height) { placed.place(0, 0) }
}

private const val TRACKS_HIGH = 84
private const val TRACKS_LOW = 56
private const val PANEL_LOW = 200

private data class OpenPanel(val panel: EditorPanel, val clip: Clip)

@Composable
private fun rememberTrackActions(
    state: EditorUiState,
    playheadUs: () -> Long,
    callbacks: EditorCallbacks,
    petals: PetalMenuState,
): TrackActions {
    val current by rememberUpdatedState(state)
    val names = petalNames()
    val seconds = stringResource(R.string.editor_seconds_long)
    val add = stringResource(R.string.editor_add)
    val effect = ClipraTheme.mode == CosmosMode.Effect
    val mine by rememberUpdatedState(LocalMine.current)
    val quick = rememberQuickTouch(callbacks)
    return remember(callbacks, petals, names, seconds, add, effect, quick) {
        TrackActions(
            timeline = callbacks.timeline,
            onHold = hold@{ clipId, timeUs, root ->
                if (current.voiceover != null) return@hold
                val held = current.project ?: return@hold
                val clip = held.findClip(clipId)?.second ?: return@hold
                if (clipId != current.selectedClipId) callbacks.timeline.onSelect(clipId)
                petals.open(
                    at = petals.fromRoot(root),
                    heart = seconds.format(secondsText(clip.durationUs)),
                    petals = clipPetals(
                        held,
                        clip,
                        timeUs,
                        playheadUs(),
                        names,
                        callbacks,
                        effect,
                        mine,
                        current.canPaste,
                    ),
                )
            },
            onHoldMoved = { petals.slide(petals.fromRoot(it)) },
            onHoldEnded = { cancelled -> if (cancelled) petals.cancel() else petals.release() },
            onKeyframe = { clipId, timeUs ->
                callbacks.timeline.onSelect(clipId)
                callbacks.timeline.onSeek(timeUs)
                callbacks.onEffect()
            },
            layers = LayerRowActions(
                onMove = callbacks.onMoveLayer,
                onHidden = callbacks.onHideLayer,
                onMuted = callbacks.onMuteLayer,
                onLocked = callbacks.onLockLayer,
            ),
            onAdd = { root ->
                if (effect) {
                    petals.open(petals.fromRoot(root), add, addPetals(names, callbacks))
                } else {
                    callbacks.timeline.onAddMedia()
                }
            },
            quick = quick,
        )
    }
}

@Composable
private fun rememberQuickTouch(callbacks: EditorCallbacks): QuickTouch? {
    val mine = LocalMine.current
    return remember(callbacks, mine.gestures, mine.jumpToCut) {
        if (!mine.gestures) return@remember null
        QuickTouch(
            onClip = callbacks.quick.onLastPanel,
            onBeside = callbacks.quick.onJump.takeIf { mine.jumpToCut },
            onFingers = { if (it == 2) callbacks.onUndo() else callbacks.onRedo() },
        )
    }
}
