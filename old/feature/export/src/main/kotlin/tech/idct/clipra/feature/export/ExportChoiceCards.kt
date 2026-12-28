package tech.idct.clipra.feature.export

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.ClipraIcon
import tech.idct.clipra.core.designsystem.component.TextAction
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.export.ExportSettings
import kotlin.math.roundToInt

/** Which of the two choices the settings are, and whether one's own settings are open. */
internal class ExportPick(
    val chosen: ExportChoice?,
    val own: Boolean,
    val setOwn: (Boolean) -> Unit,
)

@Composable
internal fun rememberExportPick(
    project: Project,
    settings: ExportSettings,
    support: EncoderSupport,
): ExportPick {
    var opened by rememberSaveable { mutableStateOf(false) }
    val chosen = chosen(project, settings, support)
    // Settings that are neither choice show themselves, and stay when a change makes them one:
    // nothing folds away under the finger.
    LaunchedEffect(chosen == null) { if (chosen == null) opened = true }
    return ExportPick(chosen, own = opened || chosen == null) { opened = it }
}

/** The two choices, next to each other when [beside], then the settings of one's own behind a line of text. */
@Composable
internal fun ColumnScope.ExportChoices(
    project: Project,
    settings: ExportSettings,
    support: EncoderSupport,
    pick: ExportPick,
    seconds: (ExportSettings) -> Int?,
    onChange: (ExportSettings) -> Unit,
    beside: Boolean = false,
) {
    val choices: @Composable (Modifier) -> Unit = { room ->
        ExportChoice.entries.forEach { choice ->
            val offered = choice.settings(project, settings, support)
            ChoiceRow(
                title = stringResource(
                    when (choice) {
                        ExportChoice.Light -> R.string.export_choice_light
                        ExportChoice.Sharpest -> R.string.export_choice_sharpest
                    },
                ),
                detail = stringResource(
                    R.string.export_choice_detail,
                    offered.resolution.exportLabel(),
                    offered.frameRate.fps,
                ),
                cost = cost(offered.estimatedMegabytes(project.durationUs), seconds(offered)),
                selected = choice == pick.chosen,
                onClick = {
                    pick.setOwn(false)
                    onChange(offered)
                },
                modifier = room.testTag("choice:${choice.name}"),
            )
        }
    }
    if (beside) {
        Row(
            modifier = Modifier.height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) { choices(Modifier.weight(1f).fillMaxHeight()) }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { choices(Modifier) }
    }
    TextAction(
        text = stringResource(R.string.export_own_settings),
        onClick = { pick.setOwn(!pick.own) },
        modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .testTag("own-settings"),
    )
}

@Composable
private fun ChoiceRow(
    title: String,
    detail: String,
    cost: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ClipraTheme.colors
    val type = ClipraTheme.typography
    val ink = if (selected) colors.onAccent else colors.textPrimary
    val soft = if (selected) colors.onAccentMuted else colors.textSecondary
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(ClipraTheme.shapes.card)
            .background(if (selected) colors.chosen else colors.surfaceRaised)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = type.primaryButton, color = ink)
            Text(text = detail, style = type.label, color = soft)
            Text(text = cost, style = type.label, color = soft)
        }
        // The room is always kept, so the words don't move when the choice does.
        Box(Modifier.padding(start = 12.dp).size(22.dp)) {
            if (selected) ClipraIcon(ClipraIcons.Check, contentDescription = null, tint = ink)
        }
    }
}

/** "36", or "3.4" for a small file. */
private fun megabytes(value: Double): String =
    if (value >= 10) value.roundToInt().toString() else "%.1f".format(value)

/** The file's size and, once this phone has shown it, how long the export takes. */
@Composable
private fun cost(size: Double, seconds: Int?): String = when {
    seconds == null -> stringResource(R.string.export_size, megabytes(size))

    seconds < MINUTE ->
        stringResource(R.string.export_size_seconds, megabytes(size), seconds)

    else -> stringResource(
        R.string.export_size_minutes,
        megabytes(size),
        (seconds / MINUTE.toFloat()).roundToInt(),
    )
}

private const val MINUTE = 60
