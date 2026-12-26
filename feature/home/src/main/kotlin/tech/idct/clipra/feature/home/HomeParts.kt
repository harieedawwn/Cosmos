package tech.idct.clipra.feature.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.ClipraIcon
import tech.idct.clipra.core.designsystem.component.TextAction
import tech.idct.clipra.core.designsystem.R as DesignR

@Composable
internal fun RowScope.QuickAction(
    label: Int,
    @DrawableRes icon: Int,
    tint: Color,
    onClick: () -> Unit,
) {
    val colors = ClipraTheme.colors
    Surface(
        onClick = onClick,
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 80.dp)
            .fillMaxHeight()
            .semantics { role = Role.Button },
        shape = ClipraTheme.shapes.card,
        color = colors.surface,
        contentColor = colors.textPrimary,
        border = BorderStroke(1.dp, colors.border),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            ClipraIcon(icon = icon, contentDescription = null, tint = tint)
            Text(text = stringResource(label), style = ClipraTheme.typography.chip)
        }
    }
}

/** The bare flower. Held down, it opens a note about the app where there is such a tool. */
@Composable
internal fun Logo(onHold: (() -> Unit)?) {
    Image(
        painter = painterResource(DesignR.drawable.cosmos_logo),
        contentDescription = null,
        modifier = Modifier
            .size(32.dp)
            .then(
                if (onHold == null) {
                    Modifier
                } else {
                    Modifier
                        .pointerInput(onHold) { detectTapGestures(onLongPress = { onHold() }) }
                        .testTag("logo")
                },
            ),
    )
}

@Composable
internal fun RecentHeader(count: Int) {
    Row(
        modifier = Modifier.padding(top = 8.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.home_recent),
            style = ClipraTheme.typography.sectionTitle,
            color = ClipraTheme.colors.textPrimary,
        )
        if (count > 0) {
            Text(
                text = pluralStringResource(R.plurals.home_recent_count, count, count),
                style = ClipraTheme.typography.label,
                color = ClipraTheme.colors.textTertiary,
            )
        }
    }
}

/** "Import project": a project file from Clipra Desktop or another phone (#339). */
@Composable
internal fun ImportProject(onImport: () -> Unit) {
    TextAction(
        text = stringResource(R.string.home_import),
        onClick = onImport,
        modifier = Modifier.testTag("import-project"),
    )
}
