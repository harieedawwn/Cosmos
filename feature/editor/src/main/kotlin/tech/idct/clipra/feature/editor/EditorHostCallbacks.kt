package tech.idct.clipra.feature.editor

import tech.idct.clipra.core.model.Cut
import tech.idct.clipra.core.model.ShapeKind
import tech.idct.clipra.core.model.Transform
import tech.idct.clipra.core.model.cutAfter
import tech.idct.clipra.core.model.cuts
import tech.idct.clipra.feature.editor.layers.LayerTab
import tech.idct.clipra.feature.editor.mine.PasteLook
import tech.idct.clipra.feature.editor.mine.quickActions
import tech.idct.clipra.feature.editor.panel.EditorPanel
import tech.idct.clipra.feature.editor.timeline.TimelineActions
import tech.idct.clipra.feature.editor.track.mainTrack
import tech.idct.clipra.feature.editor.voiceover.VoiceoverActions

/** What the editor's controls do. They read the state when they are used, not when they are drawn. */
internal fun editorCallbacks(
    host: EditorHost,
    pickers: EditorPickers,
    tick: () -> Unit,
    onRename: () -> Unit,
): EditorCallbacks {
    val viewModel = host.viewModel
    return EditorCallbacks(
        onClose = { viewModel.close(host.actions.onClose) },
        onExport = host::export,
        onPlayPause = host::playPause,
        onUndo = viewModel::undo,
        onRedo = viewModel::redo,
        onPickVisual = pickers.visual,
        onPickAudio = pickers.audio,
        onPickReplacement = pickers.replacement,
        onSplit = {
            tick()
            // With nothing chosen, the clip of the main track under the playhead.
            val now = host.state.playheadUs
            val under = host.project?.mainTrack?.clips?.firstOrNull { it.contains(now) }
            when {
                host.selected != null -> viewModel.split()
                under != null -> viewModel.splitAt(under.id, now)
                else -> viewModel.say(EditorMessage.SelectClip)
            }
        },
        onSplitAt = { id, at ->
            tick()
            viewModel.splitAt(id, at)
        },
        onPickLayer = pickers.layer,
        onPanel = host::openPanel,
        onEffect = host::openEffect,
        onMode = {
            host.panel = null
            host.mode = it
        },
        quick = quickActions(host),
        onAddShape = {
            host.whenNotRecording {
                if (viewModel.addShape(ShapeKind.Rounded)) host.openPanel(EditorPanel.Shape)
            }
        },
        onAddText = { host.whenNotRecording { viewModel.addText(host.newText) } },
        onHideLayer = viewModel::setHidden,
        onMuteLayer = viewModel::setMuted,
        onLockLayer = viewModel::setLocked,
        onDuplicate = viewModel::duplicate,
        onDelete = viewModel::delete,
        // The cuts stop playback: Cut left moves the playhead, which playing would overwrite.
        onCutLeft = {
            host.playing = false
            viewModel.cutLeft()
        },
        onCutRight = {
            host.playing = false
            viewModel.cutRight()
        },
        onStepFrame = {
            host.playing = false
            viewModel.stepFrame(it)
        },
        onMoveLayer = viewModel::moveLayer,
        onCopy = viewModel::copyClip,
        onCut = viewModel::cutClip,
        onPaste = viewModel::pasteClip,
        onRename = {
            host.whenNotRecording {
                host.playing = false
                onRename()
            }
        },
        onFreeze = viewModel::freeze,
        onReverse = {
            if (host.selected?.hasSpeed() == true) {
                viewModel.reverse()
            } else {
                viewModel.say(EditorMessage.NotAvailable)
            }
        },
        onExtract = viewModel::extractAudio,
        onLinked = viewModel::toggleLinked,
        onTool = host::open,
        onLayers = { host.layersSheet = true },
        onCrop = { host.openLayers(LayerTab.Transform, true) },
        onDismissMessage = viewModel::dismissMessage,
        onKeyframe = {
            host.playing = false
            host.state.selectedClipId?.let(viewModel::toggleKeyframe)
        },
        onAddAdjustment = { host.whenNotRecording { viewModel.addAdjustment() } },
        onVoiceover = {
            host.playing = false
            viewModel.openVoiceover()
        },
        voiceover = VoiceoverActions(
            onRecord = pickers.record,
            onStop = viewModel::stopRecording,
            onDiscard = viewModel::discardRecording,
            onClose = viewModel::closeVoiceover,
        ),
        timeline = timelineActions(host, pickers),
    )
}

private fun timelineActions(host: EditorHost, pickers: EditorPickers): TimelineActions {
    val viewModel = host.viewModel
    return TimelineActions(
        onSeek = {
            host.whenNotRecording {
                host.playing = false
                viewModel.seek(it)
            }
        },
        onZoom = viewModel::zoom,
        onSelect = { id ->
            val from = host.lookFrom
            when {
                from == null -> host.whenNotRecording { viewModel.select(id) }
                id != null && id != from -> viewModel.edit(PasteLook(from, id))
            }
        },
        onMove = { id, start, target ->
            host.whenNotRecording { viewModel.move(id, start, target) }
        },
        onTrim = { id, edge, to -> host.whenNotRecording { viewModel.trim(id, edge, to) } },
        onMoveKeyframe = viewModel::moveKeyframe,
        onTransition = { fromClipId ->
            host.project?.cutAfter(fromClipId)?.let { host.openTransition(it) }
        },
        onAddMedia = pickers.visual,
        onMissing = { host.missingSheet = true },
    )
}
