package tech.idct.clipra.feature.editor.mine

import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.ColorGrade
import tech.idct.clipra.core.model.Filters
import tech.idct.clipra.core.model.cutAfter
import tech.idct.clipra.core.model.cuts
import tech.idct.clipra.core.model.edit.AddEffect
import tech.idct.clipra.core.model.edit.SetTransition
import tech.idct.clipra.core.model.edit.takesEffects
import tech.idct.clipra.feature.editor.EditorHost
import tech.idct.clipra.feature.editor.EditorMessage
import tech.idct.clipra.feature.editor.EditorTool
import tech.idct.clipra.feature.editor.layers.isVisual
import tech.idct.clipra.feature.editor.open
import tech.idct.clipra.feature.editor.panel.EditorPanel
import tech.idct.clipra.feature.editor.panel.look
import tech.idct.clipra.feature.editor.withLook

internal fun quickActions(host: EditorHost): QuickActions {
    val viewModel = host.viewModel
    return QuickActions(
        onLastPanel = { id ->
            host.whenNotRecording {
                host.project?.findClip(id)?.second?.let { host.openLast(it) }
            }
        },
        onOriginal = host::showOriginal,
        onLoop = host::loopSelected,
        onJump = { later ->
            host.project?.nextCut(host.state.playheadUs, later)?.let {
                host.playing = false
                viewModel.seek(it)
            }
        },
        onCopyLook = {
            val clip = host.selected
            if (clip?.takesEffects() == true) {
                host.panel = null
                host.lookFrom = clip.id
            } else {
                viewModel.say(EditorMessage.SelectPicture)
            }
        },
        onLookForAll = {
            host.lookFrom?.let { viewModel.edit(PasteLook(it, null)) }
            host.lookFrom = null
        },
        onLookDone = { host.lookFrom = null },
        onEffect = host::putEffect,
        onTransition = host::putTransition,
        onSay = viewModel::say,
        onChange = viewModel.mine::change,
    )
}

/** The panel or the screen a kind of clip was last changed with. */
private fun EditorHost.openLast(clip: Clip) {
    val saved = viewModel.mine.now.lastPanels[clip.type.name]
    val panel = EditorPanel.entries.firstOrNull { it.name == saved }
    val tool = EditorTool.entries.firstOrNull { it.name == saved }
    when {
        panel != null && fits(panel, clip) -> openPanel(panel)

        tool != null -> open(tool)

        else -> when (clip.type) {
            ClipType.Video -> openPanel(EditorPanel.Speed)
            ClipType.Audio -> openPanel(EditorPanel.Volume)
            ClipType.Text, ClipType.TextCard -> open(EditorTool.Text)
            ClipType.Caption -> open(EditorTool.Captions)
            ClipType.Shape -> openPanel(EditorPanel.Shape)
            ClipType.Photo, ClipType.Adjustment -> openPanel(EditorPanel.Color)
        }
    }
}

/** Remembers what the chosen clip is being changed with. */
internal fun EditorHost.noteUse(name: String) {
    val kind = selected?.type?.name ?: return
    if (viewModel.mine.now.lastPanels[kind] == name) return
    viewModel.mine.change { it.copy(lastPanels = it.lastPanels + (kind to name)) }
}

/** The picture without colours and effects while [on]; nothing in the project changes. */
private fun EditorHost.showOriginal(on: Boolean) {
    val now = state.playheadUs
    project?.layers.orEmpty().flatMap { it.clips }
        .filter { it.isVisual() && (!on || it.contains(now)) }
        .forEach { clip ->
            if (on) {
                player.setLiveEffects(clip.id, emptyList())
                player.setLiveColor(clip.id, ColorGrade())
            } else {
                player.setLiveEffects(clip.id, null)
                player.setLiveColor(clip.id, null)
            }
        }
}

private fun EditorHost.loopSelected() {
    val clip = selected ?: return viewModel.say(EditorMessage.SelectClip)
    if (recording) return
    viewModel.seek(clip.startUs)
    player.seekTo(clip.startUs)
    loop = clip.startUs until clip.endUs
    playing = true
}

private fun EditorHost.putEffect(type: String) {
    val clip = selected?.takeIf { it.takesEffects() }
        ?: return viewModel.say(EditorMessage.SelectPicture)
    if (type in Filters.looks) {
        viewModel.edit {
            it.withLook(clip.id, type, clip.look?.strength ?: Filters.DEFAULT_STRENGTH)
        }
        openPanel(EditorPanel.Color)
    } else {
        if (clip.effects.none { it.type == type }) viewModel.edit(AddEffect(clip.id, type))
        openPanel(EditorPanel.Effects)
    }
}

/** On the cut after the chosen clip, or the one before it when that is its last. */
private fun EditorHost.putTransition(type: String) {
    val project = project ?: return
    val clip = selected ?: return viewModel.say(EditorMessage.SelectPicture)
    val cut = project.cutAfter(clip.id) ?: project.cuts().firstOrNull { it.to.id == clip.id }
        ?: return viewModel.say(EditorMessage.NeedsCut)
    viewModel.edit(SetTransition(cut.layerId, cut.timeUs, type))
    // Where it can be seen.
    viewModel.seek(cut.timeUs)
}
