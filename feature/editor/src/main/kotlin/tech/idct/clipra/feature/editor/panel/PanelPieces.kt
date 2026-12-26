package tech.idct.clipra.feature.editor.panel

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.ClipraIcon
import tech.idct.clipra.core.designsystem.pad.readNumber
import java.util.Locale

/** A square button on the panel's silk; [on] paints it in the accent. */
@Composable
internal fun PanelButton(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    on: Boolean = false,
) {
    val colors = ClipraTheme.colors
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(ClipraTheme.shapes.segment)
            .background(if (on) colors.accent else colors.trayControl)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        ClipraIcon(
            icon = icon,
            contentDescription = null,
            tint = if (on) colors.onAccent else colors.textPrimary,
            size = 21.dp,
        )
    }
}

/** A number with its name; a tap turns it into a field for the exact value. */
@Composable
internal fun ValueField(
    name: String,
    value: String,
    onTyped: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ClipraTheme.colors
    val style = ClipraTheme.typography.chip.copy(color = colors.textPrimary)
    var typing by remember { mutableStateOf<TextFieldValue?>(null) }
    Row(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clickable(enabled = typing == null, role = Role.Button) {
                typing = TextFieldValue(value, TextRange(0, value.length))
            }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
    ) {
        Text(text = name, style = style, color = colors.textSecondary, maxLines = 1)
        val field = typing
        if (field == null) {
            Text(text = value, style = style, maxLines = 1, softWrap = false)
        } else {
            val focus = remember { FocusRequester() }
            var focused by remember { mutableStateOf(false) }
            BasicTextField(
                value = field,
                onValueChange = { typing = it },
                textStyle = style,
                singleLine = true,
                cursorBrush = SolidColor(colors.accent),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        readNumber(field.text)?.let(onTyped)
                        typing = null
                    },
                ),
                modifier = Modifier
                    .widthIn(min = 24.dp, max = 76.dp)
                    .focusRequester(focus)
                    // Leaving the field without Done keeps the value as it was.
                    .onFocusChanged {
                        if (focused && !it.isFocused) typing = null
                        focused = it.isFocused
                    }
                    .testTag("value-field"),
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
        }
    }
}

/** One decimal, with the comma or point the language uses. */
internal fun tenths(value: Float): String = String.format(Locale.getDefault(), "%.1f", value)

/** A whole number with its sign: "+18". */
internal fun signed(value: Float): String {
    val whole = Math.round(value)
    return if (whole > 0) "+$whole" else whole.toString().replace('-', '\u2212')
}
