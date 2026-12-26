package tech.idct.clipra.feature.editor.tools

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.designsystem.petal.Petal
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.edit.takesFilters
import tech.idct.clipra.feature.editor.EditorCallbacks
import tech.idct.clipra.feature.editor.EditorTool
import tech.idct.clipra.feature.editor.R
import tech.idct.clipra.feature.editor.hasSound
import tech.idct.clipra.feature.editor.hasSpeed
import tech.idct.clipra.feature.editor.layers.isVisual
import tech.idct.clipra.feature.editor.panel.EditorPanel

/** The held clip, and where on it the split goes. */
class HeldClip(val project: Project, val clip: Clip, val splitUs: Long)

private class ClipPetal(
    val id: String,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
    val color: CosmosMode? = null,
    val enabled: HeldClip.() -> Boolean = { true },
    val run: EditorCallbacks.(HeldClip) -> Unit,
)

/** Clockwise from the top. Each keeps its place whatever is held, so the hand learns it. */
private val ClipPetals = listOf(
    ClipPetal(
        "split",
        R.string.editor_tool_split,
        ClipraIcons.SplitClip,
        enabled = { splitUs > clip.startUs && splitUs < clip.endUs },
    ) { onSplitAt(it.clip.id, it.splitUs) },
    ClipPetal(
        "speed",
        R.string.editor_tool_speed,
        ClipraIcons.Speed,
        enabled = { clip.hasSpeed() },
    ) { onPanel(EditorPanel.Speed) },
    ClipPetal(
        "extract",
        R.string.editor_tool_extract,
        ClipraIcons.ExtractSound,
        enabled = { clip.type == ClipType.Video && project.hasSound(clip) },
    ) { onExtract() },
    ClipPetal(
        "cutout",
        R.string.editor_tool_cutout,
        ClipraIcons.Cutout,
        enabled = { clip.takesFilters() && clip.source != null },
    ) { onTool(EditorTool.Cutout) },
    ClipPetal("delete", R.string.editor_tool_delete, ClipraIcons.Delete) { onDelete() },
    ClipPetal(
        "effect",
        R.string.editor_petal_effect,
        ClipraIcons.Sparkle,
        color = CosmosMode.Effect,
        enabled = { clip.isVisual() },
    ) { onEffect() },
)

/** In Effect the way there would lead nowhere: its place moves the clip. */
private val MotionPetal = ClipPetal(
    "motion",
    R.string.editor_tool_motion,
    ClipraIcons.Motion,
    color = CosmosMode.Effect,
    enabled = { clip.isVisual() },
) { onPanel(EditorPanel.Motion) }

/** The petals' labels, by id. */
@Composable
internal fun petalNames(): Map<String, String> {
    val names = (ClipPetals + MotionPetal).map { it.id to stringResource(it.label) } +
        AddPetals.map { it.id to stringResource(it.label) }
    return remember(names) { names.toMap() }
}

/** The flower for [clip], held at [heldUs]: the cut is at the playhead when that is on the clip. */
internal fun clipPetals(
    project: Project,
    clip: Clip,
    heldUs: Long,
    playheadUs: Long,
    names: Map<String, String>,
    callbacks: EditorCallbacks,
    effect: Boolean = false,
): List<Petal> {
    val inside = playheadUs > clip.startUs && playheadUs < clip.endUs
    val held = HeldClip(project, clip, if (inside) playheadUs else heldUs)
    val petals = if (effect) ClipPetals.dropLast(1) + MotionPetal else ClipPetals
    return petals.map { petal ->
        Petal(
            id = petal.id,
            label = names.getValue(petal.id),
            icon = petal.icon,
            enabled = petal.enabled(held),
            color = petal.color,
            run = { petal.run(callbacks, held) },
        )
    }
}
