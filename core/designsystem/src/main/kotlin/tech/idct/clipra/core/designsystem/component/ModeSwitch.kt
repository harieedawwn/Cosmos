package tech.idct.clipra.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.R
import tech.idct.clipra.core.designsystem.feel.Feel
import tech.idct.clipra.core.designsystem.theme.ClipraDimens
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.core.designsystem.theme.cosmosColors

/** Edit | Effect, always at the top of the editor. The accent slides across to the other mode. */
@Composable
fun ModeSwitch(
    mode: CosmosMode,
    onMode: (CosmosMode) -> Unit,
    modifier: Modifier = Modifier,
    /** Narrower halves, where the bar it is on has no room to spare. */
    tight: Boolean = false,
) {
    val colors = cosmosColors(mode, porcelain = false)
    val slide = animateFloatAsState(
        targetValue = mode.ordinal.toFloat(),
        animationSpec = tween(Feel.MODE_SWITCH_MS),
        label = "mode",
    )
    val accent = animateColorAsState(
        targetValue = colors.accent,
        animationSpec = tween(Feel.MODE_SWITCH_MS),
        label = "mode accent",
    )
    val ground = ClipraTheme.colors.surface
    Box(
        modifier = modifier
            .height(ClipraDimens.CompactTouch)
            .drawBehind {
                val high = DRAWN.toPx()
                drawRoundRect(
                    color = ground,
                    topLeft = Offset(0f, (size.height - high) / 2),
                    size = Size(size.width, high),
                    cornerRadius = CornerRadius(high / 2),
                )
            }
            .padding(horizontal = EDGE)
            .selectableGroup()
            .testTag("mode-switch"),
    ) {
        EqualHalves(
            modifier = Modifier
                .fillMaxHeight()
                .drawBehind {
                    val half = size.width / 2
                    val high = (DRAWN - EDGE * 2).toPx()
                    drawRoundRect(
                        color = accent.value,
                        topLeft = Offset(slide.value * half, (size.height - high) / 2),
                        size = Size(half, high),
                        cornerRadius = CornerRadius(high / 2),
                    )
                },
        ) {
            CosmosMode.entries.forEach { option ->
                val selected = option == mode
                val text by animateColorAsState(
                    targetValue = if (selected) colors.onAccent else colors.textSecondary,
                    animationSpec = tween(Feel.MODE_SWITCH_MS),
                    label = "mode text",
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            onClick = { if (!selected) onMode(option) },
                        )
                        .padding(horizontal = if (tight) 8.dp else 14.dp)
                        .testTag("mode:${option.name}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(
                            when (option) {
                                CosmosMode.Edit -> R.string.designsystem_mode_edit
                                CosmosMode.Effect -> R.string.designsystem_mode_effect
                            },
                        ),
                        style = ClipraTheme.typography.chip,
                        color = text,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

/** What is seen of the switch; what can be touched is taller. */
private val DRAWN = 30.dp
private val EDGE = 3.dp

/** Two children as wide as the wider of them. */
@Composable
private fun EqualHalves(modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val each = measurables.maxOf { it.maxIntrinsicWidth(constraints.maxHeight) }
            .coerceAtMost(constraints.maxWidth / measurables.size)
        val placeables = measurables.map {
            it.measure(Constraints.fixed(each, constraints.maxHeight))
        }
        layout(each * placeables.size, constraints.maxHeight) {
            placeables.forEachIndexed { i, it -> it.placeRelative(i * each, 0) }
        }
    }
}
