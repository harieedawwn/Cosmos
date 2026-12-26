package tech.idct.clipra.feature.editor

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.feel.Feel
import tech.idct.clipra.core.designsystem.feel.rememberHaptics
import tech.idct.clipra.core.designsystem.petal.PetalMenu
import tech.idct.clipra.core.designsystem.petal.PetalMenuState
import tech.idct.clipra.core.model.Format
import tech.idct.clipra.feature.editor.panel.ClipPanel
import tech.idct.clipra.feature.editor.panel.EditorPanel
import tech.idct.clipra.feature.editor.panel.PanelActions
import tech.idct.clipra.feature.editor.tools.ToolTray
import tech.idct.clipra.feature.editor.tools.clipPetals
import tech.idct.clipra.feature.editor.tools.petalNames
import tech.idct.clipra.feature.editor.track.PhoneTimeline
import tech.idct.clipra.feature.editor.track.TrackActions
import tech.idct.clipra.feature.editor.track.TrackPictures
import tech.idct.clipra.feature.editor.track.secondsText
import tech.idct.clipra.feature.editor.voiceover.VoiceoverPanel

/** The header's word on the proxies (#217): ready, or still being made. */
@Composable
internal fun proxyState(making: Boolean): String =
    stringResource(if (making) R.string.editor_proxies_making else R.string.editor_proxies)

/**
 * The phone's editor (docs/ref/ui-1): the header with the two modes, the preview, the transport,
 * the timeline, and the tools on dark silk. Holding a clip opens its petals; a panel takes the
 * place of the timeline and the tools, and the preview never moves.
 *
 * [playheadUs] and [dpPerSecond] are read where they are drawn, not here, so scrubbing, playing
 * and zooming don't compose the screen again when [state] is kept free of them.
 */
@Composable
fun EditorScreen(
    state: EditorUiState,
    playing: Boolean,
    callbacks: EditorCallbacks,
    preview: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    previewOverlay: @Composable () -> Unit = {},
    playheadUs: () -> Long = { state.playheadUs },
    dpPerSecond: () -> Float = { state.dpPerSecond },
    pictures: TrackPictures = remember { TrackPictures(null, null) },
    panel: EditorPanel? = null,
    panelActions: PanelActions = PanelActions(onClose = {}),
) {
    val colors = ClipraTheme.colors
    val project = state.project ?: return
    val haptics = rememberHaptics()
    val petals = remember(haptics) { PetalMenuState(haptics.tick) }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("screen:Editor"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                    ),
                ),
        ) {
            EditorHeader(canExport = project.durationUs > 0, callbacks = callbacks)
            PreviewArea(project.format, preview, previewOverlay, Modifier.weight(PREVIEW_SHARE))
            Transport(state, playing, playheadUs, callbacks)
            val clip = state.selectedClipId?.let { project.findClip(it)?.second }
            AnimatedContent(
                targetState = panel.takeIf { clip != null },
                modifier = Modifier.weight(BENCH_SHARE),
                transitionSpec = {
                    val rise = tween<IntOffset>(Feel.PANEL_MS)
                    (fadeIn(tween(Feel.PANEL_MS)) + slideInVertically(rise) { it / 10 })
                        .togetherWith(
                            fadeOut(tween(Feel.PANEL_MS / 2)) + slideOutVertically(rise) {
                                it / 10
                            },
                        )
                },
                label = "bench",
            ) { open ->
                if (open != null) {
                    if (clip != null) {
                        ClipPanel(open, clip, panelActions, Modifier.fillMaxSize())
                    }
                } else {
                    Bench(state, playheadUs, dpPerSecond, callbacks, pictures, petals)
                }
            }
        }
        Messages(
            state.message,
            callbacks.onDismissMessage,
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 112.dp),
        )
        BackHandler(enabled = petals.isOpen, onBack = petals::close)
        PetalMenu(petals, Modifier.fillMaxSize())
    }
}

