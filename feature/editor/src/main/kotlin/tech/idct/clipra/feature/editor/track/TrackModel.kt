package tech.idct.clipra.feature.editor.track

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Layer
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.cuts
import tech.idct.clipra.core.model.edit.MIN_CLIP_US
import tech.idct.clipra.core.model.keyframeTimes
import tech.idct.clipra.core.model.transitionOn

/** What a row of the phone's timeline is; it decides where the row stands and how tall it is. */
enum class RowKind(val height: Float) {
    Words(30f),
    Picture(30f),
    Main(52f),
    Sound(30f),
}

/** One layer on the timeline, [top] dp under the ruler. The main track is there even when empty. */
@Immutable
class TrackRow(
    val kind: RowKind,
    val layer: Layer?,
    val number: Int,
    val top: Float,
    val clips: List<TrackClip>,
    val height: Float = kind.height,
) {
    val bottom: Float get() = top + height
    val locked: Boolean get() = layer?.locked == true

    /** Hidden, or muted for a sound: drawn faint. */
    val faint: Boolean
        get() = layer != null && (layer.hidden || (kind == RowKind.Sound && layer.muted))
}

/** One clip on a row, with everything the drawing needs worked out before the finger moves. */
@Stable
class TrackClip(
    val clip: Clip,
    val row: Int,
    val label: String,
    val missing: Boolean,
    val previewOnly: Boolean,
    val beatsUs: LongArray,
    /** Its keyframes, on the timeline. */
    val keyframesUs: LongArray,
    /** A transition joins it to the clip after it. */
    val transition: Boolean,
    /** The earliest start and the latest end a trim can give it. */
    val earliestUs: Long,
    val latestUs: Long,
) {
    val id: String get() = clip.id
}

/** The timeline's rows, from top to bottom, made again only when the project changes. */
@Immutable
class TrackModel(
    val project: Project,
    val rows: List<TrackRow>,
    val look: TrackLook = TrackLook.Tracks,
) {
    val clips: List<TrackClip> = rows.flatMap { it.clips }

    /** The height of all rows, in dp. */
    val height: Float = rows.lastOrNull()?.bottom ?: 0f
    val main: TrackRow? = rows.firstOrNull { it.kind == RowKind.Main }

    fun clip(id: String?): TrackClip? = clips.firstOrNull { it.id == id }

    fun rowAt(y: Float): TrackRow? = rows.firstOrNull { y >= it.top && y < it.bottom + ROW_GAP }

    companion object {
        const val RULER = 24f
        const val ROW_GAP = 8f

        /**
         * The rows of [project]: what lies over the main track above it, the highest first; then
         * the main track; then the sounds. As [TrackLook.Layers], every layer in its order, and
         * as [TrackLook.Strip], only the clip [only]. [names] says what is written on a clip.
         */
        fun of(
            project: Project,
            missing: Set<String> = emptySet(),
            previewOnly: Set<String> = emptySet(),
            beats: Map<String, List<Long>> = emptyMap(),
            look: TrackLook = TrackLook.Tracks,
            only: String? = null,
            /** How much taller or lower than usual the rows are. */
            scale: Float = 1f,
            names: (Clip) -> String = { it.text?.text.orEmpty() },
        ): TrackModel {
            val main = project.mainTrack
            val numbered = project.layers.withIndex().toList()
            val sounds = numbered.filter { it.value.id != main?.id && it.value.isSound }
            val over = numbered.filter {
                it.value.id != main?.id && !it.value.isSound && it.value.clips.isNotEmpty()
            }
            val joined = project.cuts().filter { project.transitionOn(it) != null }
                .map { it.from.id }.toSet()
            val rows = ArrayList<TrackRow>()
            var top = 0f
            val add = { kind: RowKind, layer: Layer?, number: Int ->
                val clips = layer?.clips.orEmpty().filter {
                    look != TrackLook.Strip || it.id == only
                }.map { clip ->
                    val media = clip.source?.mediaId
                    val room = trimRoom(project, layer!!, clip, kind == RowKind.Main)
                    TrackClip(
                        clip = clip,
                        row = rows.size,
                        label = names(clip),
                        missing = media in missing,
                        previewOnly = media in previewOnly,
                        beatsUs = beats[clip.id].orEmpty().toLongArray(),
                        keyframesUs = clip.keyframeTimes.filter { it in 0..clip.durationUs }
                            .map { it + clip.startUs }.toLongArray(),
                        transition = clip.id in joined,
                        earliestUs = room.first,
                        latestUs = room.last,
                    )
                }
                val row = TrackRow(
                    kind,
                    layer,
                    number,
                    top,
                    clips,
                    (look.height ?: kind.height) * scale,
                )
                rows += row
                top = row.bottom + ROW_GAP
            }
            val kindOf = { layer: Layer ->
                when {
                    layer.id == main?.id -> RowKind.Main
                    layer.isSound -> RowKind.Sound
                    layer.clips.any { it.isPicture } -> RowKind.Picture
                    else -> RowKind.Words
                }
            }
            if (look != TrackLook.Tracks) {
                numbered.reversed().filter { (_, layer) ->
                    if (look == TrackLook.Strip) {
                        layer.clips.any { it.id == only }
                    } else {
                        layer.clips.isNotEmpty()
                    }
                }.forEach { (index, layer) -> add(kindOf(layer), layer, index + 1) }
                return TrackModel(project, rows, look)
            }
            over.reversed().forEach { (index, layer) -> add(kindOf(layer), layer, index + 1) }
            add(RowKind.Main, main, project.layers.indexOf(main) + 1)
            sounds.forEach { (index, layer) -> add(RowKind.Sound, layer, index + 1) }
            return TrackModel(project, rows)
        }
    }
}

