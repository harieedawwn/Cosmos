package tech.idct.clipra.core.engine.render

import android.media.MediaCodec
import android.media.MediaCodecList
import android.media.MediaFormat
import tech.idct.clipra.core.engine.preview.PreviewTuning

/**
 * How many videos the preview may hold open at once: what the phone's chip says it bears, less the
 * one that plays the canvas, and never more than [PreviewTuning.DECODERS_MOST].
 */
internal val decodersAtOnce: Int by lazy {
    val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, 1280, 720)
    val borne = runCatching {
        val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        val name = list.findDecoderForFormat(format)
        list.codecInfos.first { it.name == name }
            .getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC).maxSupportedInstances
    }.getOrDefault(PreviewTuning.DECODERS_MOST)
    (borne - 1).coerceIn(PreviewTuning.DECODERS_LEAST, PreviewTuning.DECODERS_MOST)
}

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
