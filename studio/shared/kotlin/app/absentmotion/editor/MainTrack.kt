package app.absentmotion.editor

import app.absentmotion.model.Layer
import app.absentmotion.model.MediaDeclaration
import app.absentmotion.model.Scene
import app.absentmotion.model.TimelineTracks
import app.absentmotion.model.isMainTrackCandidate
import app.absentmotion.model.trimmedTo
import app.absentmotion.model.withSplit

/**
 * Pure magnetic main-track edits on [Scene] for Cosmos Edit mode (docs/spec/product.md).
 *
 * Every function returns a new [Scene] so callers wrap one call in `state.edit { ... }`
 * for a single undo step. Works identically on scenes with or without the optional
 * `mainTrack` attribute by targeting the lowest visual track of [TimelineTracks.pack].
 */
object MainTrack {

    /** Ordered clips currently sitting on the main track (or matching [mainIds] when pinned). */
    fun clips(scene: Scene, mainIds: Set<Long>? = null): List<Layer> {
        val raw = if (mainIds != null) {
            scene.layers.filter { it.id in mainIds }
        } else {
            val packed = TimelineTracks.pack(scene)
            val row = packed.mainTrackRow() ?: return emptyList()
            packed.rows[row].layers.filter { it.isMainTrackCandidate }
        }
        return raw.sortedWith(compareBy({ it.startTime }, { it.id }))
    }

    /** True if [id] currently lives on the scene's main track. */
    fun contains(scene: Scene, id: Long): Boolean = clips(scene).any { it.id == id }

    /**
     * Inserts [layer] on the main track at [index] (or appended at the end when null),
     * closes all gaps from frame 0, and carries overlays above clips that shifted right.
     */
    fun insert(
        scene: Scene,
        layer: Layer,
        index: Int? = null,
        media: List<MediaDeclaration> = emptyList(),
        mainIds: Set<Long>? = null,
    ): Scene {
        val beforeClips = clips(scene, mainIds)
        val addedScene = scene.add(layer, media)
        val inserted = addedScene.layers.lastOrNull { l -> scene.layer(l.id) == null } ?: return scene
        val at = (index ?: beforeClips.size).coerceIn(0, beforeClips.size)
        val ordered = beforeClips.toMutableList().apply { add(at, inserted) }
        return packWithCarry(
            base = addedScene.withMainTrack(true),
            beforeClips = beforeClips,
            afterClips = ordered,
            trimmedId = null,
            trimStartDeltaMs = 0,
        )
    }

    /**
     * Deletes main-track clip [id], closes the gap by shifting subsequent clips left,
     * and carries overlays starting inside subsequent clips. Overlays starting inside
     * the deleted clip are kept in place (never silently dropped).
     */
    fun delete(scene: Scene, id: Long, mainIds: Set<Long>? = null): Scene {
        val beforeClips = clips(scene, mainIds)
        val target = beforeClips.firstOrNull { it.id == id } ?: return scene
        val remaining = beforeClips.filterNot { it.id == target.id }
        val removed = scene.remove(target.id)
        if (remaining.isEmpty()) return removed
        return packWithCarry(
            base = removed.withMainTrack(true),
            beforeClips = beforeClips,
            afterClips = remaining,
            trimmedId = null,
            trimStartDeltaMs = 0,
        )
    }

    /**
     * Trims the start edge of main-track clip [id] to [newStartFrame] (in current scene coordinates),
     * keeps at least 1 frame, pulls the clip flush against its predecessor, shifts following clips,
     * and carries overlays above.
     */
    fun trimStart(
        scene: Scene,
        id: Long,
        newStartFrame: Int,
        mediaMs: Int = Int.MAX_VALUE,
        mainIds: Set<Long>? = null,
    ): Scene {
        val beforeClips = clips(scene, mainIds)
        val idx = beforeClips.indexOfFirst { it.id == id }
        if (idx < 0) return scene
        val original = beforeClips[idx]
        val endFrame = scene.lastShownFrame(original.endTime)
        val minStartFrame = 0
        val clampedStartFrame = newStartFrame.coerceIn(minStartFrame, endFrame)
        val targetStartMs = scene.frameStart(clampedStartFrame)
        val trimmed = original.trimmedTo(targetStartMs, original.endTime, mediaMs)
        val ensured = if (scene.drawnFrames(trimmed.startTime, trimmed.endTime) < 1) {
            original.trimmedTo(scene.frameStart(endFrame), scene.frameEnd(endFrame), mediaMs)
        } else {
            trimmed
        }
        val trimStartDelta = ensured.startTime - original.startTime
        val updated = beforeClips.toMutableList().apply { this[idx] = ensured }
        return packWithCarry(
            base = scene.withMainTrack(true),
            beforeClips = beforeClips,
            afterClips = updated,
            trimmedId = id,
            trimStartDeltaMs = trimStartDelta,
        )
    }

