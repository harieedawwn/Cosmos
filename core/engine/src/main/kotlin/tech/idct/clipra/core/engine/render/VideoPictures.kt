package tech.idct.clipra.core.engine.render

import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import androidx.annotation.OptIn
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.UnstableApi
import tech.idct.clipra.core.engine.media.StripStore
import tech.idct.clipra.core.engine.preview.WarmDecoders
import kotlin.math.roundToInt

/**
 * The pictures of the video clips of [timeline] for [LayerCompositor], from a decoder for each clip.
 * Use it on the GL thread. While [live] says that nothing plays, each decoder reads only as far as
 * the picture asked for.
 */
@OptIn(UnstableApi::class)
internal class VideoPictures(
    private val context: Context,
    private val timeline: RenderTimeline,
    private val listener: LayerCompositor.Listener?,
    private val live: LiveEdits?,
) {
    private val callbackThread = HandlerThread("clipra-frames").apply { start() }
    private val callbackHandler = Handler(callbackThread.looper)
    private val sources = HashMap<String, VideoFrameSource>()

    /** Reversed clips (#22) read back to front from their media, without a copy (#229). */
    private val reversedSources = HashMap<String, ReversedFrameSource>()

    /** Each clip's latest frame, copied out of its decoder's texture ([frame]). */
    private val copies = HashMap<String, FrameCopy>()
    private val strips = StripTextures()
    private val drawer = VideoFrameDrawer()
    private val toleranceUs = 500_000L / timeline.frameRate
    private val identity = GlUtil.create4x4IdentityMatrix()

    /** A clip's copied frame, and which of its decoder's frames it holds. */
    private class FrameCopy(val target: Target, var frames: Long = -1) {
        var shown: ClipFrame? = null
    }

    /** Has the decoders of all the clips at [timeUs] open and look for their frames side by side. */
    fun prepare(timeUs: Long) {
        for (layer in timeline.layers) {
            if (layer.hidden) continue
            for (clip in layer.clips) {
                val source = clip.source as? RenderSource.Video ?: continue
                if (!clip.isActiveAt(timeUs) || isReadBackwards(clip)) continue
                val video = sourceOf(clip, source)
                video.prepare(sourceTimeUs(clip, source, timeUs), toleranceUs, still())
            }
        }
    }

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

    private fun sourceOf(clip: RenderClip, source: RenderSource.Video) = sources.getOrPut(clip.id) {
        val copy = clip.reversedVideoPath.takeIf { isReversed(clip) }
        val mirrorUs = copy?.let { source.inPointUs + clip.sourceSpanUs }
        // The preview only: an export opens its own.
        val warm = if (live == null || copy != null) null else WarmDecoders.shared.take(source.path)
        VideoFrameSource(context, copy ?: source.path, callbackHandler, mirrorUs, false, warm)
    }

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
        val video = sourceOf(clip, source)
        val still = still()
        if (still != null && live?.scrubStrip == true) {
            standIn(clip, source, video, sourceTimeUs)?.let { return it }
        }
        if (!video.frameAt(sourceTimeUs, toleranceUs, still)) {
            listener?.onPictureMissing(clip.id)
            return null
        }
        val (width, height) = copySize(video)
        val copy = copies[clip.id]?.takeIf {
            it.target.width == width && it.target.height == height
        } ?: FrameCopy(Target.create(width, height)).also {
            copies.put(clip.id, it)?.target?.delete()
        }
        if (copy.frames != video.shownFrames) {
            GlUtil.focusFramebufferUsingCurrentContext(copy.target.fbo, width, height)
            drawer.draw(video)
            copy.frames = video.shownFrames
        }
        // The copy is made, so the decoder's next frame can be on its way meanwhile (#243).
        if (still == null) video.sendNext()
        return ClipFrame(
            copy.target.texture,
            identity,
            video.width,
            video.height,
            video.frameTimeUs,
        ).also { copy.shown = it }
    }

    /**
     * What shows the clip near [timeUs] without a wait, while its decoder looks for the real frame:
     * the filmstrip's picture, or the last real frame where that is nearer. Null when there is no
     * picture for it, and the real frame has to be waited for.
     */
    private fun standIn(
        clip: RenderClip,
        source: RenderSource.Video,
        video: VideoFrameSource,
        timeUs: Long,
    ): ClipFrame? {
        val strip = live?.strips?.invoke(source.path, timeUs) ?: return null
        val shown = copies[clip.id]?.shown
        if (!StripStore.standsIn(strip.timeUs, shown?.mediaUs, timeUs)) return shown
        return strips.frame(clip.id, strip, video.width, video.height)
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
        val video = reversedSources.getOrPut(clip.id) {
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

    /** Full size, up to twice the frame's longest side, so zooming in keeps its detail. */
    private fun copySize(video: VideoFrameSource): Pair<Int, Int> {
        val longest = 2f * maxOf(timeline.width, timeline.height)
        val scale = minOf(1f, longest / maxOf(video.width, video.height))
        return maxOf(2, (video.width * scale).roundToInt()) to
            maxOf(2, (video.height * scale).roundToInt())
    }

    /** Lets go of the decoders of all clips but [active]. */
    fun keepOnly(active: Set<String>) {
        sources.keys.filter { it !in active }.forEach { sources.remove(it)?.release() }
        reversedSources.keys.filter { it !in active }.forEach {
            reversedSources.remove(it)?.release()
        }
        strips.keepOnly(active)
        copies.keys.filter { it !in active }.forEach { copies.remove(it)?.target?.delete() }
    }

    fun release() {
        keepOnly(emptySet())
        drawer.release()
        callbackThread.quitSafely()
    }
}
