package tech.idct.clipra.core.engine.color

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tech.idct.clipra.core.engine.media.MediaCache
import tech.idct.clipra.core.engine.media.Thumbnails
import tech.idct.clipra.core.model.AutoColor
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ColorGrade
import tech.idct.clipra.core.model.ColorStats
import tech.idct.clipra.core.model.MediaAsset
import tech.idct.clipra.core.model.MediaKind
import tech.idct.clipra.core.model.mediaTimeAt

/** Auto colour for a whole clip: one grade from small frames spread over it, so it never flickers. */
object ClipAutoColor {
    /** Null when no frame of [asset] can be read. */
    suspend fun grade(
        context: Context,
        asset: MediaAsset,
        cache: MediaCache,
        clip: Clip,
    ): ColorGrade? = withContext(Dispatchers.IO) {
        val pixels = sampleTimes(clip.durationUs, asset.kind == MediaKind.Photo).mapNotNull {
            val time = clip.mediaTimeAt(it) ?: 0
            // The nearest key frame is close enough and much faster than the exact one.
            Thumbnails.still(context, asset, cache, time, SIDE)?.let { still ->
                IntArray(still.width * still.height).also { out ->
                    still.getPixels(out, 0, still.width, 0, 0, still.width, still.height)
                }
            }
        }
        if (pixels.isEmpty()) return@withContext null
        withContext(Dispatchers.Default) {
            AutoColor.grade(ColorStats.of(pixels.reduce(IntArray::plus)))
        }
    }

    /** The middles of equal parts of a clip; one for a photo. */
    internal fun sampleTimes(durationUs: Long, photo: Boolean): List<Long> =
        if (photo) listOf(0L) else List(FRAMES) { durationUs * (2 * it + 1) / (2 * FRAMES) }

    private const val FRAMES = 5
    private const val SIDE = 96
}