/**
 * How far the edges of [clip] can go: to the ends of its media, and to its neighbours, except on
 * the main track, where these make room.
 */
private fun trimRoom(project: Project, layer: Layer, clip: Clip, main: Boolean): LongRange {
    val before = layer.clips.filter { it.endUs <= clip.startUs }.maxOfOrNull { it.endUs } ?: 0L
    val after = layer.clips.filter { it.startUs >= clip.endUs }.minOfOrNull { it.startUs }
    val (mediaBefore, mediaAfter) = mediaRoom(project, clip)
    // The first clip of the main track can still get its beginning back.
    val first = if (main) Long.MIN_VALUE / 4 else before
    val last = if (main || after == null) Long.MAX_VALUE / 4 else after
    return maxOf(first, clip.startUs - mediaBefore)..minOf(last, clip.endUs + mediaAfter)
}

/** The media left before and after what [clip] plays, in timeline time. */
private fun mediaRoom(project: Project, clip: Clip): Pair<Long, Long> {
    val free = Long.MAX_VALUE / 4
    val source = clip.source ?: return free to free
    val asset = project.asset(source.mediaId) ?: return 0L to 0L
    if (clip.type == ClipType.Photo) return free to free
    // A held frame lasts as long as it likes; a ramp is as long as its media makes it.
    if (clip.speed.ramp != null) return 0L to 0L
    if (clip.speed.rate <= 0) return free to free
    val before = (source.inPointUs / clip.speed.rate).toLong()
    val after = ((asset.durationUs - source.outPointUs) / clip.speed.rate).toLong()
    return if (clip.speed.reverse) after to before else before to after
}

/** The time a trim may really give an edge of the clip. */
fun TrackClip.trimStart(wantedUs: Long): Long =
    wantedUs.coerceIn(earliestUs, maxOf(earliestUs, clip.endUs - MIN_CLIP_US))

fun TrackClip.trimEnd(wantedUs: Long): Long =
    wantedUs.coerceIn(minOf(clip.startUs + MIN_CLIP_US, latestUs), latestUs)
