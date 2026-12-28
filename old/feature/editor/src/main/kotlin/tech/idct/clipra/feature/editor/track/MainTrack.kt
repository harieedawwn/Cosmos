package tech.idct.clipra.feature.editor.track

import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Layer
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.edit.Edge
import tech.idct.clipra.core.model.edit.EditCommand
import tech.idct.clipra.core.model.edit.EditRejected
import tech.idct.clipra.core.model.edit.LayerTarget
import tech.idct.clipra.core.model.edit.MoveClip
import tech.idct.clipra.core.model.edit.TrimClip
import tech.idct.clipra.core.model.edit.linkedChain
import tech.idct.clipra.core.model.edit.randomId

// The main track: the lowest layer that holds no sounds, whose videos and photos follow each other without a gap.
// What is linked to a clip on it (a caption, a detached sound) goes along in time.

/** The main track, or null when only sounds and words are there. */
val Project.mainTrack: Layer?
    get() = layers.firstOrNull { !it.isSound }?.takeIf { layer ->
        layer.clips.isEmpty() || layer.clips.any { it.isPicture }
    }

/** A video or a photo: what the main track is made of. */
val Clip.isPicture: Boolean get() = type == ClipType.Video || type == ClipType.Photo

/** Every clip here is a sound. */
val Layer.isSound: Boolean get() = clips.isNotEmpty() && clips.all { it.type == ClipType.Audio }

/**
 * Moves an edge of [clipId] to [toUs]. On the main track the clip keeps its place and the ones
 * after it close up, or make room; elsewhere it is a plain trim.
 */
class TrimOnTrack(private val clipId: String, private val edge: Edge, private val toUs: Long) :
    EditCommand {
    override fun apply(project: Project): Project {
        val (layer, clip) = project.findClip(clipId)
            ?: throw EditRejected(EditRejected.Reason.ClipNotFound)
        if (layer.id != project.mainTrack?.id) return TrimClip(clipId, edge, toUs).apply(project)
        val longer = if (edge == Edge.End) toUs - clip.endUs else clip.startUs - toUs
        val after = layer.clips.filter { it.startUs >= clip.endUs }.map { it.id }.toSet()
        if (edge == Edge.End) {
            val later = after + after.flatMap { project.linkedChain(it) } - clipId
            return if (longer > 0) {
                TrimClip(clipId, edge, toUs).apply(project.shifted(later, longer))
            } else {
                TrimClip(clipId, edge, toUs).apply(project).shifted(later, longer)
            }
        }
        // The start stays where it was: what changes is where the clip's picture begins, so
        // everything from there on moves instead.
        val all = after + clipId
        val moving = all + all.flatMap { project.linkedChain(it) }
        return if (longer > 0) {
            TrimClip(clipId, edge, clip.startUs).apply(project.shifted(moving, longer))
        } else {
            TrimClip(clipId, edge, toUs).apply(project).shifted(moving, longer)
        }
    }
}

/**
 * Drops [clipId] at [startUs] on [target]. A picture dropped on the main track goes between the
 * clips there, and one taken from it leaves no gap. Elsewhere, where another clip is in the way,
 * the dropped one gets a new layer on top.
 */
class MoveOnTrack(
    private val clipId: String,
    private val startUs: Long,
    private val target: LayerTarget,
    private val newId: () -> String = ::randomId,
) : EditCommand {
    override fun apply(project: Project): Project {
        val (from, clip) = project.findClip(clipId)
            ?: throw EditRejected(EditRejected.Reason.ClipNotFound)
        val main = project.mainTrack
        val toMain = main != null && (target as? LayerTarget.Existing)?.layerId == main.id
        if (toMain && !clip.isPicture) throw EditRejected(EditRejected.Reason.WrongKind)
        if (main != null && toMain) return project.insertOnMain(from, main, clip)
        val moved = try {
            MoveClip(clipId, startUs, target).apply(project)
        } catch (refused: EditRejected) {
            if (refused.reason != EditRejected.Reason.Overlap) throw refused
            MoveClip(clipId, startUs, LayerTarget.NewOnTop(newId())).apply(project)
        }
        return if (from.id == main?.id) moved.closeUp(from.id) else moved
    }

    private fun Project.insertOnMain(from: Layer, main: Layer, clip: Clip): Project {
        if (from.locked || main.locked) throw EditRejected(EditRejected.Reason.LayerLocked)
        val others = main.clips.filter { it.id != clip.id }
        val index = insertIndex(others, leadingEdge(clip, startUs, from.id == main.id))
        val order = others.toMutableList().apply { add(index, clip) }
        val placed = copy(
            layers = layers.map { layer ->
                when (layer.id) {
                    main.id -> layer.copy(clips = order)
                    from.id -> layer.copy(clips = layer.clips.filter { it.id != clip.id })
                    else -> layer
                }
            },
        )
        return placed.layEndToEnd(main.id, order)
    }
}

/**
 * The edge of a moved clip that decides its place: the one it is moved with, so a long clip can
 * also go before or after a short one.
 */
internal fun leadingEdge(clip: Clip, startUs: Long, onMain: Boolean): Long =
    if (onMain && startUs > clip.startUs) startUs + clip.durationUs else startUs

/** Where a clip led by [edgeUs] goes among [clips]: before the first whose middle it is ahead of. */
fun insertIndex(clips: List<Clip>, edgeUs: Long): Int {
    val index = clips.indexOfFirst { edgeUs < it.startUs + it.durationUs / 2 }
    return if (index < 0) clips.size else index
}

private fun Project.closeUp(layerId: String): Project =
    layEndToEnd(layerId, layers.first { it.id == layerId }.clips)

/** Gives [order] its places on the layer, one after another from 0, each with what is linked. */
private fun Project.layEndToEnd(layerId: String, order: List<Clip>): Project {
    val shifts = HashMap<String, Long>()
    var at = 0L
    for (clip in order) {
        shifts[clip.id] = at - clip.startUs
        at += clip.durationUs
    }
    for (clip in order) {
        val shift = shifts.getValue(clip.id)
        for (id in linkedChain(clip.id)) shifts.putIfAbsent(id, shift)
    }
    return shifted(shifts)
}

private fun Project.shifted(ids: Set<String>, byUs: Long): Project =
    shifted(ids.associateWith { byUs })

/** Moves each clip by its own time, refusing overlaps, locked layers and a start before 0. */
private fun Project.shifted(shifts: Map<String, Long>): Project = copy(
    layers = layers.map { layer ->
        if (layer.clips.none { (shifts[it.id] ?: 0L) != 0L }) return@map layer
        if (layer.locked) throw EditRejected(EditRejected.Reason.LayerLocked)
        val moved = layer.clips
            .map { it.copy(startUs = it.startUs + (shifts[it.id] ?: 0L)) }
            .sortedBy { it.startUs }
        if (moved.first().startUs < 0) throw EditRejected(EditRejected.Reason.OutOfRange)
        if (moved.zipWithNext().any { (a, b) -> a.endUs > b.startUs }) {
            throw EditRejected(EditRejected.Reason.Overlap)
        }
        layer.copy(clips = moved)
    },
)
