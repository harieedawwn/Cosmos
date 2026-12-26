package tech.idct.clipra.core.engine.render

import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLUtils
import androidx.media3.common.util.GlUtil
import tech.idct.clipra.core.model.ShapeSpec

/**
 * The textures of shapes that a finger is changing ([LiveEdits.shape]). Each is drawn at half the
 * frame's size, into one bitmap that is kept, so a step costs little; the edit that ends the
 * gesture brings the sharp one. Used on the GL thread only.
 */
internal class LiveShapes {
    private class Shown(val texture: Int, val bitmap: Bitmap, var spec: ShapeSpec)

    private val shown = HashMap<String, Shown>()

    /** The texture of [spec] for [clipId], in a frame [width] by [height]. */
    fun texture(clipId: String, spec: ShapeSpec, width: Int, height: Int): Int {
        val now = shown[clipId]
        if (now?.spec == spec) return now.texture
        if (now != null) {
            ShapeDrawer.drawInto(now.bitmap, spec)
            GlUtil.bindTexture(GLES20.GL_TEXTURE_2D, now.texture, GLES20.GL_LINEAR)
            GLUtils.texSubImage2D(GLES20.GL_TEXTURE_2D, 0, 0, 0, now.bitmap)
            now.spec = spec
            return now.texture
        }
        val bitmap = Bitmap.createBitmap(
            (width / 2).coerceAtLeast(1),
            (height / 2).coerceAtLeast(1),
            Bitmap.Config.ARGB_8888,
        )
        ShapeDrawer.drawInto(bitmap, spec)
        val texture = GlUtil.generateTexture()
        GlUtil.bindTexture(GLES20.GL_TEXTURE_2D, texture, GLES20.GL_LINEAR)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        shown[clipId] = Shown(texture, bitmap, spec)
        return texture
    }

    fun release() {
        shown.values.forEach { GlUtil.deleteTexture(it.texture) }
        shown.clear()
    }
}
