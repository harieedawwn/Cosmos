package tech.idct.clipra.feature.editor.track

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import tech.idct.clipra.core.engine.media.MediaCache
import tech.idct.clipra.core.engine.media.StripStore
import tech.idct.clipra.core.engine.media.Waveform
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.mediaRangeOf
import tech.idct.clipra.core.model.mediaTimeAt
import tech.idct.clipra.feature.editor.timeline.FilmstripLoader
import tech.idct.clipra.feature.editor.timeline.WaveformLoader
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * The frames and sound waves drawn on clips. The drawing only looks up what is here already;
 * [load] brings what is in view, and [version] tells the drawing that something new came.
 */
@Stable
class TrackPictures(private val films: FilmstripLoader?, private val waves: WaveformLoader?) {
    var version by mutableIntStateOf(0)
        private set

    private val frames = HashMap<String, Array<ImageBitmap?>>()
    private val sounds = HashMap<String, Waveform>()
    private val tiles = HashMap<String, Tiles>()
    private val bars = HashMap<String, Bars>()

    /** Which second of its media each tile of a clip shows, at one zoom. */
    private class Tiles(val clip: Clip, val zoom: Float, val index: IntArray)

    /** How high the bars along a clip's sound stand, 0 to 1, at one zoom. */
    class Bars(val clip: Clip, val wave: Waveform, val zoom: Float, val heights: FloatArray)

    /** The frame for tile [tile] of [clip], or the nearest one before it that is there. */
    fun frame(clip: Clip, tile: Int, tileDp: Float, dpPerSecond: Float): ImageBitmap? {
        val media = clip.source?.mediaId ?: return null
        val loaded = frames[media] ?: return null
        if (clip.type == ClipType.Photo) return loaded[0]
        val index = tiles(clip, tileDp, dpPerSecond).index
        if (tile >= index.size) return null
        val wanted = index[tile].coerceIn(0, loaded.lastIndex)
        for (i in wanted downTo maxOf(0, wanted - NEAR)) loaded[i]?.let { return it }
        for (i in wanted + 1..minOf(loaded.lastIndex, wanted + NEAR)) loaded[i]?.let { return it }
        return null
    }

    private fun tiles(clip: Clip, tileDp: Float, dpPerSecond: Float): Tiles {
        tiles[clip.id]?.let { if (it.clip === clip && it.zoom == dpPerSecond) return it }
        val count = ceil(
            clip.durationUs / 1_000_000f * dpPerSecond / tileDp,
        ).toInt().coerceAtLeast(1)
        val index = IntArray(count) { i ->
            val at = ((i + 0.5f) * tileDp / dpPerSecond * 1_000_000).toLong()
            val media = clip.mediaTimeAt(at.coerceAtMost(clip.durationUs - 1))
                ?: clip.source?.inPointUs ?: 0L
            (media / MediaCache.FILMSTRIP_STEP_US).toInt()
        }
        return Tiles(clip, dpPerSecond, index).also { tiles[clip.id] = it }
    }

    /**
     * The bars of a clip's sound, one every [BAR_DP] dp at the returned zoom, which is near
     * [dpPerSecond] and changes in steps, so a pinch stretches them and works them out rarely.
     */
    fun bars(clip: Clip, dpPerSecond: Float): Bars? {
        val wave = sounds[clip.source?.mediaId ?: return null] ?: return null
        val step = (ln(dpPerSecond) / ln(ZOOM_STEP)).roundToInt()
        val zoom = ZOOM_STEP.pow(step)
        bars[clip.id]?.let {
            if (it.clip === clip && it.wave === wave && it.zoom == zoom) return it
        }
        val barUs = (BAR_DP / zoom * 1_000_000).toLong().coerceAtLeast(1)
        val heights = FloatArray((clip.durationUs / barUs).toInt() + 1) { i ->
            val media = clip.mediaRangeOf(i * barUs, (i + 1) * barUs)
            // A square root lifts quiet speech so it reads at a glance.
            sqrt(media?.let { wave.peakBetween(it.first, it.last) } ?: 0f)
        }
        return Bars(clip, wave, zoom, heights).also { bars[clip.id] = it }
    }

    /** Media whose old files were deleted is asked for again (ADR 0009). */
    fun forget() {
        frames.clear()
        sounds.clear()
        StripStore.shared.clear()
    }

    /** Brings what [model]'s clips show from [fromUs] to [toUs], the middle of the view first. */
    suspend fun load(model: TrackModel, fromUs: Long, toUs: Long) {
        val project = model.project
        val inView = model.clips.filter {
            it.clip.source != null && it.clip.startUs < toUs && it.clip.endUs > fromUs
        }
        for (track in inView) if (project.sounds(track.clip)) loadSound(project, track.clip)
        val middle = (fromUs + toUs) / 2
        val wanted = inView.filter { it.clip.isPicture }.flatMap { track ->
            val clip = track.clip
            val from = maxOf(fromUs, clip.startUs)
            val to = minOf(toUs, clip.endUs)
            (from until to step MediaCache.FILMSTRIP_STEP_US / 2).map { clip to it }
        }.sortedBy { abs(it.second - middle) }
        trim(project, wanted.mapTo(HashSet()) { it.first.source!!.mediaId })
        for ((clip, at) in wanted) loadFrame(project, clip, at)
    }

    private suspend fun loadSound(project: Project, clip: Clip) {
        val media = clip.source!!.mediaId
        if (media in sounds) return
        sounds[media] = waves?.waveform(project, media) ?: return
        version++
    }

    private suspend fun loadFrame(project: Project, clip: Clip, atUs: Long) {
        val films = films ?: return
        val media = clip.source!!.mediaId
        val asset = project.asset(media) ?: return
        val photo = clip.type == ClipType.Photo
        val slots = frames.getOrPut(media) {
            val seconds = if (photo) 0 else asset.durationUs / MediaCache.FILMSTRIP_STEP_US
            arrayOfNulls(seconds.toInt() + 1)
        }
        val time = clip.mediaTimeAt(atUs - clip.startUs) ?: clip.source!!.inPointUs
        val index = if (photo) 0 else (time / MediaCache.FILMSTRIP_STEP_US).toInt()
        if (index !in slots.indices || slots[index] != null) return
        slots[index] = if (photo) {
            films.thumbnail(project, media)
        } else {
            films.frame(project, media, index)
        } ?: return
        version++
    }

    /** Lets go of media that is not in view once there are many frames; the loader keeps some. */
    private fun trim(project: Project, inView: Set<String>) {
        val held = frames.values.sumOf { slots -> slots.count { it != null } }
        if (held > MAX_FRAMES) frames.keys.retainAll(inView)
        frames.keys.retainAll { project.asset(it) != null }
        val clips = project.layers.flatMapTo(HashSet()) { l -> l.clips.map { it.id } }
        tiles.keys.retainAll(clips)
        bars.keys.retainAll(clips)
    }

    companion object {
        const val BAR_DP = 5f
        private const val MAX_FRAMES = 300
        private const val NEAR = 6
        private const val ZOOM_STEP = 1.25f
    }
}

/** A clip whose own sound is worth drawing: a sound, and a video that came with one. */
private fun Project.sounds(clip: Clip): Boolean = clip.type == ClipType.Audio
