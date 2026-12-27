package tech.idct.clipra.feature.editor.find

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.feature.editor.EditorCallbacks
import tech.idct.clipra.feature.editor.R
import tech.idct.clipra.feature.editor.tools.ClipTools
import tech.idct.clipra.feature.editor.tools.EditTool
import tech.idct.clipra.feature.editor.tools.EffectTools
import tech.idct.clipra.feature.editor.tools.ToolContext
import tech.idct.clipra.feature.editor.tools.ToolGroups

/** A place tools come from, and whether its tools need a chosen clip whatever they say. */
private class Source(val tools: List<EditTool>, val needsClip: Boolean = false)

/**
 * Everything the editor can do, read from the same lists as the bars, the panels and the
 * screens: a new tool is found without a line here. Where two modes have a
 * tool of one name, the one that can work now is used, the open mode's first.
 */
@Composable
internal fun commands(
    context: ToolContext,
    effect: Boolean,
    callbacks: EditorCallbacks,
    onArrange: () -> Unit,
): List<Command> {
    val clip = Source(ClipTools, needsClip = true)
    val groups = Source(ToolGroups.flatMap { it.tools })
    val layers = Source(EffectTools)
    val sources = if (effect) listOf(layers, clip, groups) else listOf(clip, groups, layers)
    val named = sources.flatMap { source ->
        source.tools.map { tool -> Triple(stringResource(tool.label), tool, source) }
    }
    val groupNames = ToolGroups.flatMap { group ->
        val name = stringResource(group.label)
        group.tools.map { it.id to name }
    }.toMap()
    val tool = stringResource(R.string.editor_find_tool)
    val tools = named.groupBy { it.first }.map { (name, same) ->
        val first = same.first().second
        val works = same.firstOrNull { (_, tool, source) ->
            (!source.needsClip || context.clip != null) && tool.shown(context)
        }?.second
        Command(
            "tool:${first.id}",
            name,
            tool,
            first.icon,
            groupNames[first.id].orEmpty(),
        ) {
            works?.run?.invoke(callbacks, context) ?: callbacks.quick.onSay(first.needs)
        }
    }
    val arrange = Command(
        "tool:arrange",
        stringResource(R.string.editor_arrange),
        tool,
        ClipraIcons.Grip,
        run = onArrange,
    )
    return tools + arrange
}
