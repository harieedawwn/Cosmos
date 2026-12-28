package tech.idct.clipra.core.engine.render

import android.content.Context
import androidx.media3.common.util.GlUtil
import java.util.concurrent.Executor
import java.util.concurrent.FutureTask

/**
 * A decoder of [VideoPictures] and the copy of the frame it shows, which stay together when another
 * clip takes them over. One opened ahead ([ahead]) opens on another thread; [video] is for the GL
 * thread, which waits there for one that isn't open yet.
 */
internal class Reel private constructor(
    private var ahead: FutureTask<WarmVideo>?,
    private val make: (WarmVideo?) -> VideoFrameSource,
) {
    private var made: VideoFrameSource? = null

    /** The latest frame, copied out of the decoder's texture, and which of its frames that is. */
    var copy: Target? = null
        private set
    private var copiedFrames = -1L

    /** Where in the file it stands. */
    val placeUs: Long get() = made?.frameTimeUs ?: 0

    /** Whether [video] is there without waiting. */
    val isOpen: Boolean get() = made != null || ahead?.isDone != false

    /** The decoder, opened now when opening it ahead failed. */
    fun video(): VideoFrameSource = made ?: make(opened()).also { made = it }

    private fun opened(): WarmVideo? {
        val warm = runCatching { ahead?.get() }.getOrNull()
        ahead = null
        if (warm?.hasFailed != true) return warm
        warm.release()
        return null
    }

    /** Takes over a decoder that has opened meanwhile, so that its first picture finds it there. */
    fun settle() {
        if (ahead?.isDone == true) video()
    }

    /** The copy of what the decoder shows, [width] by [height], drawn by [draw] when it is new. */
    fun copied(width: Int, height: Int, draw: (VideoFrameSource) -> Unit): Target {
        val video = video()
        val held = copy?.takeIf { it.width == width && it.height == height }
        val target = held ?: Target.create(width, height).also {
            copy?.delete()
            copy = it
            copiedFrames = -1
        }
        if (copiedFrames != video.shownFrames) {
            GlUtil.focusFramebufferUsingCurrentContext(target.fbo, width, height)
            draw(video)
            copiedFrames = video.shownFrames
        }
        return target
    }

    /** Lets go of everything; with [later], what can take a while happens there. */
    fun release(later: Executor?) {
        copy?.delete()
        copy = null
        val opening = ahead
        ahead = null
        if (opening != null) {
            val end = Runnable { runCatching { opening.get() }.getOrNull()?.release() }
            if (later == null) end.run() else later.execute(end)
        }
        if (later == null) made?.release() else made?.release(later)
        made = null
    }

    companion object {
        /** A decoder opened now, or [warm], which is open already. */
        fun now(warm: WarmVideo?, make: (WarmVideo?) -> VideoFrameSource) =
            Reel(null, make).also { it.made = make(warm) }

        /** One that opens on [on] and looks for the frame at [sourceTimeUs] there. */
        fun ahead(
            context: Context,
            path: String,
            sourceTimeUs: Long,
            toleranceUs: Long,
            on: Executor,
            make: (WarmVideo?) -> VideoFrameSource,
        ): Reel {
            val opening = FutureTask {
                WarmVideo(context, path, sourceTimeUs, toleranceUs, runsOn = true)
            }
            on.execute(opening)
            return Reel(opening, make)
        }
    }
}
