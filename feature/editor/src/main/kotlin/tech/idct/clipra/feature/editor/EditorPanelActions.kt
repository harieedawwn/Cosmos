package tech.idct.clipra.feature.editor

import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.ShapeKind
import tech.idct.clipra.core.model.ShapeSpec
import tech.idct.clipra.core.model.edit.AddShape
import tech.idct.clipra.core.model.edit.SetShape
import tech.idct.clipra.core.model.edit.randomId
import tech.idct.clipra.feature.editor.panel.ColorActions
import tech.idct.clipra.feature.editor.panel.MotionActions
import tech.idct.clipra.feature.editor.panel.PanelActions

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
        color = ColorActions(
            onGrade = viewModel::setColor,
            onLive = { clipId, grade -> host.player.setLiveColor(clipId, grade) },
            onAuto = viewModel::autoColor,
        ),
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

private const val SHAPE_US = 3_000_000L
