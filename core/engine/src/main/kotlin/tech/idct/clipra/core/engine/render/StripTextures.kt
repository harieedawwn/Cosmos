package tech.idct.clipra.core.engine.render

import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import androidx.annotation.OptIn
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.UnstableApi
import tech.idct.clipra.core.engine.media.StripStore

/** The filmstrip pictures standing in for clips' frames, one texture a clip. On the GL thread. */
@OptIn(UnstableApi::class)
internal class StripTextures {
    private class Held(val texture: Int, var picture: Bitmap?)

    private val textures = HashMap<String, Held>()
    private val flipY = FloatArray(16).apply {
        Matrix.setIdentityM(this, 0)
        Matrix.translateM(this, 0, 0f, 1f, 0f)
        Matrix.scaleM(this, 0, 1f, -1f, 1f)
    }

    /** [strip] as a frame of a video of [width] by [height], which it is stretched to. */
    fun frame(clipId: String, strip: StripStore.Strip<Bitmap>, width: Int, height: Int): ClipFrame {
        val held = textures.getOrPut(clipId) { Held(GlUtil.generateTexture(), null) }
        if (held.picture !== strip.picture) {
            GlUtil.bindTexture(GLES20.GL_TEXTURE_2D, held.texture, GLES20.GL_LINEAR)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, strip.picture, 0)
            held.picture = strip.picture
        }
        return ClipFrame(held.texture, flipY, width, height, strip.timeUs)
    }

    fun keepOnly(active: Set<String>) {
        textures.keys.filter { it !in active }.forEach { id ->
            textures.remove(id)?.let { GlUtil.deleteTexture(it.texture) }
        }
    }
}
