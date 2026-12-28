package tech.idct.clipra.core.engine.render

import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import androidx.annotation.OptIn
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.UnstableApi
import tech.idct.clipra.core.engine.media.CutoutMasks
import tech.idct.clipra.core.model.CubeLut
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.ceil
import kotlin.math.sqrt

/**
 * The textures of what [LayerCompositor] draws besides video: photos, text, captions and shapes,
 * the masks of cut-out people and the colour tables. Use it on the GL thread.
 */
@OptIn(UnstableApi::class)
internal class ClipTextures(private val live: LiveEdits?) {
    private val pictures = HashMap<String, Picture>()
    private val liveShapes = LiveShapes()

    /** Each cut-out clip's mask texture (#50) and the frame it holds. */
    private val maskTextures = HashMap<String, MaskTexture>()
    private val maskBytes = ByteArray(CutoutMasks.SIZE * CutoutMasks.SIZE)

    // LUTs (#28) as textures, by table; a few hundred kilobytes each.
    private val lutTextures = HashMap<CubeLut, LutTexture>()

    private val flipY = FloatArray(16).apply {
        Matrix.setIdentityM(this, 0)
        Matrix.translateM(this, 0, 0f, 1f, 0f)
        Matrix.scaleM(this, 0, 1f, -1f, 1f)
    }

    /** A clip's picture as a texture, and what it was made from: a bitmap or a drawing. */
    private class Picture(val id: Int, val from: Any, val width: Int, val height: Int)

    /** A clip's mask texture and the frame of its masks it holds. */
    private class MaskTexture(val id: Int, var frame: Int, var masks: CutoutMasks)

    /** A LUT's slices in a grid of tiles, [columns] across and [rows] down. */
    class LutTexture(val id: Int, val columns: Int, val rows: Int)

    fun image(clip: RenderClip, bitmap: Bitmap): ClipFrame {
        live?.shape(clip.clipId)?.let { shape ->
            val drawn = liveShapes.texture(clip.id, shape, bitmap.width, bitmap.height)
            return ClipFrame(drawn, flipY, bitmap.width, bitmap.height)
        }
        val held = pictures[clip.id]?.takeIf { it.from === bitmap } ?: keep(clip, bitmap, bitmap)
        return ClipFrame(held.id, flipY, held.width, held.height)
    }

    /** Draws the picture once, when it first shows, and keeps only its texture. */
    fun drawn(clip: RenderClip, source: RenderSource.Drawn): ClipFrame {
        val held = pictures[clip.id]?.takeIf { source.isSameAs(it.from) } ?: run {
            val bitmap = source.draw()
            keep(clip, source, bitmap).also { bitmap.recycle() }
        }
        return ClipFrame(held.id, flipY, held.width, held.height)
    }

    /** [bitmap] as the texture of [clip], in place of the one it had before an edit. */
    private fun keep(clip: RenderClip, from: Any, bitmap: Bitmap): Picture {
        pictures.remove(clip.id)?.let { GlUtil.deleteTexture(it.id) }
        return Picture(upload(bitmap), from, bitmap.width, bitmap.height)
            .also { pictures[clip.id] = it }
    }

    private fun upload(bitmap: Bitmap): Int = GlUtil.generateTexture().also { id ->
        GlUtil.bindTexture(GLES20.GL_TEXTURE_2D, id, GLES20.GL_LINEAR)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
    }

    /** The clip's mask at its media time, uploaded when the frame changes. */
    fun mask(clipId: String, masks: CutoutMasks, mediaUs: Long): Int {
        val frame = masks.indexAt(mediaUs)
        val held = maskTextures[clipId]
        if (held != null && held.frame == frame && held.masks === masks) return held.id
        masks.frame(frame, maskBytes)
        val id = held?.id ?: GlUtil.generateTexture()
        GlUtil.bindTexture(GLES20.GL_TEXTURE_2D, id, GLES20.GL_LINEAR)
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 1)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D,
            0,
            GLES20.GL_LUMINANCE,
            CutoutMasks.SIZE,
            CutoutMasks.SIZE,
            0,
            GLES20.GL_LUMINANCE,
            GLES20.GL_UNSIGNED_BYTE,
            ByteBuffer.wrap(maskBytes),
        )
        GlUtil.checkGlError()
        if (held == null) {
            maskTextures[clipId] = MaskTexture(id, frame, masks)
        } else {
            held.frame = frame
            held.masks = masks
        }
        return id
    }

    /** [lut] as a texture: blue picks the tile, red runs across it and green down. */
    fun lut(lut: CubeLut): LutTexture = lutTextures.getOrPut(lut) {
        val n = lut.size
        val columns = ceil(sqrt(n.toDouble())).toInt()
        val rows = (n + columns - 1) / columns
        val width = columns * n
        val height = rows * n
        val pixels = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder())
        for (b in 0 until n) {
            val left = b % columns * n
            val top = b / columns * n
            for (g in 0 until n) {
                for (r in 0 until n) {
                    val i = lut.index(r, g, b)
                    val at = ((top + g) * width + left + r) * 4
                    for (c in 0 until 3) {
                        val value = (lut.values[i + c].coerceIn(0f, 1f) * 255 + 0.5f).toInt()
                        pixels.put(at + c, value.toByte())
                    }
                    pixels.put(at + 3, 255.toByte())
                }
            }
        }
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_MIN_FILTER,
            GLES20.GL_LINEAR,
        )
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_MAG_FILTER,
            GLES20.GL_LINEAR,
        )
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_WRAP_S,
            GLES20.GL_CLAMP_TO_EDGE,
        )
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_WRAP_T,
            GLES20.GL_CLAMP_TO_EDGE,
        )
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D,
            0,
            GLES20.GL_RGBA,
            width,
            height,
            0,
            GLES20.GL_RGBA,
            GLES20.GL_UNSIGNED_BYTE,
            pixels,
        )
        GlUtil.checkGlError()
        LutTexture(ids[0], columns, rows)
    }

    /** Lets go of the textures of all clips but [active]. */
    fun keepOnly(active: Set<String>) {
        maskTextures.keys.filter { it !in active }.forEach {
            maskTextures.remove(it)?.let { texture -> GlUtil.deleteTexture(texture.id) }
        }
        pictures.keys.filter { it !in active }.forEach {
            pictures.remove(it)?.let { picture -> GlUtil.deleteTexture(picture.id) }
        }
    }

    /** An edit: what a gesture drew and the tables that [timeline] has no more go. */
    fun onEdit(timeline: RenderTimeline) {
        liveShapes.release()
        val used = timeline.layers.flatMap { it.clips }.mapNotNullTo(HashSet()) { it.lut }
        lutTextures.keys.filter { it !in used }.forEach {
            lutTextures.remove(it)?.let { lut -> GlUtil.deleteTexture(lut.id) }
        }
    }

    fun release() {
        pictures.values.forEach { GlUtil.deleteTexture(it.id) }
        pictures.clear()
        liveShapes.release()
        lutTextures.values.forEach { GlUtil.deleteTexture(it.id) }
        lutTextures.clear()
        maskTextures.values.forEach { GlUtil.deleteTexture(it.id) }
        maskTextures.clear()
    }
}