    /**
     * Trims the end edge of main-track clip [id] to [newEndFrame] (inclusive),
     * keeps at least 1 frame, ripples following clips to close or open space cleanly,
     * and carries overlays above.
     */
    fun trimEnd(
        scene: Scene,
        id: Long,
        newEndFrame: Int,
        mediaMs: Int = Int.MAX_VALUE,
        mainIds: Set<Long>? = null,
    ): Scene {
        val beforeClips = clips(scene, mainIds)
        val idx = beforeClips.indexOfFirst { it.id == id }
        if (idx < 0) return scene
        val original = beforeClips[idx]
        val startFrame = scene.firstShownFrame(original.startTime)
        val clampedEndFrame = maxOf(startFrame, newEndFrame)
        val targetEndMs = scene.frameEnd(clampedEndFrame)
        val trimmed = original.trimmedTo(original.startTime, targetEndMs, mediaMs)
        val ensured = if (scene.drawnFrames(trimmed.startTime, trimmed.endTime) < 1) {
            original.trimmedTo(scene.frameStart(startFrame), scene.frameEnd(startFrame), mediaMs)
        } else {
            trimmed
        }
        val updated = beforeClips.toMutableList().apply { this[idx] = ensured }
        return packWithCarry(
            base = scene.withMainTrack(true),
            beforeClips = beforeClips,
            afterClips = updated,
            trimmedId = id,
            trimStartDeltaMs = 0,
        )
    }

    /**
     * Moves main-track clip [id] to slot [targetIndex] in the sequence, re-packs all clips
     * with zero gaps or overlaps, and carries each clip's attached overlays with it.
     */
    fun move(
        scene: Scene,
        id: Long,
        targetIndex: Int,
        mainIds: Set<Long>? = null,
    ): Scene {
        val beforeClips = clips(scene, mainIds)
        val from = beforeClips.indexOfFirst { it.id == id }
        if (from < 0) return scene
        val to = targetIndex.coerceIn(0, beforeClips.lastIndex)
        if (from == to) return closeGaps(scene, mainIds)
        val reordered = beforeClips.toMutableList()
        val moving = reordered.removeAt(from)
        reordered.add(to, moving)
        return packWithCarry(
            base = scene.withMainTrack(true),
            beforeClips = beforeClips,
            afterClips = reordered,
            trimmedId = null,
            trimStartDeltaMs = 0,
        )
    }

    /** Splits main-track clip [id] at [frame] using [Scene.withSplit] and ensures no gap remains. */
    fun split(
        scene: Scene,
        id: Long,
        frame: Int,
        newId: Long = Layer.newId(),
        mainIds: Set<Long>? = null,
    ): Scene {
        val beforeClips = clips(scene, mainIds)
        val target = beforeClips.firstOrNull { it.id == id } ?: return scene
        val splitScene = scene.withSplit(target, frame, newId) ?: return scene
        val nextIds = beforeClips.mapTo(HashSet()) { it.id }.apply { add(newId) }
        return closeGaps(splitScene.withMainTrack(true), nextIds)
    }

    /** Closes any gaps or overlaps between main-track clips starting from frame 0, carrying overlays. */
    fun closeGaps(scene: Scene, mainIds: Set<Long>? = null): Scene {
        val beforeClips = clips(scene, mainIds)
        if (beforeClips.isEmpty()) return scene
        return packWithCarry(
            base = scene.withMainTrack(true),
            beforeClips = beforeClips,
            afterClips = beforeClips,
            trimmedId = null,
            trimStartDeltaMs = 0,
        )
    }

