package tech.idct.clipra.core.engine.media

import android.graphics.Bitmap
import android.util.LruCache
import kotlin.math.abs

/**
 * The filmstrip pictures the timeline has loaded, for the preview to show while the real frame is
 * on its way. It holds the timeline's own bitmaps, so it costs little. Safe to call from any thread.
 */
class StripStore<T : Any>(maxPictures: Int = MAX_PICTURES) {
    /** The picture of the media's moment [timeUs]. */
    class Strip<T>(val picture: T, val timeUs: Long)

    private data class Key(val mediaId: String, val index: Int)

    private val pictures = LruCache<Key, T>(maxPictures)

    fun put(mediaId: String, index: Int, picture: T) {
        pictures.put(Key(mediaId, index), picture)
    }

    /** The picture nearest to [timeUs], at most one step of the filmstrip away; null without one. */
    fun nearest(mediaId: String, timeUs: Long): Strip<T>? {
        val before = (timeUs / STEP_US).toInt()
        val later = timeUs - before * STEP_US > STEP_US / 2
        val first = if (later) before + 1 else before
        val second = if (later) before else before + 1
        return at(mediaId, first) ?: at(mediaId, second)
    }

    private fun at(mediaId: String, index: Int): Strip<T>? =
        pictures.get(Key(mediaId, index))?.let { Strip(it, index * STEP_US) }

    fun clear() = pictures.evictAll()

    companion object {
        private const val STEP_US = MediaCache.FILMSTRIP_STEP_US
        private const val MAX_PICTURES = 240

        /** The app's: the timeline fills it and the preview reads it. */
        val shared = StripStore<Bitmap>()

        /**
         * Whether a picture of [stripUs] is a better stand-in for [wantedUs] than the real frame of
         * [shownUs] that is there already (null without one). On a tie the real one stays.
         */
        fun standsIn(stripUs: Long, shownUs: Long?, wantedUs: Long): Boolean =
            shownUs == null || abs(stripUs - wantedUs) < abs(shownUs - wantedUs)
    }
}
