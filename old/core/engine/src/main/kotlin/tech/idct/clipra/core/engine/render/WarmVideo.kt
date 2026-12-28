package tech.idct.clipra.core.engine.render

import android.content.Context
import android.graphics.SurfaceTexture
import android.view.Surface

/**
 * A video's decoder, opened and looking for the frame at [sourceTimeUs] before there is a GL
 * thread to show it on. [VideoFrameSource] takes over what is here, or [release] lets go of it.
 */
internal class WarmVideo(
    context: Context,
    path: String,
    val sourceTimeUs: Long,
    toleranceUs: Long,
    /** Whether the frames that follow are decoded too, for a clip that is about to play. */
    runsOn: Boolean = false,
) {
    /** Where the file's picture starts. */
    val fromUs: Long = EditLists.of(context, path)?.pictureFromUs ?: 0

    /** Without a texture until the GL thread gives it one. */
    val surfaceTexture = SurfaceTexture(false)
    val surface = Surface(surfaceTexture)
    val decoder = try {
        FrameDecoder(context, path, surface)
    } catch (e: Throwable) {
        surface.release()
        surfaceTexture.release()
        throw e
    }

    init {
        decoder.chase(sourceTimeUs + toleranceUs, seek = true, near = false, shownUs = 0)
        if (runsOn) decoder.runOn()
    }

    val hasFailed: Boolean get() = decoder.hasFailed

    fun release() {
        decoder.release()
        surface.release()
        surfaceTexture.release()
    }
}
