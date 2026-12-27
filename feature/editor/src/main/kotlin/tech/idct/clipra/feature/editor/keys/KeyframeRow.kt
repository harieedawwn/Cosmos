package tech.idct.clipra.feature.editor.keys

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.KeyframeBar
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.KeyframePlace
import tech.idct.clipra.core.model.edit.KeyframeTarget
import tech.idct.clipra.core.model.keyframeTimes
import tech.idct.clipra.feature.editor.R

/**
 * The keyframes of what is being changed. It lies right over the tools or the open panel, so it
 * is in the same place whatever is open.
 */
@Composable
internal fun KeyframeRow(
    clip: Clip,
    target: KeyframeTarget,
    playheadUs: () -> Long,
    onKeyframe: (KeyframeTarget) -> Unit,
    onSeek: (timeUs: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val times = remember(clip, target) { clip.keyframeTimes(target) }
    // Read as the playhead moves; what is drawn changes only when the place among them does.
    val place by remember(clip, times) {
        derivedStateOf { KeyframePlace.of(times, playheadUs() - clip.startUs, clip.durationUs) }
    }
    KeyframeBar(
        name = stringResource(target.label),
        on = place.on,
        enabled = place.inside,
        onKeyframe = { onKeyframe(target) },
        onBefore = place.before?.let { { onSeek(clip.startUs + it) } },
        onAfter = place.after?.let { { onSeek(clip.startUs + it) } },
        modifier = modifier.background(ClipraTheme.colors.timelineBackground),
    )
}

/** What the diamond says it keys. */
@get:StringRes
internal val KeyframeTarget.label: Int
    get() = when (this) {
        KeyframeTarget.All -> R.string.editor_keyframe_all
        KeyframeTarget.Transform -> R.string.editor_panel_position
        KeyframeTarget.Opacity -> R.string.editor_panel_opacity
        KeyframeTarget.Color -> R.string.editor_tool_color
        KeyframeTarget.Volume -> R.string.editor_tool_volume
        KeyframeTarget.Mask -> R.string.editor_tool_mask
    }
