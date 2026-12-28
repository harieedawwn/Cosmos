package tech.idct.clipra.core.designsystem.component

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.R
import tech.idct.clipra.core.designsystem.icon.ClipraIcons

/**
 * The diamond, which says what it keys ([name]) and is lit [on] a keyframe, between the ways to
 * the keyframe before and the one after (null where there is none).
 */
@Composable
fun KeyframeBar(
    name: String,
    on: Boolean,
    enabled: Boolean,
    onKeyframe: () -> Unit,
    onBefore: (() -> Unit)?,
    onAfter: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = ClipraTheme.colors
    val action = stringResource(
        if (on) R.string.designsystem_keyframe_delete else R.string.designsystem_keyframe_add,
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .testTag("keyframes"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Step(ClipraIcons.ChevronLeft, R.string.designsystem_keyframe_before, "before", onBefore)
        val tint = if (on) colors.onAccent else colors.textPrimary
        SmallAction(
            onClick = onKeyframe,
            label = stringResource(R.string.designsystem_keyframe_of, action, name),
            color = if (on) colors.accent else colors.surfaceRaised,
            drawn = 34.dp,
            enabled = enabled,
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
                    icon = if (on) ClipraIcons.Keyframe else ClipraIcons.KeyframeAdd,
                    contentDescription = null,
                    tint = tint,
                    size = 18.dp,
                )
                Text(
                    text = stringResource(R.string.designsystem_keyframe_named, name),
                    style = ClipraTheme.typography.chip,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Step(ClipraIcons.ChevronRight, R.string.designsystem_keyframe_after, "after", onAfter)
    }
}

@Composable
private fun Step(icon: Int, @StringRes label: Int, tag: String, onStep: (() -> Unit)?) {
    IconAction(
        icon = icon,
        contentDescription = stringResource(label),
        onClick = { onStep?.invoke() },
        enabled = onStep != null,
        modifier = Modifier.testTag("keyframe-$tag"),
    )
}
