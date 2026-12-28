package tech.idct.clipra.core.engine.media

import android.media.MediaCodecInfo.CodecProfileLevel
import android.media.MediaCodecList
import android.media.MediaFormat
import java.io.IOException

/**
 * The phone has no decoder for this video, not even a slow one: an import refuses it. [video] is
 * what to call it, such as "HEVC 10-bit".
 */
class UndecodableVideoException(val video: String) : IOException("No decoder here for $video")

/**
 * Whether the phone decodes a video at all, and if it is 10-bit video, which many phones don't (an OPPO A38 has no decoder at all
 * for HEVC Main10): such a file opens and then never gives a picture. Other videos aren't looked at,
 * since phones play more profiles than they list.
 */
internal object TenBitVideo {
    private val PROFILES = mapOf(
        MediaFormat.MIMETYPE_VIDEO_AVC to setOf(CodecProfileLevel.AVCProfileHigh10),
        MediaFormat.MIMETYPE_VIDEO_HEVC to setOf(
            CodecProfileLevel.HEVCProfileMain10,
            CodecProfileLevel.HEVCProfileMain10HDR10,
            CodecProfileLevel.HEVCProfileMain10HDR10Plus,
        ),
        MediaFormat.MIMETYPE_VIDEO_VP9 to setOf(
            CodecProfileLevel.VP9Profile2,
            CodecProfileLevel.VP9Profile2HDR,
            CodecProfileLevel.VP9Profile2HDR10Plus,
        ),
        MediaFormat.MIMETYPE_VIDEO_AV1 to setOf(
            CodecProfileLevel.AV1ProfileMain10,
            CodecProfileLevel.AV1ProfileMain10HDR10,
            CodecProfileLevel.AV1ProfileMain10HDR10Plus,
        ),
    )

    private val NAMES = mapOf(
        MediaFormat.MIMETYPE_VIDEO_AVC to "H.264",
        MediaFormat.MIMETYPE_VIDEO_HEVC to "HEVC",
        MediaFormat.MIMETYPE_VIDEO_VP9 to "VP9",
        MediaFormat.MIMETYPE_VIDEO_AV1 to "AV1",
    )

    /** Throws [UndecodableVideoException] when no decoder of this phone takes [format]. */
    fun check(format: MediaFormat) {
        val mime = format.getString(MediaFormat.KEY_MIME) ?: return
        val profile = if (format.containsKey(MediaFormat.KEY_PROFILE)) {
            format.getInteger(MediaFormat.KEY_PROFILE)
        } else {
            null
        }
        undecodable(mime, profile, decoderProfiles())?.let { throw UndecodableVideoException(it) }
    }

    /**
     * What to call the video no decoder takes, null when one does. [decoders] are the phone's
     * decoders by mime type, each with its profiles; with none listed nothing is known. Of a kind
     * without a name here (Dolby Vision, which plays as plain HEVC) nothing is said either.
     */
    fun undecodable(mime: String, profile: Int?, decoders: Map<String, List<Set<Int>>>): String? {
        val name = NAMES[mime] ?: return null
        val own = decoders[mime].orEmpty()
        return when {
            own.isEmpty() -> name.takeIf { decoders.isNotEmpty() }
            profile == null || isDecodable(mime, profile, own) -> null
            else -> "$name 10-bit"
        }
    }

    /** By the profiles of each decoder for [mime]; with no decoder listed nothing is known. */
    fun isDecodable(mime: String, profile: Int, decoders: List<Set<Int>>): Boolean {
        val tenBit = PROFILES[mime].orEmpty()
        if (profile !in tenBit || decoders.isEmpty()) return true
        return decoders.any { listed -> listed.any(tenBit::contains) }
    }

    private fun decoderProfiles(): Map<String, List<Set<Int>>> =
        MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            .filter { !it.isEncoder }
            .flatMap { codec ->
                codec.supportedTypes.filter(NAMES::containsKey).map { it to codec }
            }
            .groupBy({ it.first }) { (mime, codec) ->
                codec.getCapabilitiesForType(mime).profileLevels.map { it.profile }.toSet()
            }
}
