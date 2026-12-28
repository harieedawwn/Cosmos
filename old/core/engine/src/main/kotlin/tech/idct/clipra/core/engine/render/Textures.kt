package tech.idct.clipra.core.engine.render

import androidx.annotation.OptIn
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.UnstableApi
import tech.idct.clipra.core.engine.preview.PreviewMeter

/** A clip's picture as a texture, before its look. */
internal class ClipFrame(
    val texture: Int,
    val textureMatrix: FloatArray,
    val width: Int,
    val height: Int,
    /** For a video, the media time of the frame shown; null for pictures. */
    val mediaUs: Long? = null,
)

/** Compiles a shader pair, counted by [PreviewMeter]. */
@OptIn(UnstableApi::class)
internal fun compile(vertex: String, fragment: String): GlProgram {
    PreviewMeter.shaderCompiled()
    return GlProgram(vertex, fragment)
}

/** A texture that is drawn into. Use it on the GL thread that made it. */
@OptIn(UnstableApi::class)
internal class Target(val texture: Int, val fbo: Int, val width: Int, val height: Int) {
    fun delete() {
        GlUtil.deleteFbo(fbo)
        GlUtil.deleteTexture(texture)
    }

    companion object {
        fun create(width: Int, height: Int): Target {
            val texture = GlUtil.createTexture(width, height, false)
            return Target(texture, GlUtil.createFboForTexture(texture), width, height)
        }
    }
}
