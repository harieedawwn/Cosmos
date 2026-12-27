package tech.idct.clipra.feature.editor

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.ClipraIcon
import tech.idct.clipra.core.designsystem.component.IconAction
import tech.idct.clipra.core.designsystem.component.ModeSwitch
import tech.idct.clipra.core.designsystem.component.SmallAction
import tech.idct.clipra.core.designsystem.feel.pressScale
import tech.idct.clipra.core.designsystem.feel.rememberHaptics
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.core.engine.preview.PreviewTuning
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.Keyframes
import tech.idct.clipra.core.model.keyframeTimes
import tech.idct.clipra.feature.editor.layers.isVisual
import tech.idct.clipra.feature.editor.mine.LocalMine
import tech.idct.clipra.feature.editor.mine.holding
import tech.idct.clipra.feature.editor.track.DrawnTimeAndTotal
import tech.idct.clipra.feature.editor.track.clockTenths
import tech.idct.clipra.feature.editor.track.clockTime
import kotlin.math.abs

/** Back, the two modes, and Export. */
@Composable
internal fun EditorHeader(
    canExport: Boolean,
    callbacks: EditorCallbacks,
    onFind: (() -> Unit)? = null,
) {
    val tight = tightHeader()
    ModeHeader(
        mode = ClipraTheme.mode,
        onMode = callbacks.onMode,
        onBack = callbacks.onClose,
        backLabel = stringResource(R.string.editor_close),
        backTag = "close",
        tight = tight,
    ) {
        if (onFind != null) {
            IconAction(
                icon = ClipraIcons.Search,
                contentDescription = stringResource(R.string.editor_find),
                onClick = onFind,
                modifier = Modifier.testTag("find-open"),
            )
        }
        PillButton(
            text = stringResource(R.string.editor_export),
            onClick = callbacks.onExport,
            enabled = canExport,
            tight = tight,
            modifier = Modifier.testTag("export"),
        )
    }
}

/** Where larger letters leave the header no room to spare, its buttons are drawn narrower. */
@Composable
private fun tightHeader(): Boolean =
    LocalConfiguration.current.screenWidthDp < 170 + 170 * LocalDensity.current.fontScale

/** The bar both modes share: back at the left, the switch in the middle, [end] at the right. */
@Composable
internal fun ModeHeader(
    mode: CosmosMode,
    onMode: (CosmosMode) -> Unit,
    onBack: () -> Unit,
    backLabel: String,
    backTag: String,
    tight: Boolean = false,
    end: @Composable () -> Unit,
) {
    Layout(
        contents = listOf(
            {
                IconAction(
                    icon = ClipraIcons.ChevronLeft,
                    contentDescription = backLabel,
                    onClick = onBack,
                    modifier = Modifier.testTag(backTag),
                )
            },
            { ModeSwitch(mode, onMode, tight = tight) },
            { Row(verticalAlignment = Alignment.CenterVertically) { end() } },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (tight) 0.dp else 6.dp, end = if (tight) 6.dp else 12.dp)
            .testTag("header"),
    ) { (backs, switches, ends), constraints ->
        val free = constraints.copy(minWidth = 0, minHeight = 0)
        val back = backs.single().measure(free)
        val right = ends.single().measure(free)
        val room = (constraints.maxWidth - back.width - right.width).coerceAtLeast(0)
        val switch = switches.single().measure(free.copy(maxWidth = room))
        val height = maxOf(48.dp.roundToPx(), back.height, right.height, switch.height)
        layout(constraints.maxWidth, height) {
            back.placeRelative(0, (height - back.height) / 2)
            // In the middle of the screen, or as near to it as the buttons leave room.
            val middle = (constraints.maxWidth - switch.width) / 2
            val x = minOf(middle, constraints.maxWidth - right.width - switch.width)
            switch.placeRelative(maxOf(x, back.width), (height - switch.height) / 2)
            right.placeRelative(constraints.maxWidth - right.width, (height - right.height) / 2)
        }
    }
}

