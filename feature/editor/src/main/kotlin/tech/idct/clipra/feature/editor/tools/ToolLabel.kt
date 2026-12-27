package tech.idct.clipra.feature.editor.tools

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextAlign
import tech.idct.clipra.core.designsystem.ClipraTheme

/**
 * A tool's name in two lines at most, broken between words only: on a narrow phone with large
 * letters a long word gets a little smaller instead of losing its last letter to the next line.
 */
@Composable
internal fun ToolLabel(label: String) {
    val type = ClipraTheme.typography
    var scale by remember(label) { mutableFloatStateOf(1f) }
    val style = type.toolLabel.copy(fontWeight = type.button.fontWeight)
    Text(
        text = label,
        style = style.copy(fontSize = style.fontSize * scale),
        color = ClipraTheme.colors.textPrimary,
        textAlign = TextAlign.Center,
        maxLines = 2,
        onTextLayout = { if (scale > SMALLEST && !it.fits(label)) scale -= STEP },
    )
}

private fun TextLayoutResult.fits(label: String): Boolean =
    !hasVisualOverflow && (0 until lineCount - 1).all { label[getLineEnd(it) - 1] == ' ' }

private const val SMALLEST = 0.7f
private const val STEP = 0.06f
