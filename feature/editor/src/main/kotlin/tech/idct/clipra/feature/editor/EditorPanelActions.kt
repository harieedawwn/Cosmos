package tech.idct.clipra.feature.editor

import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.EffectValues
import tech.idct.clipra.core.model.Filters
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.ShapeKind
import tech.idct.clipra.core.model.ShapeSpec
import tech.idct.clipra.core.model.edit.AddEffect
import tech.idct.clipra.core.model.edit.AddShape
import tech.idct.clipra.core.model.edit.MoveEffect
import tech.idct.clipra.core.model.edit.RemoveEffect
import tech.idct.clipra.core.model.edit.SetEffectEnabled
import tech.idct.clipra.core.model.edit.SetEffectStrength
import tech.idct.clipra.core.model.edit.SetEffectValues
import tech.idct.clipra.core.model.edit.SetShape
import tech.idct.clipra.core.model.edit.ToggleEffectKeyframe
import tech.idct.clipra.core.model.edit.randomId
import tech.idct.clipra.feature.editor.panel.ColorActions
import tech.idct.clipra.feature.editor.panel.EffectActions
import tech.idct.clipra.feature.editor.panel.MotionActions
import tech.idct.clipra.feature.editor.panel.PanelActions
import tech.idct.clipra.feature.editor.panel.look
import tech.idct.clipra.feature.editor.panel.rememberEffectPictures

/** What the panels do to the open project. */
internal fun panelActions(host: EditorHost): PanelActions {
    val viewModel = host.viewModel
    return PanelActions(
        onClose = { host.panel = null },
        onAudio = viewModel::setAudio,
        onSpeed = viewModel::setSpeed,
        onMoreAudio = { host.open(EditorTool.Audio) },
        onCurve = { host.open(EditorTool.Speed) },
        onPlayPause = host::playPause,
        motion = MotionActions(
            live = { host.liveTransform },
            onLive = host::transformLive,
            onTransform = viewModel::setTransform,
            onKeyframe = {
                host.playing = false
                viewModel.toggleKeyframe(it)
            },
            onCurve = viewModel::setKeyframeCurve,
        ),
        onShape = { clipId, spec -> viewModel.edit(SetShape(clipId, spec)) },
        onShapeLive = host.player::setLiveShape,
        onBlend = viewModel::setBlend,
        onOpacityLive = host::opacityLive,
        effects = effectActions(host),
        color = ColorActions(
            onGrade = viewModel::setColor,
            onLive = { clipId, grade -> host.player.setLiveColor(clipId, grade) },
            onAuto = viewModel::autoColor,
            onLook = { clipId, type, strength ->
                viewModel.edit { it.withLook(clipId, type, strength) }
            },
        ),
    )
}

private fun effectActions(host: EditorHost): EffectActions {
    val viewModel = host.viewModel
    return EffectActions(
        name = host.actions.effectName,
        pictures = { project, clip, time ->
            rememberEffectPictures(project, clip, viewModel.mediaCache, time)
        },
        onAdd = { clipId, type -> viewModel.edit(AddEffect(clipId, type)) },
        onRemove = { clipId, index -> viewModel.edit(RemoveEffect(clipId, index)) },
        onEnabled = { clipId, index, on -> viewModel.edit(SetEffectEnabled(clipId, index, on)) },
        onValues = { clipId, index, values: EffectValues ->
            viewModel.edit(SetEffectValues(clipId, index, values, host.state.playheadUs))
        },
        onKeyframe = { clipId, index ->
            host.playing = false
            viewModel.edit(ToggleEffectKeyframe(clipId, index, host.state.playheadUs))
        },
        onLive = { clipId, effects -> host.player.setLiveEffects(clipId, effects) },
    )
}

/** Adds a [kind] of shape at the playhead, over everything, and chooses it. */
internal fun EditorViewModel.addShape(kind: ShapeKind): Boolean {
    val project = state.value.project ?: return false
    val clip = Clip(
        id = randomId(),
        type = ClipType.Shape,
        startUs = state.value.playheadUs.coerceIn(0, maxOf(0, project.durationUs)),
        durationUs = SHAPE_US,
        shape = ShapeSpec.new(kind),
    )
    edit(AddShape(clip))
    // The session has the edit at once; the state follows a moment later.
    if (!has(clip.id)) return false
    select(clip.id)
    return true
}

/** The project with [type] as the clip's look, in the place of the one it had; null for none. */
internal fun Project.withLook(clipId: String, type: String?, strength: Float): Project {
    val clip = findClip(clipId)?.second ?: return this
    val old = clip.look
    val at = if (old == null) clip.effects.size else clip.effects.indexOf(old)
    if (old != null && old.type == type) return SetEffectStrength(clipId, at, strength).apply(this)
    var project = this
    if (old != null) project = RemoveEffect(clipId, at).apply(project)
    if (type == null || type !in Filters.looks) return project
    project = AddEffect(clipId, type).apply(project)
    val last = project.findClip(clipId)!!.second.effects.indexOfFirst { it.type == type }
    if (last != at) project = MoveEffect(clipId, last, at).apply(project)
    return SetEffectStrength(clipId, at, strength).apply(project)
}

private const val SHAPE_US = 3_000_000L
