package tech.idct.clipra.core.model

import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.roundToInt

/**
 * What Auto reads from a picture, or from several frames of one clip pooled together. [low],
 * [median] and [high] are the 2nd, 50th and 98th percentiles of brightness. [red], [green] and
 * [blue] are the mean colour of what should be near grey, so skin and strong colours don't
 * count as a cast. [skin] is the share of pixels that look like skin.
 */
data class ColorStats(
    val red: Float,
    val green: Float,
    val blue: Float,
    val luma: Float,
    val low: Float,
    val high: Float,
    val chroma: Float,
    val median: Float = luma,
    val skin: Float = 0f,
) {
    companion object {
        /** The statistics of ARGB [pixels]. */
        fun of(pixels: IntArray): ColorStats {
            val histogram = IntArray(256)
            val all = DoubleArray(3)
            val grey = DoubleArray(3)
            var greys = 0
            var skin = 0
            var chromaSum = 0.0
            for (pixel in pixels) {
                val r = (pixel shr 16 and 0xFF) / 255f
                val g = (pixel shr 8 and 0xFF) / 255f
                val b = (pixel and 0xFF) / 255f
                val chroma = maxOf(r, g, b) - minOf(r, g, b)
                val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
                chromaSum += chroma
                all[0] += r.toDouble()
                all[1] += g.toDouble()
                all[2] += b.toDouble()
                histogram[(luma * 255).roundToInt().coerceIn(0, 255)]++
                if (isSkin(r, g, b)) {
                    skin++
                } else if (chroma < NEAR_GREY && luma > 0.08f && luma < 0.95f) {
                    grey[0] += r.toDouble()
                    grey[1] += g.toDouble()
                    grey[2] += b.toDouble()
                    greys++
                }
            }
            val n = pixels.size.coerceAtLeast(1)
            fun percentile(p: Float): Float {
                var seen = 0
                for (i in histogram.indices) {
                    seen += histogram[i]
                    if (seen >= p * n) return i / 255f
                }
                return 1f
            }
            val mean = FloatArray(3) { (all[it] / n).toFloat() }
            val balance = when {
                greys >= n * MIN_GREYS -> FloatArray(3) { (grey[it] / greys).toFloat() }

                // Mostly skin and nothing grey: there is no telling a cast, so none.
                skin >= n * MOSTLY_SKIN -> FloatArray(3) { ColorMath.luma(mean) }

                else -> mean
            }
            return ColorStats(
                red = balance[0],
                green = balance[1],
                blue = balance[2],
                luma = ColorMath.luma(mean),
                low = percentile(0.02f),
                high = percentile(0.98f),
                chroma = (chromaSum / n).toFloat(),
                median = percentile(0.5f),
                skin = skin.toFloat() / n,
            )
        }

        /** The usual chroma box of skin, in YCbCr, for every shade of it. */
        private fun isSkin(r: Float, g: Float, b: Float): Boolean {
            val cb = 128 + 255 * (-0.169f * r - 0.331f * g + 0.5f * b)
            val cr = 128 + 255 * (0.5f * r - 0.419f * g - 0.081f * b)
            return cb in 77f..127f && cr in 142f..175f
        }

        private const val NEAR_GREY = 0.3f
        private const val MIN_GREYS = 0.05f
        private const val MOSTLY_SKIN = 0.3f
    }
}

/**
 * Auto (#28): black and white points pulled out to a full range, the mid-tones brought toward
 * the middle and casts corrected by half, all as ordinary slider values the user can still
 * change. A picture that is already good is left alone.
 */
object AutoColor {
    fun grade(stats: ColorStats): ColorGrade {
        val low = stats.low
        val high = stats.high
        // Where the darkest and brightest tones should land: part of the way, if they are off.
        val black = if (low > BLACK_OK) low + (BLACK - low) * LEVELS else low
        val white = if (high < WHITE_OK) high + (WHITE - high) * LEVELS else high
        // The shader does (gain × c - 0.5) × k + 0.5; solve for the gain and k that map
        // low to black and high to white; k is held within the gentle limit.
        val slope = (white - black) / (high - low).coerceAtLeast(MIN_SPREAD)
        val k = (1 - 2 * (black - slope * low))
            .coerceIn(
                1 - MAX_CONTRAST * ColorMath.CONTRAST / 100,
                1 + MAX_CONTRAST * ColorMath.CONTRAST / 100,
            )
        // With k held back, the middle of the range still lands where it should.
        var gain = if (black == low && white == high) {
            1f
        } else {
            (((black + white) / 2 - 0.5f) / k + 0.5f) / ((low + high) / 2).coerceAtLeast(0.02f)
        }
        val middle = (gain * stats.median.coerceAtLeast(0.02f) - 0.5f) * k + 0.5f
        val wanted = middle.coerceIn(MIDDLE_LOW, MIDDLE_HIGH)
        if (wanted != middle) {
            val target = middle + (wanted - middle) * LEVELS
            gain *= (((target - 0.5f) / k + 0.5f) / (((middle - 0.5f) / k) + 0.5f))
                .coerceIn(0.5f, 2f)
        }
        val exposure = (100 * ColorMath.GAMMA * log2(gain.coerceAtLeast(0.1f)))
            .coerceIn(-MAX_EXPOSURE, MAX_EXPOSURE)
        val contrast = ((k - 1) / ColorMath.CONTRAST * 100).coerceIn(-MAX_CONTRAST, MAX_CONTRAST)

        // Grey world: equal red and blue, and green between them; skin makes it gentler.
        val strength = CAST * (1 - SKIN_GUARD * (stats.skin * 3).coerceAtMost(1f))
        val warmBlue = stats.red + stats.blue
        val temperature = if (warmBlue <= 0f) {
            0f
        } else {
            (strength * (stats.blue - stats.red) / (ColorMath.TEMPERATURE * warmBlue) * 100)
                .coerceIn(-MAX_CAST, MAX_CAST)
        }
        val tint = if (stats.green <= 0f) {
            0f
        } else {
            (strength * (1 - warmBlue / 2 / stats.green) / ColorMath.TINT * 100)
                .coerceIn(-MAX_CAST, MAX_CAST)
        }
        val dull = stats.chroma < DULL && stats.chroma > GREY && stats.skin < SKIN_MUCH
        return ColorGrade(
            exposure = exposure.settle(),
            contrast = contrast.settle(),
            saturation = if (dull) DULL_BOOST else 0f,
            temperature = temperature.settle(),
            tint = tint.settle(),
        )
    }

    /** A whole slider step; one too small to see is left at 0. */
    private fun Float.settle(): Float = if (abs(this) < UNSEEN) 0f else kotlin.math.round(this)

    private const val BLACK_OK = 0.08f
    private const val BLACK = 0.04f
    private const val WHITE_OK = 0.88f
    private const val WHITE = 0.95f
    private const val LEVELS = 0.7f
    private const val MIN_SPREAD = 0.2f
    private const val MIDDLE_LOW = 0.36f
    private const val MIDDLE_HIGH = 0.64f
    private const val CAST = 0.5f
    private const val SKIN_GUARD = 0.6f
    private const val SKIN_MUCH = 0.15f
    private const val MAX_EXPOSURE = 90f
    private const val MAX_CONTRAST = 35f
    private const val MAX_CAST = 40f
    private const val GREY = 0.02f
    private const val DULL = 0.12f
    private const val DULL_BOOST = 10f
    private const val UNSEEN = 3f
}
