package tech.idct.clipra.core.engine.preview

import android.graphics.Bitmap
import tech.idct.clipra.core.engine.media.CameraMotion
import tech.idct.clipra.core.engine.media.CutoutMasks
import tech.idct.clipra.core.engine.render.MediaResolver
import tech.idct.clipra.core.model.CaptionSpec
import tech.idct.clipra.core.model.CubeLut
import tech.idct.clipra.core.model.MediaAsset
import tech.idct.clipra.core.model.TextSpec
import tech.idct.clipra.core.model.VoiceCleanup

/**
 * Photos decode once per editor session instead of on every rebuild, and text draws again
 * only when it changes.
 */
internal class CachingResolver(private val inner: MediaResolver) : MediaResolver {
    private val images = HashMap<String, Bitmap?>()
    private val texts = object : LinkedHashMap<TextKey, Bitmap?>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<TextKey, Bitmap?>) =
            size > MAX_TEXTS
    }

    private data class TextKey(val spec: TextSpec, val card: Boolean, val w: Int, val h: Int)

    override fun text(spec: TextSpec, card: Boolean, width: Int, height: Int): Bitmap? =
        texts.getOrPut(TextKey(spec, card, width, height)) {
            inner.text(spec, card, width, height)
        }

    override fun source(asset: MediaAsset): String? = inner.source(asset)

    override fun voice(asset: MediaAsset, cleanup: VoiceCleanup?, noise: Float?): String? =
        inner.voice(asset, cleanup, noise)

    override fun reversedSound(asset: MediaAsset, voice: String?, fromUs: Long, toUs: Long) =
        inner.reversedSound(asset, voice, fromUs, toUs)

    override fun reversedVideo(asset: MediaAsset, fromUs: Long, toUs: Long) =
        inner.reversedVideo(asset, fromUs, toUs)

    override fun decodedSound(asset: MediaAsset): String? = inner.decodedSound(asset)

    override fun caption(caption: CaptionSpec, current: Int, width: Int, height: Int) =
        inner.caption(caption, current, width, height)

    override fun image(asset: MediaAsset): Bitmap? = images.getOrPut(asset.id) {
        inner.image(asset)
    }

    // Each moment of a text animation (#33) is drawn once, when it shows.
    override fun animatedText(
        spec: TextSpec,
        card: Boolean,
        width: Int,
        height: Int,
        shown: Float,
    ): Bitmap? = inner.animatedText(spec, card, width, height, shown)

    private val luts = HashMap<String, CubeLut?>()

    override fun speech(asset: MediaAsset): List<LongRange>? = inner.speech(asset)

    override fun cutout(asset: MediaAsset): CutoutMasks? = inner.cutout(asset)

    override fun cameraMotion(asset: MediaAsset): CameraMotion? = inner.cameraMotion(asset)

    override fun lut(id: String): CubeLut? = luts.getOrPut(id) { inner.lut(id) }

    private companion object {
        const val MAX_TEXTS = 32
    }
}
