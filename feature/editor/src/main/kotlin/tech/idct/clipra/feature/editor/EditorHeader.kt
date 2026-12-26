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
import tech.idct.clipra.core.designsystem.feel.pressScale
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.Keyframes
import tech.idct.clipra.core.model.keyframeTimes
import tech.idct.clipra.feature.editor.layers.isVisual
import tech.idct.clipra.feature.editor.track.clockTenths
import tech.idct.clipra.feature.editor.track.clockTime
import kotlin.math.abs

/** Back, the two modes, and Export. */
@Composable
internal fun EditorHeader(canExport: Boolean, callbacks: EditorCallbacks) {
    ModeHeader(
        mode = CosmosMode.Edit,
        onMode = { callbacks.onEffect() },
        onBack = callbacks.onClose,
        backLabel = stringResource(R.string.editor_close),
        backTag = "close",
    ) {
        PillButton(
            text = stringResource(R.string.editor_export),
            onClick = callbacks.onExport,
            enabled = canExport,
            modifier = Modifier.testTag("export"),
        )
    }
}

/** The bar both modes share: back at the left, the switch in the middle, [end] at the right. */
@Composable
internal fun ModeHeader(
    mode: CosmosMode,
    onMode: (CosmosMode) -> Unit,
    onBack: () -> Unit,
    backLabel: String,
    backTag: String,
    end: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .padding(start = 6.dp, end = 12.dp)
            .testTag("header"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) {
            IconAction(
                icon = ClipraIcons.ChevronLeft,
                contentDescription = backLabel,
                onClick = onBack,
                modifier = Modifier.testTag(backTag),
            )
        }
        ModeSwitch(mode, onMode)
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { end() }
    }
}

/** A light pill on the bench: the one thing that leads out of it. */
@Composable
internal fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = ClipraTheme.colors
    val source = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = source,
        shape = CircleShape,
        color = colors.textPrimary,
        contentColor = colors.background,
        modifier = modifier
            .pressScale(source)
            .alpha(if (enabled) 1f else 0.4f)
            .semantics { role = Role.Button },
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = 44.dp)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = ClipraTheme.typography.button,
                maxLines = 1,
                softWrap = false,
            )
        }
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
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
        val source = remember { MutableInteractionSource() }
        Surface(
            onClick = callbacks.onPlayPause,
            interactionSource = source,
            modifier = Modifier
                .size(48.dp)
                .pressScale(source)
                .semantics { role = Role.Button }
                .testTag("play"),
            shape = CircleShape,
            color = colors.surfaceRaised,
            contentColor = colors.textPrimary,
        ) {
            Box(contentAlignment = Alignment.Center) {
                ClipraIcon(
                    icon = if (playing) ClipraIcons.Pause else ClipraIcons.Play,
                    contentDescription = stringResource(
                        if (playing) R.string.editor_pause else R.string.editor_play,
                    ),
                )
            }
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
