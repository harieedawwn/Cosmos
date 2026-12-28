package tech.idct.clipra.core.engine.render

import org.junit.Assert.assertEquals
import org.junit.Test
import tech.idct.clipra.core.model.Curve
import tech.idct.clipra.core.model.Keyframe

class ClipGainTest {
    // 4 s at 150%, fading in over 1 s and out over 2 s.
    private val gain = ClipGain(1.5f, 1_000_000, 2_000_000, 4_000_000)

    @Test
    fun fadesShapeTheVolume() {
        assertEquals(0f, gain.gainAt(0), 1e-6f)
        assertEquals(0.75f, gain.gainAt(500_000), 1e-6f)
        assertEquals(1.5f, gain.gainAt(1_500_000), 1e-6f)
        assertEquals(1.5f, gain.gainAt(2_000_000), 1e-6f)
        assertEquals(0.75f, gain.gainAt(3_000_000), 1e-6f)
        assertEquals(0f, gain.gainAt(4_000_000), 1e-6f)
    }

    @Test
    fun withoutFadesTheVolumeHolds() {
        val flat = ClipGain(0.5f, 0, 0, 4_000_000)
        assertEquals(0.5f, flat.gainAt(0), 1e-6f)
        assertEquals(0.5f, flat.gainAt(3_999_999), 1e-6f)
    }

    /** From silence up to full, straight, and held before and after its keyframes (#21). */
    @Test
    fun theVolumeFollowsItsKeyframes() {
        val keys = listOf(
            Keyframe(1_000_000L, 0f, Curve.Linear),
            Keyframe(3_000_000L, 1f, Curve.Linear),
        )
        val keyed = ClipGain(0.7f, 0, 0, 4_000_000, volumeKeyframes = keys)
        assertEquals(0f, keyed.gainAt(500_000), 1e-4f)
        assertEquals(0.25f, keyed.gainAt(1_500_000), 1e-4f)
        assertEquals(0.5f, keyed.gainAt(2_001_234), 1e-3f)
        assertEquals(1f, keyed.gainAt(3_999_999), 1e-4f)
    }
}
