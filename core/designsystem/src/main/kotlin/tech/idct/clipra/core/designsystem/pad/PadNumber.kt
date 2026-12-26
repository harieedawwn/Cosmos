package tech.idct.clipra.core.designsystem.pad

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.R

/** A pad's value in large digits; a tap turns it into a field for typing the exact number. */
@Composable
internal fun PadNumber(
    label: String,
    text: String,
    onTyped: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ClipraTheme.colors
    val style = ClipraTheme.typography.numberMedium.copy(
        color = colors.textPrimary,
        textAlign = TextAlign.Center,
    )
    var typing by remember { mutableStateOf<TextFieldValue?>(null) }
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 96.dp),
        contentAlignment = Alignment.Center,
    ) {
        val field = typing
        if (field == null) {
            Text(
                text = text,
                style = style,
                maxLines = 1,
                modifier = Modifier
                    .clip(ClipraTheme.shapes.button)
                    .clickable(
                        onClickLabel = stringResource(R.string.designsystem_pad_type, label),
                        role = Role.Button,
                    ) { typing = TextFieldValue(text, TextRange(0, text.length)) }
                    .padding(horizontal = 16.dp)
                    .testTag("pad-value"),
            )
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
                        onTyped(field.text)
                        typing = null
                    },
                ),
                modifier = Modifier
                    .widthIn(max = 160.dp)
                    .focusRequester(focus)
                    // Leaving the field without Done keeps the value as it was.
                    .onFocusChanged {
                        if (focused && !it.isFocused) typing = null
                        focused = it.isFocused
                    }
                    .testTag("pad-field"),
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
        }
    }
}
