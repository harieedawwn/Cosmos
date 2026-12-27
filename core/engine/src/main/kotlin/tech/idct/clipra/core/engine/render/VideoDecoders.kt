package tech.idct.clipra.core.engine.render

import android.media.MediaCodec
import android.media.MediaCodecList
import android.media.MediaFormat

/** The hardware decoder that takes this format, else the platform's own; its profile counts too. */
internal fun createVideoDecoder(format: MediaFormat): MediaCodec {
    // A 10-bit HEVC video given to an 8-bit chip opens and then never gives a picture. The level
    // doesn't count: chips play more than they say.
    val named = if (format.containsKey(MediaFormat.KEY_PROFILE)) {
        val asked = MediaFormat(format).apply {
            removeKey(MediaFormat.KEY_LEVEL)
            removeKey(MediaFormat.KEY_FRAME_RATE)
        }
        runCatching { MediaCodecList(MediaCodecList.REGULAR_CODECS).findDecoderForFormat(asked) }
            .getOrNull()
    } else {
        null
    }
    return named?.let(MediaCodec::createByCodecName)
        ?: MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
}
