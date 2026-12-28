package tech.idct.clipra.feature.editor.tools

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.feature.editor.EditorCallbacks
import tech.idct.clipra.feature.editor.EditorMessage

/** What the tools are for: the project, and the chosen clip if there is one. */
class ToolContext(val project: Project, clipId: String?, val canPaste: Boolean) {
    private val found = clipId?.let(project::findClip)
    val clip: Clip? = found?.second
    val layerId: String? = found?.first?.id
    val layerIndex: Int = layerId?.let(project::layerIndexOf) ?: -1
}

/**
 * One tool of the tray. It is there only while it has something to do ([shown]), so nobody taps
 * what does nothing. A new tool is one of these and a line in [ToolGroups] or [ClipTools].
 */
class EditTool(
    val id: String,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
    val shown: ToolContext.() -> Boolean = { true },
    /** What to say when it was found by its name and has nothing to work on. */
    val needs: EditorMessage = EditorMessage.SelectClip,
    val run: EditorCallbacks.(ToolContext) -> Unit,
)

/** One of the six tools the tray shows while nothing is chosen; it opens a row of its own. */
class ToolGroup(
    val id: String,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
    val tools: List<EditTool>,
)
