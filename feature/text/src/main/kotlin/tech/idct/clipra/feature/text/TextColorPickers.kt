package tech.idct.clipra.feature.text

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.ClipraIcon
import tech.idct.clipra.core.designsystem.component.LabelledSlider
import tech.idct.clipra.core.designsystem.component.TextAction
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.designsystem.theme.ClipraDimens
import tech.idct.clipra.core.model.TextColors
import tech.idct.clipra.core.model.TextSpec
import android.graphics.Color as AndroidColor

/** The card colour (none for text over video) and the text colour. */
@Composable
internal fun TextColorPickers(spec: TextSpec, actions: TextActions) {
    Swatches(
        title = stringResource(R.string.text_card_color),
        selected = spec.background,
        allowNone = true,
        onPick = { actions.onSpec(spec.copy(background = it)) },
        tag = "card-color",
    )
    Swatches(
        title = stringResource(R.string.text_color),
        selected = spec.color,
        allowNone = false,
        onPick = { it?.let { color -> actions.onSpec(spec.copy(color = color)) } },
        tag = "text-color",
    )
}

/**
 * A row of colour swatches, the chosen one ringed; [allowNone] adds "None" first (text over
 * video), and the last opens a custom colour.
 */
@Composable
internal fun Swatches(
    title: String,
    selected: Long?,
    allowNone: Boolean,
    onPick: (Long?) -> Unit,
    tag: String,
) {
    val colors = ClipraTheme.colors
    var custom by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = ClipraTheme.typography.sectionLabel,
            color = colors.textSecondary,
        )
        // 48 dp targets side by side; seven fit a 390 dp phone, and more scroll.
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()).testTag(tag)) {
            if (allowNone) {
                Swatch(
                    fill = null,
                    selected = selected == null,
                    description = stringResource(R.string.text_color_none),
                    onClick = { onPick(null) },
                )
            }
            val names = listOf(
                R.string.text_color_black,
                R.string.text_color_white,
                R.string.text_color_yellow,
                R.string.text_color_red,
                R.string.text_color_blue,
                R.string.text_color_green,
            )
            TextColors.palette.zip(names).forEach { (color, name) ->
                Swatch(
                    fill = SolidColor(Color(color)),
                    selected = selected == color,
                    description = stringResource(name),
                    onClick = { onPick(color) },
                )
            }
            val isCustom = selected != null && selected !in TextColors.palette
            Swatch(
                fill = if (isCustom) {
                    SolidColor(
                        Color(selected),
                    )
                } else {
                    Brush.sweepGradient(colors.colorWheel)
                },
                selected = isCustom,
                description = stringResource(R.string.text_color_custom),
                onClick = { custom = true },
                plus = !isCustom,
            )
        }
    }
    if (custom) {
        CustomColor(
            initial = selected ?: TextColors.YELLOW,
            onPick = {
                custom = false
                onPick(it)
            },
            onDismiss = { custom = false },
        )
    }
}

@Composable
private fun Swatch(
    fill: Brush?,
    selected: Boolean,
    description: String,
    onClick: () -> Unit,
    plus: Boolean = false,
) {
    val colors = ClipraTheme.colors
    Box(
        modifier = Modifier
            .size(ClipraDimens.TouchTarget)
            .clip(CircleShape)
            .border(2.dp, if (selected) colors.accent else Color.Transparent, CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .then(if (fill != null) Modifier.background(fill) else Modifier)
                .border(1.dp, colors.borderStrong, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            when {
                fill == null -> ClipraIcon(
                    icon = ClipraIcons.MaskNone,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    size = 18.dp,
                )

                plus -> ClipraIcon(
                    icon = ClipraIcons.Add,
                    contentDescription = null,
                    tint = colors.background,
                    size = 16.dp,
                )
            }
        }
    }
}

/** A custom colour: hue and shade. */
@Composable
private fun CustomColor(initial: Long, onPick: (Long) -> Unit, onDismiss: () -> Unit) {
    val hsv = FloatArray(3).also { AndroidColor.colorToHSV(initial.toInt(), it) }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var shade by remember { mutableFloatStateOf(hsv[2].coerceAtLeast(0.2f)) }
    val color = AndroidColor.HSVToColor(floatArrayOf(hue, 0.85f, shade)).toLong() and 0xFFFFFFFF
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ClipraTheme.colors.surfaceRaised,
        title = { Text(stringResource(R.string.text_color_custom)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .clip(ClipraTheme.shapes.button)
                        .background(Color(color)),
                )
                LabelledSlider(
                    label = stringResource(R.string.text_hue),
                    value = hue,
                    onValueChange = { hue = it },
                    valueText = hue.toInt().toString(),
                    valueRange = 0f..359f,
                )
                LabelledSlider(
                    label = stringResource(R.string.text_shade),
                    value = shade,
                    onValueChange = { shade = it },
                    valueText = (shade * 100).toInt().toString(),
                    valueRange = 0.2f..1f,
                )
            }
        },
        confirmButton = {
            TextAction(text = stringResource(R.string.text_use_color), onClick = { onPick(color) })
        },
        dismissButton = {
            TextAction(
                text = stringResource(R.string.text_cancel),
                onClick = onDismiss,
                color = ClipraTheme.colors.textSecondary,
            )
        },
    )
}
