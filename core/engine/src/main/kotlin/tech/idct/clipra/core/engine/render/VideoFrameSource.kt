package tech.idct.clipra.core.engine.render

import android.content.Context
import android.graphics.SurfaceTexture
import android.media.MediaFormat
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.os.ConditionVariable
import android.os.Handler
import android.util.Log
import android.view.Surface
import androidx.annotation.OptIn
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.UnstableApi
import tech.idct.clipra.core.model.HdrSignal
import java.util.concurrent.Executor

/**
 * Decodes one video file into an external GL texture, frame by frame on demand. [frameAt] moves
 * the decoder to the last frame at or before a time and makes it current in [textureId]; ahead of
 * [fromUs] there is none. Create,
 * use and release it on the GL thread that owns the texture; [callbackHandler] receives the
 * frame-available callbacks on another thread.
 *
 * A copy of a stretch of media laid out back to front (`ReversedVideos`, #229) is read with
 * [mirrorUs], the media time the copy's start stands for: the copy's frame at t holds the media's
 * frame at [mirrorUs] - t. [frameAt] and [frameTimeUs] still speak in the media's time, and the
 * copy plays forwards while the media plays backwards.
 *
 * The decoder runs ahead on a thread of its own (#243): it reads the file and keeps up to
 * [FrameDecoder.LOOKAHEAD] decoded frames ready, so [frameAt] seldom waits for it. [sendNext] then sends the
 * frame after the one shown on to the texture's queue, so it has arrived when the next canvas
 * needs it. Feeding each decoder and waiting for each frame in turn, one layer after another on
 * the GL thread, took a Galaxy S9 at its idle clocks about 25 ms of every canvas of three
 * layers, most of a frame.
 */