/** A light pill on the bench: the one thing that leads out of it. */
@Composable
internal fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tight: Boolean = false,
) {
    val colors = ClipraTheme.colors
    SmallAction(
        onClick = onClick,
        color = colors.textPrimary,
        drawn = 34.dp,
        enabled = enabled,
        modifier = modifier,
    ) {
        Text(
            text = text,
            style = ClipraTheme.typography.chip,
            color = colors.background,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = if (tight) 10.dp else 14.dp),
        )
    }
}

/** The time, play, and undo and redo. */
@Composable
internal fun Transport(
    state: EditorUiState,
    playing: Boolean,
    playheadUs: () -> Long,
    callbacks: EditorCallbacks,
) {
    val colors = ClipraTheme.colors
    val mine = LocalMine.current
    val haptics = rememberHaptics()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 8.dp)
            .testTag("transport"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Composes ten times a second at most, however fast the playhead moves.
        PlayheadTime(
            playheadUs,
            state.project?.durationUs ?: 0,
            Modifier
                .weight(1f)
                .padding(start = 10.dp),
        )
        SmallAction(
            onClick = callbacks.onPlayPause,
            label = stringResource(if (playing) R.string.editor_pause else R.string.editor_play),
            color = colors.surfaceRaised,
            drawn = 40.dp,
            modifier = Modifier
                .then(
                    if (mine.gestures && mine.holdToLoop && state.selectedClipId != null) {
                        Modifier.holding(Unit) {
                            haptics.hold()
                            callbacks.quick.onLoop()
                        }
                    } else {
                        Modifier
                    },
                )
                .testTag("play"),
        ) {
            ClipraIcon(
                icon = if (playing) ClipraIcons.Pause else ClipraIcons.Play,
                contentDescription = null,
                tint = colors.textPrimary,
                size = 22.dp,
            )
        }
        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
            state.selectedClipId?.let { state.project?.findClip(it)?.second }
                ?.takeIf { it.isVisual() }
                ?.let { KeyframeButton(it, playheadUs, callbacks.onKeyframe) }
            IconAction(
                icon = ClipraIcons.Undo,
                contentDescription = stringResource(R.string.editor_undo),
                onClick = callbacks.onUndo,
                enabled = state.canUndo,
                modifier = Modifier.testTag("undo"),
            )
            IconAction(
                icon = ClipraIcons.Redo,
                contentDescription = stringResource(R.string.editor_redo),
                onClick = callbacks.onRedo,
                enabled = state.canRedo,
                modifier = Modifier.testTag("redo"),
            )
        }
    }
}

@Composable
private fun PlayheadTime(playheadUs: () -> Long, durationUs: Long, modifier: Modifier) {
    if (PreviewTuning.isOn(PreviewTuning.Switch.Clock)) {
        return DrawnTimeAndTotal(playheadUs, durationUs, modifier)
    }
    val time by remember(playheadUs) { derivedStateOf { clockTenths(playheadUs()) } }
    val strong = ClipraTheme.typography.button.fontWeight
    TimeAndTotal(time, "/ " + clockTime(durationUs), modifier, strong)
}

/** A keyframe on the clip at the playhead (#21); lit when one is there. */
@Composable
private fun KeyframeButton(clip: Clip, playheadUs: () -> Long, onKeyframe: () -> Unit) {
    val colors = ClipraTheme.colors
    val keyed by remember(clip, playheadUs) {
        derivedStateOf {
            val time = playheadUs() - clip.startUs
            clip.keyframeTimes.any { abs(it - time) <= Keyframes.SNAP_US }
        }
    }
    val over by remember(clip, playheadUs) {
        derivedStateOf { playheadUs() - clip.startUs in 0..clip.durationUs }
    }
    IconAction(
        icon = ClipraIcons.Keyframe,
        contentDescription = stringResource(
            if (keyed) R.string.editor_keyframe_delete else R.string.editor_keyframe,
        ),
        onClick = onKeyframe,
        enabled = over,
        tint = if (keyed) colors.accent else colors.textPrimary,
        modifier = Modifier.testTag("keyframe"),
    )
}
