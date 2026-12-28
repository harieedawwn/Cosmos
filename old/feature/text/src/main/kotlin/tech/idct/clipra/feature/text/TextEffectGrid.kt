package tech.idct.clipra.feature.text

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.engine.render.TextRenderer
import tech.idct.clipra.core.model.TextAlign
import tech.idct.clipra.core.model.TextColors
import tech.idct.clipra.core.model.TextEffects
import tech.idct.clipra.core.model.TextSpec
import androidx.compose.ui.text.style.TextAlign as ComposeTextAlign

/**
 * None, outline, shadow and background as tiles: "Aa" in the clip's font, colours and card,
 * drawn by the renderer that draws the clip, so each tile shows exactly what the effect does.
 * Under them, the colour of the outline or the shadow.
 */
@Composable
internal fun EffectGrid(spec: TextSpec, onSpec: (TextSpec) -> Unit) {
    val context = LocalContext.current
    val effects = listOf<String?>(null) + TextEffects.all
    val tiles = remember(spec.copy(text = "", size = 0f, align = TextAlign.Center)) {
        effects.associateWith { effect ->
            TextRenderer.render(
                context,
                spec.copy(
                    text = "Aa",
                    size = TILE_TEXT,
                    align = TextAlign.Center,
                    background = spec.background ?: TextColors.BLACK,
                    effect = effect,
                    effectColor = spec.effectColor.takeIf { effect == spec.effect },
                ),
                card = true,
                TILE_WIDTH,
                TILE_HEIGHT,
            ).asImageBitmap()
        }
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.testTag("text-effects"),
    ) {
        Text(
            text = stringResource(R.string.text_effect),
            style = ClipraTheme.typography.sectionLabel,
            color = ClipraTheme.colors.textSecondary,
        )
        effects.chunked(EFFECT_COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { effect ->
                    EffectTile(
                        name = stringResource(effectName(effect)),
                        tile = tiles.getValue(effect),
                        selected = spec.effect == effect,
                        onClick = {
                            // Another effect starts from a colour of its own.
                            val color = spec.effectColor.takeIf { effect == spec.effect }
                            onSpec(spec.copy(effect = effect, effectColor = color))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("effect:${effect ?: "none"}"),
                    )
                }
            }
        }
        val own = TextEffects.ownColor(spec.effect)
        if (own != null) {
            Swatches(
                title = stringResource(
                    if (spec.effect == "outline") {
                        R.string.text_outline_color
                    } else {
                        R.string.text_shadow_color
                    },
                ),
                selected = spec.effectColor ?: own,
                allowNone = false,
                onPick = { onSpec(spec.copy(effectColor = it)) },
                tag = "text-effect-color",
            )
        }
    }
}

@Composable
private fun EffectTile(
    name: String,
    tile: ImageBitmap,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ClipraTheme.colors
    val shape = ClipraTheme.shapes.button
    Column(
        modifier = modifier
            .clip(shape)
            .border(2.dp, if (selected) colors.accent else colors.border, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
    ) {
        Image(
            bitmap = tile,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp),
        )
        Text(
            text = name,
            style = ClipraTheme.typography.caption,
            color = if (selected) colors.accent else colors.textSecondary,
            textAlign = ComposeTextAlign.Center,
            maxLines = 1,
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .padding(vertical = 4.dp),
        )
    }
}

private fun effectName(effect: String?): Int = when (effect) {
    "outline" -> R.string.text_effect_outline
    "shadow" -> R.string.text_effect_shadow
    "box" -> R.string.text_effect_box
    else -> R.string.text_effect_none
}

private const val EFFECT_COLUMNS = 4

// Tiles are drawn at this size in pixels, "Aa" half their height, as in the design.
private const val TILE_WIDTH = 192
private const val TILE_HEIGHT = 96
private const val TILE_TEXT = 0.46f