@OptIn(UnstableApi::class)
internal class VideoFrameSource(
    context: Context,
    path: String,
    callbackHandler: Handler,
    private val mirrorUs: Long? = null,
    /** Without it the decoder opens meanwhile, and a failure to open comes with the first frame. */
    waits: Boolean = true,
    /** The same file opened beforehand, looking for its first frame; this owns it from here on. */
    warm: WarmVideo? = null,
) {
    val textureId: Int = if (warm == null) GlUtil.createExternalTexture() else adopt(warm)

    /** Maps unit quad coordinates to the texture, from [SurfaceTexture.getTransformMatrix]. */
    val textureMatrix = FloatArray(16).also { GlUtil.setToIdentity(it) }

    val width: Int
    val height: Int

    /** What the file's signal means when it is HDR (ADR 0009); null for SDR. */
    val hdr: HdrSignal?

    /** Where the file's picture starts, after its empty edit: it shows nothing before. */
    val fromUs: Long = warm?.fromUs ?: EditLists.of(context, path)?.pictureFromUs ?: 0

    /** The media time of the frame [textureId] shows. */
    val frameTimeUs: Long get() = mirrorUs?.let { it - shownTimeUs } ?: shownTimeUs

    /** How many frames [textureId] has shown; it changes with each new frame. */
    var shownFrames = 0L
        private set

    /**
     * How many frames the decoder has put out, shown or not: what reading the file cost. It
     * counts the frames decoded ahead too, up to [FrameDecoder.LOOKAHEAD] more than were asked for.
     */
    val decodedFrames: Long get() = decoder.decodedFrames

    private val frameAvailable = ConditionVariable()

    private val surfaceTexture = (warm?.surfaceTexture ?: SurfaceTexture(textureId)).apply {
        setOnFrameAvailableListener({ frameAvailable.open() }, callbackHandler)
    }
    private val surface = warm?.surface ?: Surface(surfaceTexture)

    private val decoder: FrameDecoder

    // The GL thread's own.
    private var shownTimeUs = 0L
    private var hasFrame = false
    private var needsSeek = true

    /** The time [prepare] had the decoder look for while nothing plays; null when it didn't. */
    private var chasing: Long? = warm?.sourceTimeUs
    private var chasingHow = Still.Exact

    /** The time the next [frameAt] probably asks for: a frame after the last one. */
    private var nextTargetUs = NONE

    /** The media time of the frame on its way to the texture, not made current yet, or [NONE]. */
    private var sentTimeUs = NONE

    /** Reading a copy back to front: the file time of the frame decoded before the one shown. */
    private var beforeShownUs = Long.MIN_VALUE

    /** The file time of the last frame taken from the decoder, shown or dropped. */
    private var lastDecodedUs = Long.MIN_VALUE

    init {
        // When this throws, nobody gets an object to release (#504).
        var made: FrameDecoder? = null
        try {
            decoder = (warm?.decoder ?: FrameDecoder(context, path, surface)).also { made = it }
            val format = decoder.format
            val rotation = format.getIntegerOrDefault(MediaFormat.KEY_ROTATION)
            val rawWidth = format.getInteger(MediaFormat.KEY_WIDTH)
            val rawHeight = format.getInteger(MediaFormat.KEY_HEIGHT)
            width = if (rotation % 180 == 0) rawWidth else rawHeight
            height = if (rotation % 180 == 0) rawHeight else rawWidth
            hdr = format.hdrSignal()
            if (waits) decoder.awaitOpen()
        } catch (e: Throwable) {
            close(made)
            throw e
        }
    }

    /**
     * Shows the last frame at or before [sourceTimeUs] (half a frame of tolerance). Returns false
     * while the source has no frame for that time yet. Seeks when the time goes backwards or
     * jumps more than a second ahead. With [still], nothing beyond that frame is decoded, and
     * [Still.Near] is content with the key frame before it when it has to seek. Without [waits]
     * a decoder that is late shows the newest frame it has, or the one before.
     */
    fun frameAt(
        sourceTimeUs: Long,
        toleranceUs: Long,
        still: Still? = null,
        waits: Boolean = true,
    ): Boolean {
        // In a copy laid out back to front, the media's last frame at or before a time is the
        // copy's first frame at or after the mirrored time. The copy's frame times are whole
        // microseconds of its own frame rate and its muxer's time scale, a few off the media's,
        // which would miss a frame that the media has exactly at the time.
        if (mirrorUs != null) {
            val fileTimeUs = mirrorUs - sourceTimeUs - toleranceUs - MIRROR_ROUNDING_US
            return frameFrom(fileTimeUs, toleranceUs, waits)
        }
        val target = sourceTimeUs + toleranceUs
        // What was cut off a late picture has times in the empty edit ahead of it (#450).
        if (target < fromUs) return false
        if (still != null) return chased(sourceTimeUs, toleranceUs, still)
        if (!waits && decoder.isLooking) return hasFrame
        if (chasing != null) takeOver()
        nextTargetUs = target + 2 * toleranceUs
        seekFor(sourceTimeUs, toleranceUs, waits)
        if (!waits && decoder.isLooking) return hasFrame
        decoder.awaitSeek()
        // The frame sent on is the next one. Once due it is shown, and a later one that is due
        // as well (the canvas skipped a frame) follows it.
        if (sentTimeUs != NONE) {
            if (sentTimeUs > target) return hasFrame
            latchSent()
        }
        if (!waits) {
            decoder.takeDue(target)?.let(::showTaken)
            return hasFrame
        }
        while (true) {
            val next = decoder.await(0) ?: break
            if (next.timeUs > target) break
            // The next frame is due. Show it unless the one after it is due too.
            val after = decoder.await(1)
            if (after != null && after.timeUs <= target) {
                drop(next)
                continue
            }
            show(next)
            break
        }
        return hasFrame
    }

    /** Whether the file has no picture yet at [sourceTimeUs], which is no lateness. */
    fun startsAfter(sourceTimeUs: Long, toleranceUs: Long): Boolean =
        mirrorUs == null && sourceTimeUs + toleranceUs < fromUs

    /**
     * Starts what [frameAt] would do for the same time, without waiting for it: the decoders of
     * several layers then seek and decode side by side.
     */
    fun prepare(
        sourceTimeUs: Long,
        toleranceUs: Long,
        still: Still? = null,
        waits: Boolean = true,
    ) {
        if (mirrorUs != null || sourceTimeUs + toleranceUs < fromUs) return
        if (still != null) {
            startChase(sourceTimeUs, toleranceUs, still)
        } else if (chasing == null) {
            seekFor(sourceTimeUs, toleranceUs, waits)
        }
    }

    /**
     * Has the frame at [sourceTimeUs] and those after it decoded, for a clip that starts to play
     * there in a moment. The texture keeps its picture.
     */
    fun getReady(sourceTimeUs: Long, toleranceUs: Long) {
        if (mirrorUs != null) {
            val fileTimeUs = mirrorUs - sourceTimeUs - toleranceUs - MIRROR_ROUNDING_US
            if (needsSeek || fileTimeUs !in shownTimeUs..shownTimeUs + SEEK_AHEAD_US) {
                startSeek(fileTimeUs)
            }
            return
        }
        startChase(maxOf(sourceTimeUs, fromUs), toleranceUs, Still.Exact)
        decoder.runOn()
    }

    /** Playing goes on from the frame that was looked for: it is the first decoded one. */
    private fun takeOver() {
        val timeUs = chasing ?: return
        chasing = null
        val isNew = decoder.awaitChased() != null
        decoder.runOn()
        if (!isNew) return
        needsSeek = false
        shownTimeUs = timeUs
    }

    private fun startChase(sourceTimeUs: Long, toleranceUs: Long, still: Still) {
        // Already on its way, begun while a stand-in was shown.
        if (chasing == sourceTimeUs && chasingHow == still) return
        // A frame on its way to the texture would come out after a seek: take it now.
        if (sentTimeUs != NONE) latchSent()
        val seeks = needsSeekTo(sourceTimeUs, toleranceUs)
        val near = still == Still.Near && hasFrame
        decoder.chase(sourceTimeUs + toleranceUs, seeks, near, shownTimeUs)
        chasing = sourceTimeUs
        chasingHow = still
        needsSeek = seeks
    }

    /** [frameAt] while nothing plays. */
    private fun chased(sourceTimeUs: Long, toleranceUs: Long, still: Still): Boolean {
        if (chasing != sourceTimeUs) startChase(sourceTimeUs, toleranceUs, still)
        chasing = null
        val frame = decoder.awaitChased()
        if (frame != null) {
            needsSeek = false
            show(frame)
        } else if (still == Still.Exact) {
            // The picture stands: what follows is made ready for Play.
            decoder.runOn()
        }
        return hasFrame
    }

    /** Seeks when [sourceTimeUs] isn't near; one that is only late ([waits] not) never goes back. */
    private fun seekFor(sourceTimeUs: Long, toleranceUs: Long, waits: Boolean) {
        if (!needsSeekTo(sourceTimeUs, toleranceUs)) return
        val isLate = !waits && !needsSeek && sourceTimeUs > shownTimeUs
        startSeek(sourceTimeUs, onlyAhead = isLate)
    }

    private fun needsSeekTo(sourceTimeUs: Long, toleranceUs: Long): Boolean {
        val backwards = sourceTimeUs < shownTimeUs - toleranceUs
        val farAhead = sourceTimeUs > shownTimeUs + SEEK_AHEAD_US
        return needsSeek || backwards || farAhead
    }

    /**
     * Sends the decoded frame after the one shown on to the texture's queue, so that it has
     * arrived when the next canvas shows it. Call it once the shown frame has been read: the
     * texture keeps showing that one until the next [frameAt]. Nothing is sent when the next
     * canvas would pass the next frame over: when the frame after it is due by then too (a
     * video at a higher frame rate than the project's), or, reading a copy back to front, when
     * the next frame comes before the next canvas's time and another follows it.
     */
    fun sendNext() {
        if (sentTimeUs != NONE || !hasFrame || nextTargetUs == NONE) return
        val next = decoder.takeIf { next, after ->
            val passedOver = if (mirrorUs != null) {
                after != null && next.timeUs < nextTargetUs
            } else {
                after != null && after.timeUs <= nextTargetUs
            }
            !passedOver
        } ?: return
        frameAvailable.close()
        decoder.giveBack(next, show = true)
        sentTimeUs = next.timeUs
    }

    /**
     * Moves to the key frame that the frame at [timeUs] is decoded from (the first one when none
     * shows by then), for reading frame by frame with [nextFrameUs]. Returns that key frame's
     * time, below 0 when the video was cut after it.
     */
    fun seekToKeyFrame(timeUs: Long): Long {
        val keyUs = seekTo(timeUs)
        return keyUs.takeIf { it != NONE } ?: timeUs
    }

    /**
     * Decodes the next frame and returns its time without showing it, or null at the end of
     * the file. [showNext] then shows it and [skipNext] drops it; until one of them is called,
     * this returns the same frame.
     */
    fun nextFrameUs(): Long? {
        check(sentTimeUs == NONE) { "A frame was sent on: read on with frameAt" }
        // Read from the start when nothing has moved the decoder yet.
        if (needsSeek) seekTo(0)
        return decoder.await(0)?.timeUs
    }

    /** Shows the frame [nextFrameUs] decoded in [textureId]. */
    fun showNext() {
        show(checkNotNull(decoder.first()) { "No frame is decoded" })
    }

    /** Drops the frame [nextFrameUs] decoded without drawing it. */
    fun skipNext() {
        drop(checkNotNull(decoder.first()) { "No frame is decoded" })
    }

    fun release() = close(decoder)

    /** [release], with what waits for the decoder on [later]; the texture goes at once. */
    fun release(later: Executor) {
        try {
            surfaceTexture.detachFromGLContext()
        } catch (e: RuntimeException) {
            Log.w("VideoFrameSource", "A picture queue kept its texture", e)
            GlUtil.deleteTexture(textureId)
        }
        later.execute {
            decoder.release()
            surface.release()
            surfaceTexture.release()
        }
    }

    /** Releases what the file was opened with; [decoder] is null when it was not made. */
    private fun close(decoder: FrameDecoder?) {
        decoder?.release()
        surface.release()
        surfaceTexture.release()
        GlUtil.deleteTexture(textureId)
    }

    /**
     * Shows the first frame at or after [timeUs] in the file, or its last frame when it ends
     * before: reading a copy laid out back to front. Seeks when the time goes back to the frame
     * before the one shown or jumps more than a second ahead.
     */
    private fun frameFrom(timeUs: Long, toleranceUs: Long, waits: Boolean): Boolean {
        nextTargetUs = timeUs + 2 * toleranceUs
        // Still the first frame at or after the time.
        if (hasFrame && !needsSeek && timeUs > beforeShownUs && timeUs <= shownTimeUs) return true
        val backwards = timeUs <= beforeShownUs
        val farAhead = timeUs > shownTimeUs + SEEK_AHEAD_US
        if (needsSeek || (hasFrame && (backwards || farAhead))) startSeek(timeUs)
        if (!waits && decoder.isLooking) return hasFrame
        decoder.awaitSeek()
        // The frame sent on is the one after the frame shown: the first to look at. It holds
        // when it comes at or after the time.
        if (sentTimeUs != NONE) {
            val sent = sentTimeUs
            latchSent()
            if (sent >= timeUs) return true
        }
        while (true) {
            val next = (if (waits) decoder.await(0) else decoder.peek(0)) ?: break
            // An earlier frame is passed over, unless the file ends after it.
            if (next.timeUs < timeUs &&
                (if (waits) decoder.await(1) else decoder.peek(1)) != null
            ) {
                drop(next)
                continue
            }
            show(next)
            break
        }
        return hasFrame
    }

    /** Shows [frame], the first decoded one, in [textureId]. */
    private fun show(frame: FrameDecoder.Decoded) {
        decoder.take(frame)
        showTaken(frame)
    }

    private fun showTaken(frame: FrameDecoder.Decoded) {
        frameAvailable.close()
        decoder.giveBack(frame, show = true)
        latch(frame.timeUs)
    }

    /** Drops [frame], the first decoded one, without drawing it. */
    private fun drop(frame: FrameDecoder.Decoded) {
        decoder.take(frame)
        decoder.giveBack(frame, show = false)
        lastDecodedUs = frame.timeUs
    }

    /** Makes the frame [sendNext] sent current. */
    private fun latchSent() {
        val timeUs = sentTimeUs
        sentTimeUs = NONE
        latch(timeUs)
    }

    /** Makes the frame sent to the texture, at [timeUs], current once it has arrived. */
    private fun latch(timeUs: Long) {
        check(frameAvailable.block(FRAME_TIMEOUT_MS)) { "No frame from the decoder at $timeUs us" }
        surfaceTexture.updateTexImage()
        surfaceTexture.getTransformMatrix(textureMatrix)
        shownTimeUs = timeUs
        hasFrame = true
        shownFrames++
        beforeShownUs = lastDecodedUs
        lastDecodedUs = timeUs
    }

    private fun seekTo(timeUs: Long): Long {
        startSeek(timeUs)
        return decoder.awaitSeek()
    }

    /** Has the decoder seek; wait for it before anything else is asked of it. */
    private fun startSeek(timeUs: Long, onlyAhead: Boolean = false) {
        // A frame on its way to the texture would come out after the seek: take it now.
        if (sentTimeUs != NONE) latchSent()
        decoder.seek(timeUs, onlyAhead)
        needsSeek = false
        shownTimeUs = timeUs
        lastDecodedUs = Long.MIN_VALUE
    }

    private fun MediaFormat.getIntegerOrDefault(key: String): Int =
        if (containsKey(key)) getInteger(key) else 0

    private companion object {
        /** Gives the picture queue of [warm] a texture of this thread's GL context. */
        fun adopt(warm: WarmVideo): Int {
            val texture = IntArray(1).also { GLES20.glGenTextures(1, it, 0) }[0]
            warm.surfaceTexture.attachToGLContext(texture)
            GlUtil.bindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, texture, GLES20.GL_LINEAR)
            return texture
        }

        const val FRAME_TIMEOUT_MS = 2_000L
        const val SEEK_AHEAD_US = 1_000_000L

        /** Far more than timestamps round by, far less than a frame lasts at 240 fps. */
        const val MIRROR_ROUNDING_US = 200L
        const val NONE = Long.MIN_VALUE
    }
}

/** How a picture is looked for while nothing plays. */
internal enum class Still { Near, Exact }
