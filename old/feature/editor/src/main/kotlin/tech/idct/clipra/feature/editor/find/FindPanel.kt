package tech.idct.clipra.feature.editor.find

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.data.mine.MyCosmos
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.ClipraIcon
import tech.idct.clipra.core.designsystem.component.IconAction
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.feature.editor.R
import tech.idct.clipra.feature.editor.mine.LocalMine

/** Tìm lệnh: one field over everything the editor can do. Choosing does it and closes this. */
@Composable
internal fun FindPanel(
    commands: List<Command>,
    onChange: ((MyCosmos) -> MyCosmos) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val colors = ClipraTheme.colors
    val mine = LocalMine.current
    var typed by rememberSaveable { mutableStateOf("") }
    val found = remember(commands, typed) {
        find(commands, typed, if (mine.recentCommands) mine.recent else emptyList())
    }
    val run = { command: Command ->
        onClose()
        onChange { it.used(command.id) }
        command.run()
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            // Nothing below it is touched through it.
            .pointerInput(Unit) {}
            .safeDrawingPadding()
            .testTag("find"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SearchField(typed, { typed = it }, onClose) { found.firstOrNull()?.let(run) }
        if (found.isEmpty()) {
            Text(
                text = stringResource(R.string.editor_find_none),
                style = ClipraTheme.typography.body,
                color = colors.textSecondary,
                modifier = Modifier.padding(24.dp),
            )
        }
        LazyColumn(
            Modifier
                .weight(1f)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .testTag("find-list"),
        ) {
            items(found, key = { it.id }) { Found(it) { run(it) } }
        }
    }
}

@Composable
private fun SearchField(
    typed: String,
    onTyped: (String) -> Unit,
    onClose: () -> Unit,
    onDone: () -> Unit,
) {
    val colors = ClipraTheme.colors
    val style = ClipraTheme.typography.body.copy(color = colors.textPrimary)
    val label = stringResource(R.string.editor_find)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 6.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconAction(
            icon = ClipraIcons.ChevronLeft,
            contentDescription = stringResource(R.string.editor_tools_back),
            onClick = onClose,
            modifier = Modifier.testTag("find-close"),
        )
        BasicTextField(
            value = typed,
            onValueChange = onTyped,
            textStyle = style,
            singleLine = true,
            cursorBrush = SolidColor(colors.accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { onDone() }),
            modifier = Modifier
                .weight(1f)
                .focusRequester(focus)
                .semantics { contentDescription = label }
                .testTag("find-field"),
        ) { field ->
            Row(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .background(colors.surfaceRaised, CircleShape)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ClipraIcon(ClipraIcons.Search, null, tint = colors.textSecondary, size = 20.dp)
                Box(Modifier.weight(1f)) {
                    if (typed.isEmpty()) {
                        Text(label, style = style, color = colors.textSecondary, maxLines = 1)
                    }
                    field()
                }
            }
        }
    }
}

@Composable
private fun Found(command: Command, onClick: () -> Unit) {
    val colors = ClipraTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .testTag("found:${command.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ClipraIcon(command.icon, null, tint = colors.textPrimary, size = 21.dp)
        Text(
            text = command.name,
            style = ClipraTheme.typography.body,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = command.kind,
            style = ClipraTheme.typography.caption,
            color = colors.textSecondary,
        )
    }
}