    /**
     * Cuts/trims each main-track clip to end on the next selected beat (every [everyBeats] beats
     * from [beatTimesMs]), closing gaps so cuts march directly along the rhythm.
     */
    fun cutOnBeats(
        scene: Scene,
        beatTimesMs: List<Double>,
        everyBeats: Int,
        mainIds: Set<Long>? = null,
    ): Scene {
        val beforeClips = clips(scene, mainIds)
        if (beforeClips.isEmpty()) return scene
        val step = everyBeats.coerceAtLeast(1)
        val selectedFrames = beatTimesMs
            .filter { it.isFinite() && it >= 0.0 }
            .sorted()
            .filterIndexed { i, _ -> i % step == 0 }
            .map { scene.frameAt(it.toInt()) }
            .filter { it > 0 }
            .distinct()
            .sorted()
        if (selectedFrames.isEmpty()) return closeGaps(scene, mainIds)

        var cursorFrame = 0
        var beatIdx = 0
        val updated = ArrayList<Layer>(beforeClips.size)
        for (clip in beforeClips) {
            while (beatIdx < selectedFrames.size && selectedFrames[beatIdx] <= cursorFrame) {
                beatIdx++
            }
            val naturalFrames = maxOf(1, scene.drawnFrames(clip.startTime, clip.endTime))
            val nextBeat = selectedFrames.getOrNull(beatIdx)
            val cutFrames = if (nextBeat != null) {
                val targetFrames = (nextBeat - cursorFrame).coerceAtLeast(1)
                if (clip.mediaFill?.video == true && clip.node["loop"] != "true") {
                    minOf(targetFrames, naturalFrames)
                } else {
                    targetFrames
                }
            } else {
                naturalFrames
            }
            val newEndMs = clip.startTime + (scene.frameEnd(cursorFrame + cutFrames - 1) - scene.frameStart(cursorFrame))
            val mediaMs = clip.mediaFill?.let { scene.media(it.uri)?.duration?.div(1000L)?.toInt() } ?: Int.MAX_VALUE
            val cut = if (cutFrames != naturalFrames) {
                clip.trimmedTo(clip.startTime, newEndMs, mediaMs)
            } else {
                clip
            }
            updated += cut
            cursorFrame += maxOf(1, scene.drawnFrames(cut.startTime, cut.endTime))
            if (nextBeat != null) beatIdx++
        }
        return packWithCarry(
            base = scene.withMainTrack(true),
            beforeClips = beforeClips,
            afterClips = updated,
            trimmedId = null,
            trimStartDeltaMs = 0,
        )
    }

    /** Computes preview horizontal shifts (in ms) for non-moving main clips during a drag. */
    fun previewOffsetsMs(
        clips: List<Layer>,
        movingId: Long,
        targetIndex: Int,
        scene: Scene,
    ): Map<Long, Float> {
        val from = clips.indexOfFirst { it.id == movingId }
        if (from < 0) return emptyMap()
        val to = targetIndex.coerceIn(0, clips.lastIndex)
        if (from == to) return emptyMap()
        val reordered = clips.toMutableList()
        val moving = reordered.removeAt(from)
        reordered.add(to, moving)
        var cursorFrame = 0
        val out = HashMap<Long, Float>(clips.size)
        for (clip in reordered) {
            val count = maxOf(1, scene.drawnFrames(clip.startTime, clip.endTime))
            val targetStartMs = scene.frameStart(cursorFrame)
            if (clip.id != movingId) {
                out[clip.id] = (targetStartMs - clip.startTime).toFloat()
            }
            cursorFrame += count
        }
        return out
    }

    private fun packWithCarry(
        base: Scene,
        beforeClips: List<Layer>,
        afterClips: List<Layer>,
        trimmedId: Long?,
        trimStartDeltaMs: Int,
    ): Scene {
        val beforeById = beforeClips.associateBy { it.id }
        val mainIdSet = afterClips.mapTo(HashSet()) { it.id }

        // Pack main-track clips flush starting at frame 0 using exact frame boundaries.
        var cursorFrame = 0
        val packedMain = ArrayList<Layer>(afterClips.size)
        val afterById = HashMap<Long, Layer>(afterClips.size)
        for (clip in afterClips) {
            val count = maxOf(1, base.drawnFrames(clip.startTime, clip.endTime))
            val newStart = base.frameStart(cursorFrame)
            val newEnd = base.frameEnd(cursorFrame + count - 1)
            val placed = clip.copy(node = clip.node.with("startTime", "$newStart").with("endTime", "$newEnd"))
            packedMain += placed
            afterById[placed.id] = placed
            cursorFrame += count
        }

        // Carry overlays (titles & layers above the main track) whose start sits inside a clip.
        val overlays = ArrayList<Layer>()
        for (layer in base.layers) {
            if (layer.id in mainIdSet) continue
            val isCarryable = layer.kind != "audio" && layer.kind != "camera" && layer.kind != "light"
            if (!isCarryable) {
                overlays += layer
                continue
            }
            val owner = beforeClips.firstOrNull { layer.startTime in it.startTime..it.endTime }
            val nextOwner = owner?.let { afterById[it.id] }
            if (owner == null || nextOwner == null) {
                overlays += layer
                continue
            }
            val shifted = if (owner.id == trimmedId) {
                val movedStart = (layer.startTime - owner.startTime - trimStartDeltaMs + nextOwner.startTime)
                    .coerceIn(nextOwner.startTime, nextOwner.endTime)
                val delta = movedStart - layer.startTime
                if (delta == 0) layer else base.movedClip(layer, movedStart)
            } else {
                val delta = nextOwner.startTime - owner.startTime
                val newStart = (layer.startTime + delta).coerceAtLeast(0)
                if (newStart == layer.startTime) layer else base.movedClip(layer, newStart)
            }
            overlays += shifted
        }

        // Keep main clips at the bottom of z-order so TimelineTracks.pack keeps them on the main row.
        val existingMainIds = beforeById.keys
        val orderedLayers = packedMain + overlays.filterNot { it.id in existingMainIds }
        return base.withLayers(orderedLayers)
    }
}
