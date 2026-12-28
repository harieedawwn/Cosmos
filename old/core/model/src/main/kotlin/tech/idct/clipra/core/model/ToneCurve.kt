package tech.idct.clipra.core.model

/**
 * The tone curve of a [ColorGrade]: five brightnesses out, for 0, 1/4, 1/2, 3/4 and 1 in, with
 * a smooth line through them. The grade shader draws the same line.
 */
object ToneCurve {
    const val POINTS = 5

    /** The curve that changes nothing. */
    val Flat = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)

    /** What brightness [x] comes out as with the points [tone]. */
    fun at(tone: List<Float>, x: Float): Float {
        val place = x.coerceIn(0f, 1f) * (POINTS - 1)
        val i = place.toInt().coerceAtMost(POINTS - 2)
        val t = place - i
        val a = tone[i]
        val b = tone[i + 1]
        // At the two ends the line leaves in the direction of its first and last part.
        val before = if (i > 0) tone[i - 1] else 2 * a - b
        val after = if (i < POINTS - 2) tone[i + 2] else 2 * b - a
        val from = (b - before) / 2
        val to = (after - a) / 2
        val square = t * t
        val cube = square * t
        return (
            (2 * cube - 3 * square + 1) * a + (cube - 2 * square + t) * from +
                (3 * square - 2 * cube) * b + (cube - square) * to
            ).coerceIn(0f, 1f)
    }
}
