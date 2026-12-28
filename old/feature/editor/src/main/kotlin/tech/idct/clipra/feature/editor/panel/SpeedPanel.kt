package tech.idct.clipra.feature.editor.panel

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.pad.PadAxis
import tech.idct.clipra.core.designsystem.pad.PrecisionPad
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.Speed
import tech.idct.clipra.feature.editor.R
import java.util.Locale

/** How fast a clip plays, 0.1 to 4 times, forwards or backwards; the curves are a tap away. */
@Composable
internal fun SpeedPanel(clip: Clip, actions: PanelActions, modifier: Modifier) {
    val speed = clip.speed
    PanelTabs(
        tabs = listOf(
            PanelTab(
                "constant",
                stringResource(R.string.editor_speed_constant),
                selected = speed.ramp == null,
            ) { if (speed.ramp != null) actions.onSpeed(clip.id, Speed(reverse = speed.reverse)) },
            PanelTab(
                "curve",
                stringResource(R.string.editor_panel_curve),
                selected = speed.ramp != null,
                onClick = actions.onCurve,
            ),
            PanelTab("reverse", stringResource(R.string.editor_speed_reverse), speed.reverse) {
                actions.onSpeed(clip.id, speed.copy(reverse = !speed.reverse))
            },
        ),
        onClose = actions.onClose,
    )
    val axis = remember {
        PadAxis(MIN..MAX, 1f, unit = 0.01f, snaps = listOf(0.5f, 1f, 2f, 3f, 4f))
    }
    val label = stringResource(R.string.editor_tool_speed)
    val times = stringResource(R.string.editor_speed_value)
    PrecisionPad(
        label = label,
        value = speed.rate.toFloat().coerceIn(MIN, MAX),
        axis = axis,
        text = { times.format(String.format(Locale.getDefault(), "%.2f", it)) },
        // A constant speed takes the place of a ramp.
        onCommit = {
            val rate = Math.round(it * 100) / 100.0
            actions.onSpeed(clip.id, Speed(rate = rate, reverse = speed.reverse))
        },
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
    )
}

private const val MIN = 0.1f
private const val MAX = 4f
