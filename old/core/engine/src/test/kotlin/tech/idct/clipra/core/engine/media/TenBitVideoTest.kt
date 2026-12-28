package tech.idct.clipra.core.engine.media

import org.junit.Assert.assertEquals
import org.junit.Test

/** Which videos an import refuses because the phone could never show them. */
class TenBitVideoTest {
    private val hevc = "video/hevc"
    private val main = 1
    private val main10 = 2
    private val hdr10 = 0x1000

    @Test
    fun aPhoneWithEightBitDecodersOnlyCannotShowTenBits() {
        assertEquals(
            false,
            TenBitVideo.isDecodable(hevc, main10, listOf(setOf(main), setOf(main, 4))),
        )
    }

    @Test
    fun oneTenBitDecoderIsEnoughWhicheverOfItsProfilesItLists() {
        assertEquals(
            true,
            TenBitVideo.isDecodable(hevc, hdr10, listOf(setOf(main), setOf(main, main10))),
        )
    }

    @Test
    fun eightBitVideoAndPhonesThatListNothingAreLeftAlone() {
        assertEquals(true, TenBitVideo.isDecodable(hevc, main, listOf(setOf(4))))
        assertEquals(true, TenBitVideo.isDecodable(hevc, main10, emptyList()))
    }

    @Test
    fun theUserReadsWhichVideoItIs() {
        val phone = mapOf(hevc to listOf(setOf(main)), "video/avc" to listOf(setOf(main)))
        assertEquals("HEVC 10-bit", TenBitVideo.undecodable(hevc, main10, phone))
        assertEquals(null, TenBitVideo.undecodable(hevc, main, phone))
        assertEquals("AV1", TenBitVideo.undecodable("video/av01", null, phone))
        assertEquals(null, TenBitVideo.undecodable("video/dolby-vision", null, phone))
        assertEquals(null, TenBitVideo.undecodable(hevc, main10, emptyMap()))
    }
}
