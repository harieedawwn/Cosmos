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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.data.mine.Bar
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.feel.Feel
import tech.idct.clipra.core.designsystem.feel.rememberHaptics
import tech.idct.clipra.core.designsystem.petal.PetalMenu
import tech.idct.clipra.core.designsystem.petal.PetalMenuState
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.core.model.Format
import tech.idct.clipra.feature.editor.arrange.ArrangePanel
import tech.idct.clipra.feature.editor.find.FindPanel
import tech.idct.clipra.feature.editor.find.Names
import tech.idct.clipra.feature.editor.find.commands
import tech.idct.clipra.feature.editor.frame.EditorFrame
import tech.idct.clipra.feature.editor.frame.FrameLine
import tech.idct.clipra.feature.editor.mine.LocalMine
import tech.idct.clipra.feature.editor.mine.fingerTaps
import tech.idct.clipra.feature.editor.mine.holding
import tech.idct.clipra.feature.editor.panel.ClipPanel
import tech.idct.clipra.feature.editor.panel.EditorPanel
import tech.idct.clipra.feature.editor.panel.PanelActions
import tech.idct.clipra.feature.editor.tools.ToolContext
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
    names: Names = Names(),
    /** The look of a clip is being given to the ones tapped. */
    givingLook: Boolean = false,
) {
    val colors = ClipraTheme.colors
    val project = state.project ?: return
    val haptics = rememberHaptics()
    val petals = remember(haptics) { PetalMenuState(haptics.tick) }
    val line = remember { FrameLine() }
    var arranging by rememberSaveable { mutableStateOf<Bar?>(null) }
    var finding by rememberSaveable { mutableStateOf(false) }
    val effect = ClipraTheme.mode == CosmosMode.Effect
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("screen:Editor"),
    ) {
        EditorFrame(
            line = line,
            sideways = isSideways(),
            onShare = { hold, share ->
                callbacks.quick.onChange {
                    val others = it.shares - hold
                    it.copy(shares = if (share == null) others else others + (hold to share))
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                    ),
                ),
            header = {
                EditorHeader(project.durationUs > 0, callbacks, onFind = { finding = true })
            },
            preview = {
                PreviewArea(
                    project.format,
                    preview,
                    previewOverlay,
                    Modifier.quickHands(callbacks),
                )
            },
            transport = {
                // This panel has the playhead and play in its own strip.
                if (panel != EditorPanel.Motion || state.selectedClipId == null) {
                    Transport(state, playing, playheadUs, callbacks)
                }
            },
            bench = {
                val bar = arranging?.takeIf {
                    (it == Bar.Effect || it == Bar.EffectPetals) == effect
                }
                if (bar != null) {
                    ArrangePanel(bar, callbacks.quick.onChange, onClose = { arranging = null })
                } else {
                    Bench(
                        state,
                        playing,
                        playheadUs,
                        dpPerSecond,
                        callbacks,
                        pictures,
                        petals,
                        panel,
                        panelActions,
                        givingLook,
                        onArrange = { arranging = it },
                        Modifier.fillMaxSize(),
                    )
                }
            },
        )
        BackHandler(enabled = petals.isOpen, onBack = petals::close)
        PetalMenu(petals, Modifier.fillMaxSize())
        if (finding) {
            val context = ToolContext(project, state.selectedClipId, state.canPaste)
            FindPanel(
                commands(context, effect, names, callbacks) {
                    arranging = if (effect) Bar.Effect else Bar.Edit
                },
                callbacks.quick.onChange,
                onClose = { finding = false },
            )
        }
        Messages(
            state.message,
            callbacks.onDismissMessage,
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 80.dp),
        )
    }
}

/** A phone on its side: the tracks get the height, and the preview stands beside them. */
@Composable
private fun isSideways(): Boolean = LocalConfiguration.current.let {
    it.screenWidthDp >= 560 && it.screenHeightDp < 480
}

/** Resting on the preview shows it as it was shot; two fingers undo, three do it again. */
@Composable
private fun Modifier.quickHands(callbacks: EditorCallbacks): Modifier {
    if (!LocalMine.current.gestures) return this
    val haptics = rememberHaptics()
    return this
        .fingerTaps(callbacks) { fingers ->
            haptics.tick()
            if (fingers == 2) callbacks.onUndo() else callbacks.onRedo()
        }
        .holding(callbacks, Feel.HOLD_MS, onEnd = { callbacks.quick.onOriginal(false) }) {
            haptics.hold()
            callbacks.quick.onOriginal(true)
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
