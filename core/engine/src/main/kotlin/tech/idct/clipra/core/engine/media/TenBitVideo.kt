package tech.idct.clipra.core.engine.media

import android.media.MediaCodecInfo.CodecProfileLevel
import android.media.MediaCodecList
import android.media.MediaFormat
import java.io.IOException

/** The phone has no decoder for this video, not even a slow one: an import refuses it. */
class UndecodableVideoException(mime: String) : IOException("No decoder here for 10-bit $mime")

/**
 * Whether the phone decodes 10-bit video, which many phones don't (an OPPO A38 has no decoder at all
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

    /** Throws [UndecodableVideoException] when [format] is 10-bit video and no decoder takes it. */
    fun check(format: MediaFormat) {
        val mime = format.getString(MediaFormat.KEY_MIME) ?: return
        if (!format.containsKey(MediaFormat.KEY_PROFILE)) return
        val profile = format.getInteger(MediaFormat.KEY_PROFILE)
        if (!isDecodable(
                mime,
                profile,
                decoderProfiles(mime),
            )
        ) {
            throw UndecodableVideoException(mime)
        }
    }

    /** By the profiles of each decoder for [mime]; with no decoder listed nothing is known. */
    fun isDecodable(mime: String, profile: Int, decoders: List<Set<Int>>): Boolean {
        val tenBit = PROFILES[mime].orEmpty()
        if (profile !in tenBit || decoders.isEmpty()) return true
        return decoders.any { listed -> listed.any(tenBit::contains) }
    }

    private fun decoderProfiles(mime: String): List<Set<Int>> =
        MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            .filter { !it.isEncoder && mime in it.supportedTypes }
            .map { codec ->
                codec.getCapabilitiesForType(mime).profileLevels.map { it.profile }.toSet()
            }
}
