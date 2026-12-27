package tech.idct.clipra.feature.editor

import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.ShapeKind
import tech.idct.clipra.core.model.ShapeSpec
import tech.idct.clipra.core.model.TextColors
import tech.idct.clipra.core.model.TextFonts
import tech.idct.clipra.core.model.TextSpec
import tech.idct.clipra.core.model.edit.AddShape
import tech.idct.clipra.core.model.edit.AddText
import tech.idct.clipra.core.model.edit.EditCommand
import tech.idct.clipra.core.model.edit.randomId

// What the editor adds at the playhead. It is chosen at once, so its keyframe button and its
// petals are there without looking for it first.

/** Adds a [kind] of shape at the playhead, over everything, and chooses it. */
internal fun EditorViewModel.addShape(kind: ShapeKind): Boolean {
    val start = newStartUs() ?: return false
    val shape = ShapeSpec.new(kind)
    val clip = Clip(randomId(), ClipType.Shape, start, NEW_CLIP_US, shape = shape)
    return add(clip, AddShape(clip))
}

/**
 * Adds text saying [words] at the playhead, for three seconds, over the video, and chooses it;
 * returns its clip id, or null when it couldn't be added.
 */
internal fun EditorViewModel.addText(words: String): String? {
    val start = newStartUs() ?: return null
    val text = TextSpec(
        text = words,
        font = TextFonts.BRICOLAGE,
        weight = 800,
        size = 0.08f,
        color = TextColors.WHITE,
    )
    val clip = Clip(randomId(), ClipType.Text, start, NEW_CLIP_US, text = text)
    return clip.id.takeIf { add(clip, AddText(clip)) }
}

private fun EditorViewModel.newStartUs(): Long? =
    state.value.project?.let { state.value.playheadUs.coerceIn(0, maxOf(0, it.durationUs)) }

private fun EditorViewModel.add(clip: Clip, command: EditCommand): Boolean {
    edit(command)
    // The session has the edit at once; the state follows a moment later.
    if (!has(clip.id)) return false
    choose(clip.id)
    return true
}

/**
 * Which of the clips imported since [before] is chosen: the one at the playhead, or the last.
 * Videos that only make the main track longer choose nothing; the tools stay the project's.
 */
internal fun Project.addedSince(before: Project?, playheadUs: Long, onLayers: Boolean): String? {
    val old = before?.layers.orEmpty().flatMap { it.clips }.mapTo(HashSet()) { it.id }
    val added = layers.flatMap { it.clips }.filter { it.id !in old && it.type != ClipType.Audio }
    val clip = added.firstOrNull { it.contains(playheadUs) } ?: added.lastOrNull()
    return clip?.id?.takeIf { onLayers || clip.type == ClipType.Photo }
}

private const val NEW_CLIP_US = 3_000_000L
