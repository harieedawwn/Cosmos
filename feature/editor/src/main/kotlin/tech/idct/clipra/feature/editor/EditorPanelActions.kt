package tech.idct.clipra.feature.editor

import tech.idct.clipra.core.model.edit.SetShape
import tech.idct.clipra.feature.editor.panel.ColorActions
import tech.idct.clipra.feature.editor.panel.MotionActions
import tech.idct.clipra.feature.editor.panel.PanelActions

/** What the panels do to the open project. */
internal fun panelActions(host: EditorHost): PanelActions {
    val viewModel = host.viewModel
    return PanelActions(
        onClose = { host.panel = null },
        onAudio = viewModel::setAudio,
        onVolume = viewModel::setVolume,
        onKeyframe = host::toggleKeyframe,
        onSpeed = viewModel::setSpeed,
        onMoreAudio = { host.open(EditorTool.Audio) },
        onCurve = { host.open(EditorTool.Speed) },
        onPlayPause = host::playPause,
        motion = MotionActions(
            live = { host.liveTransform },
            onLive = host::transformLive,
            onTransform = viewModel::setTransform,
            onCurve = viewModel::setKeyframeCurve,
        ),
        onShape = { clipId, spec -> viewModel.edit(SetShape(clipId, spec)) },
        onShapeLive = host.player::setLiveShape,
        onBlend = viewModel::setBlend,
        onOpacityLive = host::opacityLive,
        color = ColorActions(
            onGrade = viewModel::setColor,
            onLive = host::colorLive,
            onAuto = viewModel::autoColor,
        ),
    )
}
