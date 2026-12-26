package tech.idct.clipra.feature.editor.tools

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.ClipraIcon
import tech.idct.clipra.core.designsystem.component.IconAction
import tech.idct.clipra.core.designsystem.component.SilkTray
import tech.idct.clipra.core.designsystem.feel.Feel
import tech.idct.clipra.core.designsystem.feel.pressScale
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.feature.editor.EditorCallbacks
import tech.idct.clipra.feature.editor.R
import kotlin.math.floor

/**
 * The tools at the bottom: six with nothing chosen, each opening its own row; the clip's tools
 * once one is chosen. The arrow at the left goes back to the six.
 */
@Composable
fun ToolTray(
    project: Project,
    selectedClipId: String?,
    canPaste: Boolean,
    callbacks: EditorCallbacks,
    modifier: Modifier = Modifier,
) {
    var group by rememberSaveable { mutableStateOf<String?>(null) }
    val effect = ClipraTheme.mode == CosmosMode.Effect
    val context = remember(project, selectedClipId, canPaste) {
        ToolContext(project, selectedClipId, canPaste)
    }
    val open = when {
        effect -> EFFECT
        context.clip != null -> CLIP
        else -> group
    }
    BackHandler(enabled = context.clip != null) { callbacks.timeline.onSelect(null) }
    BackHandler(enabled = context.clip == null && group != null && !effect) { group = null }
    SilkTray(modifier = modifier.fillMaxWidth()) {
        AnimatedContent(
            targetState = open,
            modifier = Modifier.navigationBarsPadding(),
            transitionSpec = {
                (
                    fadeIn(tween(Feel.PANEL_MS)) +
                        slideInHorizontally(tween(Feel.PANEL_MS)) { it / 12 }
                    )
                    .togetherWith(fadeOut(tween(Feel.PANEL_MS / 2)))
            },
            label = "tools",
        ) { shown ->
            when (shown) {
                null -> SixTools { group = it.id }

                EFFECT -> ToolRow(
                    tools = EffectTools,
                    context = context,
                    callbacks = callbacks,
                    onBack = null,
                    even = false,
                    modifier = Modifier.testTag("effect-tools"),
                )

                CLIP -> ToolRow(
                    tools = ClipTools,
                    context = context,
                    callbacks = callbacks,
                    onBack = { callbacks.timeline.onSelect(null) },
                    modifier = Modifier.testTag("clip-tools"),
                )

                else -> ToolRow(
                    tools = ToolGroups.first { it.id == shown }.tools,
                    context = context,
                    callbacks = callbacks,
                    onBack = { group = null },
                    modifier = Modifier.testTag("group-tools"),
                )
            }
        }
    }
}

private const val CLIP = "clip"
private const val EFFECT = "effect"

@Composable
private fun SixTools(onGroup: (ToolGroup) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = TRAY_HEIGHT.dp)
            .padding(horizontal = 6.dp)
            .testTag("main-tools"),
    ) {
        ToolGroups.forEach { group ->
            ToolButton(
                label = stringResource(group.label),
                icon = group.icon,
                onClick = { onGroup(group) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("group:${group.id}"),
            )
        }
    }
}

@Composable
private fun ToolRow(
    tools: List<EditTool>,
    context: ToolContext,
    callbacks: EditorCallbacks,
    onBack: (() -> Unit)?,
    even: Boolean = true,
    modifier: Modifier = Modifier,
) {
    // Kept while the row fades out, when the clip it was for is gone already.
    val shown = remember(tools, context) { tools.filter { it.shown(context) } }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = TRAY_HEIGHT.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconAction(
                icon = ClipraIcons.ChevronLeft,
                contentDescription = stringResource(R.string.editor_tools_back),
                onClick = onBack,
                modifier = Modifier
                    .padding(start = 4.dp)
                    .testTag("tools-back"),
            )
        }
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val scroll = rememberScrollState()
            val width = toolWidth(maxWidth.value, shown.size)
            Row(
                modifier = Modifier
                    .fadeEnd(scroll)
                    .horizontalScroll(scroll)
                    .testTag("tool-row"),
            ) {
                shown.forEach { tool ->
                    ToolButton(
                        label = stringResource(tool.label),
                        icon = tool.icon,
                        onClick = { tool.run(callbacks, context) },
                        modifier = Modifier
                            .then(if (even) Modifier.width(width.dp) else NAMED)
                            .testTag("tool:${tool.id}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolButton(label: String, icon: Int, onClick: () -> Unit, modifier: Modifier) {
    val source = remember { MutableInteractionSource() }
    val type = ClipraTheme.typography
    Column(
        modifier = modifier
            .pressScale(source)
            .clickable(
                interactionSource = source,
                indication = ripple(bounded = false, radius = 34.dp),
                role = Role.Button,
                onClick = onClick,
            )
            .heightIn(min = TRAY_HEIGHT.dp)
            .padding(start = 1.dp, top = 8.dp, end = 1.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ClipraIcon(
            icon,
            contentDescription = null,
            tint = ClipraTheme.colors.textPrimary,
            size = 21.dp,
        )
        Text(
            text = label,
            style = type.toolLabel.copy(fontWeight = type.button.fontWeight),
            color = ClipraTheme.colors.textPrimary,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

internal const val TRAY_HEIGHT = 58
private const val TOOL_WIDTH = 62

/** As wide as its name, on one line. */
private val NAMED = Modifier
    .widthIn(min = 58.dp)
    .padding(horizontal = 5.dp)

/**
 * How wide each of [count] tools is in [room] dp: where they don't all fit, the last one in view
 * shows by half, so it is plain that the row goes on.
 */
internal fun toolWidth(room: Float, count: Int): Float {
    if (count * TOOL_WIDTH <= room) return TOOL_WIDTH.toFloat()
    val whole = floor(room / TOOL_WIDTH - 0.5f).coerceAtLeast(1f)
    return room / (whole + 0.5f)
}