/** The preview's part of the height the header and the transport leave, and the rest's. */
private const val PREVIEW_SHARE = 0.48f
private const val BENCH_SHARE = 0.52f

/** The timeline and, under it, the tools or the voiceover. */
@Composable
private fun Bench(
    state: EditorUiState,
    playheadUs: () -> Long,
    dpPerSecond: () -> Float,
    callbacks: EditorCallbacks,
    pictures: TrackPictures,
    petals: PetalMenuState,
) {
    val project = state.project ?: return
    val current by rememberUpdatedState(state)
    val names = petalNames()
    val seconds = stringResource(R.string.editor_seconds_long)
    val actions = remember(callbacks, petals, names, seconds) {
        TrackActions(
            timeline = callbacks.timeline,
            onHold = hold@{ clipId, timeUs, root ->
                if (current.voiceover != null) return@hold
                val held = current.project ?: return@hold
                val clip = held.findClip(clipId)?.second ?: return@hold
                if (clipId != current.selectedClipId) callbacks.timeline.onSelect(clipId)
                petals.open(
                    at = petals.fromRoot(root),
                    heart = seconds.format(
                        secondsText(clip.durationUs),
                    ),
                    petals = clipPetals(held, clip, timeUs, playheadUs(), names, callbacks),
                )
            },
            onHoldMoved = { petals.slide(petals.fromRoot(it)) },
            onHoldEnded = { cancelled -> if (cancelled) petals.cancel() else petals.release() },
            onKeyframe = { clipId, timeUs ->
                callbacks.timeline.onSelect(clipId)
                callbacks.timeline.onSeek(timeUs)
                callbacks.onEffect()
            },
        )
    }
    Column(modifier = Modifier.fillMaxSize()) {
        PhoneTimeline(
            state = state,
            playheadUs = playheadUs,
            dpPerSecond = dpPerSecond,
            actions = actions,
            pictures = pictures,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        )
        val voiceover = state.voiceover
        if (voiceover != null) {
            Box(Modifier.navigationBarsPadding()) {
                VoiceoverPanel(voiceover, callbacks.voiceover)
            }
        } else {
            ToolTray(project, state.selectedClipId, state.canPaste, callbacks)
        }
    }
}

/** What went wrong, or what to do next, for a moment over the timeline. */
@Composable
private fun Messages(message: EditorMessage?, onDismiss: () -> Unit, modifier: Modifier) {
    val snackbar = remember { SnackbarHostState() }
    val text = message?.let { stringResource(it.textRes()) }
    LaunchedEffect(text) {
        if (text != null) {
            snackbar.showSnackbar(text)
            onDismiss()
        }
    }
    SnackbarHost(snackbar, modifier = modifier)
}

/**
 * The preview at the project's ratio. [overlay] covers the whole area, since a moved clip's
 * handles can sit beyond the frame, and is clipped to it.
 */
@Composable
private fun PreviewArea(
    format: Format,
    content: @Composable () -> Unit,
    overlay: @Composable () -> Unit,
    modifier: Modifier,
) {
    val ratio = format.ratio.width.toFloat() / format.ratio.height
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clipToBounds(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .aspectRatio(ratio, matchHeightConstraintsFirst = true)
                .background(ClipraTheme.colors.ad.background)
                .roundedOver(ClipraTheme.colors.background)
                .testTag("preview"),
        ) {
            content()
        }
        overlay()
    }
}

/**
 * Covers the picture's corners with [color]. Clipping the player's surface would cost a layer in
 * every frame, or do nothing.
 */
private fun Modifier.roundedOver(color: Color): Modifier = drawWithCache {
    val whole = Rect(Offset.Zero, size)
    val corners = Path().apply {
        fillType = PathFillType.EvenOdd
        addRect(whole)
        addRoundRect(RoundRect(whole, CornerRadius(5.dp.toPx())))
    }
    onDrawWithContent {
        drawContent()
        drawPath(corners, color)
    }
}
