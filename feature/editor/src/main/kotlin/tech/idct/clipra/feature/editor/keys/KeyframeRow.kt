package tech.idct.clipra.feature.editor.keys

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.ClipraIcon
import tech.idct.clipra.core.designsystem.component.IconAction
import tech.idct.clipra.core.designsystem.component.SmallAction
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.Keyframes
import tech.idct.clipra.core.model.edit.KeyframeTarget
import tech.idct.clipra.core.model.keyframeTimes
import tech.idct.clipra.feature.editor.R
import kotlin.math.abs

/**
 * The keyframes of what is being changed: the diamond, which says what it keys and is lit on a
 * keyframe, between the ways to the one before and the one after. It lies right over the tools or
 * the open panel, so it is in the same place whatever is open.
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
    val colors = ClipraTheme.colors
    val times = remember(clip, target) { clip.keyframeTimes(target) }
    // Read as the playhead moves; what is drawn changes only when the place among them does.
    val place by remember(clip, times) {
        derivedStateOf { KeyframePlace.of(times, playheadUs() - clip.startUs, clip.durationUs) }
    }
    val action = stringResource(
        if (place.on) R.string.editor_keyframe_delete else R.string.editor_keyframe,
    )
    val name = stringResource(target.label)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.timelineBackground)
            .height(44.dp)
            .testTag("keyframes"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Step(ClipraIcons.ChevronLeft, R.string.editor_keyframe_before, place.before, "before") {
            onSeek(clip.startUs + it)
        }
        val tint = if (place.on) colors.onAccent else colors.textPrimary
        SmallAction(
            onClick = { onKeyframe(target) },
            label = stringResource(R.string.editor_keyframe_of, action, name),
            color = if (place.on) colors.accent else colors.surfaceRaised,
            drawn = 34.dp,
            enabled = place.inside,
            modifier = Modifier
                .weight(1f, fill = false)
                .testTag("keyframe"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                ClipraIcon(
                    icon = if (place.on) ClipraIcons.Keyframe else ClipraIcons.KeyframeAdd,
                    contentDescription = null,
                    tint = tint,
                    size = 18.dp,
                )
                Text(
                    text = stringResource(R.string.editor_keyframe_named, name),
                    style = ClipraTheme.typography.chip,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Step(ClipraIcons.ChevronRight, R.string.editor_keyframe_after, place.after, "after") {
            onSeek(clip.startUs + it)
        }
    }
}

@Composable
private fun Step(
    icon: Int,
    @StringRes label: Int,
    toUs: Long?,
    tag: String,
    onStep: (Long) -> Unit,
) {
    IconAction(
        icon = icon,
        contentDescription = stringResource(label),
        onClick = { toUs?.let(onStep) },
        enabled = toUs != null,
        modifier = Modifier.testTag("keyframe-$tag"),
    )
}

/** Where a time lies among the keyframes, all in clip time. */
internal data class KeyframePlace(
    val on: Boolean,
    val before: Long?,
    val after: Long?,
    /** Whether the time is in the clip at all. */
    val inside: Boolean,
) {
    companion object {
        fun of(times: List<Long>, timeUs: Long, durationUs: Long) = KeyframePlace(
            on = times.any { abs(it - timeUs) <= Keyframes.SNAP_US },
            before = times.lastOrNull { it < timeUs - Keyframes.SNAP_US },
            after = times.firstOrNull { it > timeUs + Keyframes.SNAP_US },
            inside = timeUs in 0..durationUs,
        )
    }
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
