package tech.idct.clipra.core.engine.render

import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.UnstableApi
import tech.idct.clipra.core.engine.preview.PreviewMeter
import tech.idct.clipra.core.engine.preview.PreviewTuning
import tech.idct.clipra.core.engine.preview.WarmDecoders
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The pictures of the video clips of [timeline] for [LayerCompositor]. The preview's decoders
 * outlive their clips ([DecoderPool]) and are open before a cut; the export opens one for each clip.
 * Use it on the GL thread. While [live] says that nothing plays, each decoder reads only as far as
 * the picture asked for.
 */
@OptIn(UnstableApi::class)
internal class VideoPictures(
    private val context: Context,
    /** An edit gives another one, of the same size and frame rate. */
    var timeline: RenderTimeline,
    private val listener: LayerCompositor.Listener?,
    private val live: LiveEdits?,
) {
    private val callbackThread = HandlerThread("clipra-frames").apply { start() }
    private val callbackHandler = Handler(callbackThread.looper)

    /** Opens decoders ahead and lets go of them, one after the other, so that room comes first. */
    private val later = lazy { Executors.newSingleThreadExecutor { Thread(it, "clipra-reels") } }
    private val reels = DecoderPool<Reel>(Reel::placeUs) {
        // An export has all the time, and gives its decoders back at once.
        it.release(if (live == null) null else later.value)
    }

    /** How often in a row each clip's decoder died. */
    private val died = HashMap<String, Int>()

    /** Reversed clips (#22) read back to front from their media, without a copy (#229). */
    private val reversedSources = HashMap<String, ReversedFrameSource>()

    /** The file each clip in [reversedSources] reads: an edit may give it another. */
    private val reversedPaths = HashMap<String, String>()
    private val drawer = VideoFrameDrawer()
    private val toleranceUs = 500_000L / timeline.frameRate
    private val identity = GlUtil.create4x4IdentityMatrix()

    /** Has the decoders of all the clips at [timeUs] open and look for their frames side by side. */
    fun prepare(timeUs: Long) {
        val shown = timeline.layers.flatMap { ComingUp.showing(it, timeUs) }
            .filter { it.source is RenderSource.Video && !isReadBackwards(it) }
        val coming = if (plays) {
            ComingUp.after(timeline, timeUs, PreviewTuning.LOOK_AHEAD_US)
                .filterNot { isReadBackwards(it.clip) }
        } else {
            emptyList()
        }
        val playing = shown.mapTo(HashSet()) { it.id }
        reels.park(playing + coming.map { it.clip.id })
        for (clip in shown) {
            val source = clip.source as RenderSource.Video
            replacing(clip) {
                val reel = reelOf(clip, source, sourceTimeUs(clip, source, timeUs), playing)
                if (reel.isOpen || !plays) {
                    val sourceTimeUs = sourceTimeUs(clip, source, timeUs)
                    reel.video().prepare(sourceTimeUs, toleranceUs, still(), waits = !plays)
                }
            }
        }
        coming.forEach(::getReady)
        if (live?.playing == false) reels.makeRoom(playing.size + PreviewTuning.PARKED_STILL + 1)
    }

    /**
     * Has the decoder of a clip that shows soon at its first frame by then, as far as the phone
     * has decoders to spare: those of the clips on screen are never taken.
     */
    private fun getReady(next: ComingUp.Next) {
        val clip = next.clip
        val source = clip.source as RenderSource.Video
        val file = fileOf(clip, source)
        val fromUs = sourceTimeUs(clip, source, next.fromUs)
        try {
            reels.of(clip.id, file)?.let { return it.settle() }
            reels.take(clip.id, file, fromUs)?.let {
                return it.video().getReady(fromUs, toleranceUs)
            }
            if (!reels.makeRoom(decodersAtOnce)) return
            val reel = if (file.mirrorUs == null) {
                ahead(file, fromUs)
            } else {
                Reel.now(null) { open(file, it) }
                    .also { it.video().getReady(fromUs, toleranceUs) }
            }
            reels.put(clip.id, file, reel)
        } catch (e: Exception) {
            // It opens again when it shows, and says then what is wrong.
            Log.w("VideoPictures", "A video could not be opened ahead", e)
            reels.drop(clip.id)
        }
    }

    /**
     * Runs [use], and again with a new decoder when the clip's own died: the other clips go on.
     * An export, and a clip whose decoders keep dying, fail.
     */
    private fun <T> replacing(clip: RenderClip, use: () -> T): T {
        while (true) {
            try {
                return use()
            } catch (e: Exception) {
                val times = (died[clip.id] ?: 0) + 1
                died[clip.id] = times
                if (live == null || times > PreviewTuning.REPLACED_MOST) throw e
                Log.w("VideoPictures", "A decoder died and is replaced", e)
                reels.drop(clip.id)
                // Again: perhaps the phone has too many open. The parked ones hold the picture
                // that stays meanwhile, so not at once.
                if (times > 1) reels.dropParked()
            }
        }
    }

    /** The preview plays: a clip whose decoder is late never holds the others up. */
    private val plays: Boolean get() = live?.playing == true

    /** How the picture is looked for while nothing plays; null while playing and exporting. */
    private fun still(): Still? = when {
        live == null || live.playing -> null
        live.scrubNear -> Still.Near
        else -> Still.Exact
    }

    /**
     * Where [clip]'s media is at [timeUs]. In a transition the clip runs on past its end or
     * starts early; outside the file the nearest frame holds.
     */
    private fun sourceTimeUs(clip: RenderClip, source: RenderSource.Video, timeUs: Long): Long {
        val frameUs = 1_000_000L / timeline.frameRate
        return (source.inPointUs + clip.sourceOffsetAt(timeUs))
            .coerceIn(0, maxOf(0, source.durationUs - frameUs))
    }

    private fun isReversed(clip: RenderClip) =
        clip.speed.reverse && (clip.speed.rate > 0 || clip.speed.ramp != null)

    // A reversed clip (#22) plays its copy laid out back to front forwards once it is made
    // (the preview, #229), and its media back to front until then and in the export.
    private fun isReadBackwards(clip: RenderClip) =
        isReversed(clip) && clip.reversedVideoPath == null

    private fun fileOf(clip: RenderClip, source: RenderSource.Video): DecoderPool.Source {
        val copy = clip.reversedVideoPath.takeIf { isReversed(clip) }
            ?: return DecoderPool.Source(source.path)
        return DecoderPool.Source(copy, source.inPointUs + clip.sourceSpanUs)
    }

    /** The decoder of a clip on screen: its own, a parked one of its file, or a new one. */
    private fun reelOf(
        clip: RenderClip,
        source: RenderSource.Video,
        sourceTimeUs: Long,
        playing: Set<String>? = null,
    ): Reel {
        val file = fileOf(clip, source)
        reels.of(clip.id, file)?.let { return it }
        // The preview only: an export opens each clip's own.
        if (live != null) {
            reels.take(clip.id, file, sourceTimeUs)?.let { return it }
            reels.makeRoom(decodersAtOnce, playing)
            if (live.playing) PreviewMeter.decoderLate()
        }
        val warm = if (live == null || file.mirrorUs != null) {
            null
        } else {
            WarmDecoders.shared.take(file.path)
        }
        // While playing, the others don't wait for the file to be read either.
        val reel = if (plays && warm == null && file.mirrorUs == null) {
            ahead(file, sourceTimeUs)
        } else {
            Reel.now(warm) { open(file, it) }
        }
        reels.put(clip.id, file, reel)
        return reel
    }

    private fun ahead(file: DecoderPool.Source, sourceTimeUs: Long) =
        Reel.ahead(context, file.path, sourceTimeUs, toleranceUs, later.value) { open(file, it) }

    private fun open(file: DecoderPool.Source, warm: WarmVideo?) =
        VideoFrameSource(context, file.path, callbackHandler, file.mirrorUs, false, warm)

    /**
     * The clip's frame at [timeUs], from a copy made as each frame comes out of its decoder, as
     * Media3 copies its inputs. A decoder's texture is only safe to read until another decoder
     * shows a frame: a frame held meanwhile (a clip past its media in a transition, a slowed
     * clip, a lower frame rate than the project's) showed the other decoder's picture on the
     * emulator, and a dissolve across such a cut came out as a hard cut.
     */
    fun frame(clip: RenderClip, source: RenderSource.Video, timeUs: Long): ClipFrame? {
        val sourceTimeUs = sourceTimeUs(clip, source, timeUs)
        if (isReadBackwards(clip)) return reversedFrame(clip, source, sourceTimeUs)
        val still = still()
        var held: ClipFrame? = null
        val reel = replacing(clip) {
            val reel = reelOf(clip, source, sourceTimeUs)
            // Looked up last: making room for a decoder can take the picture before away.
            held = if (plays) heldFor(clip) else null
            // With nothing to show meanwhile there is nothing for it but to wait.
            val waits = !plays || (held == null && reel.copy == null)
            val hasFrame = (waits || reel.isOpen) &&
                reel.video().frameAt(sourceTimeUs, toleranceUs, still, waits)
            if (reel.isOpen && reel.video().startsAfter(sourceTimeUs, toleranceUs)) held = null
            reel.takeIf { hasFrame }
        }
        if (reel == null) {
            held?.let {
                listener?.onPictureLate(clip.id)
                return it
            }
            listener?.onPictureMissing(clip.id)
            return null
        }
        died.remove(clip.id)
        val video = reel.video()
        if (plays && abs(sourceTimeUs - video.frameTimeUs) > PreviewTuning.LATE_US) {
            listener?.onPictureLate(clip.id)
        }
        val (width, height) = copySize(video)
        val copy = reel.copied(width, height, drawer::draw)
        // The copy is made, so the decoder's next frame can be on its way meanwhile (#243).
        if (still == null) video.sendNext()
        return ClipFrame(
            copy.texture,
            identity,
            video.width,
            video.height,
            video.frameTimeUs,
        )
    }

    /**
     * A reversed clip's frame at [sourceTimeUs], read back to front from its media. The kept
     * frames are copies already, each the compositor's own until the clip's next frame.
     */
    private fun reversedFrame(
        clip: RenderClip,
        source: RenderSource.Video,
        sourceTimeUs: Long,
    ): ClipFrame? {
        val longest = maxOf(timeline.width, timeline.height)
        if (reversedPaths.put(clip.id, source.path) != source.path) {
            reversedSources.remove(clip.id)?.release()
        }
        val video = reversedSources.getOrPut(clip.id) {
            if (plays) PreviewMeter.decoderLate()
            // As large as the copies of clips playing forwards, memory allowing.
            ReversedFrameSource(context, source.path, callbackHandler, 2 * longest, longest)
        }
        if (!video.frameAt(sourceTimeUs, toleranceUs)) return null
        return ClipFrame(
            video.textureId,
            identity,
            video.width,
            video.height,
            video.frameTimeUs,
        )
    }

    /**
     * The last picture of the clip that [clip] follows on its layer, to stay a moment longer while
     * the decoder of [clip] has none yet.
     */
    private fun heldFor(clip: RenderClip): ClipFrame? {
        val layer = timeline.layers.firstOrNull { layer -> layer.clips.any { it.id == clip.id } }
        val before = layer?.clips?.firstOrNull { it.endUs == clip.startUs } ?: return null
        val reel = reels.leftBy(before.id) ?: return null
        val copy = reel.copy ?: return null
        val video = reel.video()
        return ClipFrame(copy.texture, identity, video.width, video.height, video.frameTimeUs)
    }

    /** Full size, up to twice the frame's longest side, so zooming in keeps its detail. */
    private fun copySize(video: VideoFrameSource): Pair<Int, Int> {
        val longest = 2f * maxOf(timeline.width, timeline.height)
        val scale = minOf(1f, longest / maxOf(video.width, video.height))
        return maxOf(2, (video.width * scale).roundToInt()) to
            maxOf(2, (video.height * scale).roundToInt())
    }

    /**
     * Lets go of what clips that aren't [active] any more had open. The preview keeps their
     * decoders, for the clip that comes next ([prepare]).
     */
    fun keepOnly(active: Set<String>) {
        if (live == null) {
            reels.park(active)
            reels.dropParked()
        }
        reversedSources.keys.filter { it !in active }.forEach {
            reversedSources.remove(it)?.release()
            reversedPaths.remove(it)
        }
    }

    fun release() {
        reels.clear().forEach { it.release(null) }
        keepOnly(emptySet())
        if (later.isInitialized()) later.value.shutdown()
        drawer.release()
        callbackThread.quitSafely()
    }
}
