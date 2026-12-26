package tech.idct.clipra.feature.editor.find

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.model.Filters
import tech.idct.clipra.core.model.Transitions
import tech.idct.clipra.feature.editor.EditorCallbacks
import tech.idct.clipra.feature.editor.R
import tech.idct.clipra.feature.editor.tools.ClipTools
import tech.idct.clipra.feature.editor.tools.EditTool
import tech.idct.clipra.feature.editor.tools.EffectTools
import tech.idct.clipra.feature.editor.tools.ToolContext
import tech.idct.clipra.feature.editor.tools.ToolGroups

/** What things made by other modules are called. */
class Names(
    val effect: @Composable (type: String) -> String = { it },
    val transition: @Composable (type: String) -> String = { it },
)

/** A place tools come from, and whether its tools need a chosen clip whatever they say. */
private class Source(val tools: List<EditTool>, val needsClip: Boolean = false)

/**
 * Everything the editor can do, read from the same lists as the bars, the panels and the
 * screens: a new tool, effect or transition is found without a line here. Where two modes have a
 * tool of one name, the one that can work now is used, the open mode's first.
 */
@Composable
internal fun commands(
    context: ToolContext,
    effect: Boolean,
    names: Names,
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
    val tool = stringResource(R.string.editor_find_tool)
    val tools = named.groupBy { it.first }.map { (name, same) ->
        val first = same.first().second
        val works = same.firstOrNull { (_, tool, source) ->
            (!source.needsClip || context.clip != null) && tool.shown(context)
        }?.second
        Command("tool:${first.id}", name, tool, first.icon) {
            works?.run?.invoke(callbacks, context) ?: callbacks.quick.onSay(first.needs)
        }
    }
    val arrange = Command(
        "tool:arrange",
        stringResource(R.string.editor_arrange),
        tool,
        ClipraIcons.Grip,
        onArrange,
    )
    val kindOfEffect = stringResource(R.string.editor_find_effect)
    val effects = Filters.stylized.map { type ->
        Command("effect:$type", names.effect(type), kindOfEffect, ClipraIcons.Sparkle) {
            callbacks.quick.onEffect(type)
        }
    }
    val filter = stringResource(R.string.editor_find_filter)
    val filters = Filters.looks.map { type ->
        Command("effect:$type", names.effect(type), filter, ClipraIcons.Filters) {
            callbacks.quick.onEffect(type)
        }
    }
    val transition = stringResource(R.string.editor_find_transition)
    val transitions = Transitions.all.map { type ->
        Command("transition:$type", names.transition(type), transition, ClipraIcons.Transition) {
            callbacks.quick.onTransition(type)
        }
    }
    return tools + arrange + effects + filters + transitions
}
