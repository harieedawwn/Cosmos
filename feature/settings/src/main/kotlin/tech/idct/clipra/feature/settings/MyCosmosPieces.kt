package tech.idct.clipra.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.ClipraChip
import tech.idct.clipra.core.designsystem.component.ClipraIcon
import tech.idct.clipra.core.designsystem.component.ClipraSwitch
import tech.idct.clipra.core.designsystem.component.Segment
import tech.idct.clipra.core.designsystem.component.SegmentedControl
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.designsystem.theme.Accents
import tech.idct.clipra.core.designsystem.theme.CosmosMode

/** One of a few, all in view on one bar. */
@Composable
internal fun <T> Choice(
    title: Int,
    options: List<T>,
    chosen: T,
    label: @Composable (T) -> String,
    tag: String,
    onChoose: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Label(title)
        SegmentedControl(
            segments = options.map { Segment(label = label(it)) },
            selectedIndex = options.indexOf(chosen),
            onSelect = { onChoose(options[it]) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("mine-$tag"),
        )
    }
}

/** One of more than a bar has room for. */
@Composable
internal fun <T> Pick(
    title: Int,
    options: List<T>,
    chosen: T,
    label: @Composable (T) -> String,
    tag: String,
    onChoose: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Label(title)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .selectableGroup()
                .testTag("mine-$tag"),
        ) {
            options.forEach { option ->
                ClipraChip(label(option), option == chosen, { onChoose(option) })
            }
        }
    }
}

@Composable
internal fun Switched(
    title: Int,
    on: Boolean,
    tag: String,
    note: Int? = null,
    onChange: (Boolean) -> Unit,
) {
    val colors = ClipraTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(ClipraTheme.shapes.card)
            .background(colors.surface)
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("mine-$tag"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(title),
                style = ClipraTheme.typography.bodyStrong,
                color = colors.textPrimary,
            )
            if (note != null) {
                Text(
                    stringResource(note),
                    style = ClipraTheme.typography.caption,
                    color = colors.textSecondary,
                )
            }
        }
        ClipraSwitch(checked = on, onCheckedChange = null)
    }
}

/** The colours a mode can have. */
@Composable
internal fun AccentRow(title: Int, mode: CosmosMode, chosen: String, onChoose: (String) -> Unit) {
    val now = Accents.find(mode, chosen)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Label(title)
        Row(
            Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Accents.of(mode).forEach { accent ->
                val name = stringResource(accent.label)
                val selected = accent === now
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .selectable(selected, role = Role.RadioButton) { onChoose(accent.id) }
                        .semantics { contentDescription = name }
                        .testTag("accent:${accent.id}"),
                    contentAlignment = Alignment.Center,
                ) {
                    val ring = if (selected) {
                        Modifier.border(2.dp, ClipraTheme.colors.textPrimary, CircleShape)
                    } else {
                        Modifier
                    }
                    Box(
                        Modifier
                            .size(38.dp)
                            .then(ring)
                            .padding(4.dp)
                            .background(accent.color, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            ClipraIcon(ClipraIcons.Check, null, tint = accent.on, size = 18.dp)
                        }
                    }
                }
            }
        }
    }
}
