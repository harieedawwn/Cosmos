package tech.idct.clipra.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class ShapeKind { Rectangle, Rounded, Oval, Line }

/**
 * A drawn shape, centred in the frame before the clip's transform moves it. Lengths are in
 * fractions of the frame's shorter side, so a circle is round in every format. Colours are ARGB;
 * null leaves the fill or the stroke out. A line is [width] long and has only a stroke.
 */
@Serializable
data class ShapeSpec(
    val kind: ShapeKind,
    val width: Float = 0.5f,
    val height: Float = 0.5f,
    val fill: Long? = 0xFFF4F3EF,
    val stroke: Long? = null,
    val strokeWidth: Float = 0.02f,
    /** How round the corners of [ShapeKind.Rounded] are, 0 to 1 (a half circle). */
    val corner: Float = 0.3f,
) {
    /** The shape in pixels of a frame of [frameWidth] by [frameHeight]. */
    fun drawnIn(frameWidth: Float, frameHeight: Float): Drawn {
        val side = minOf(frameWidth, frameHeight)
        val w = width * side
        val h = if (kind == ShapeKind.Line) 0f else height * side
        return Drawn(
            left = (frameWidth - w) / 2,
            top = (frameHeight - h) / 2,
            right = (frameWidth + w) / 2,
            bottom = (frameHeight + h) / 2,
            strokeWidth = strokeWidth * side,
            radius = if (kind == ShapeKind.Rounded) minOf(w, h) / 2 * corner else 0f,
        )
    }

    data class Drawn(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
        val strokeWidth: Float,
        val radius: Float,
    )

    companion object {
        /** A new [kind] as it is added. */
        fun new(kind: ShapeKind): ShapeSpec = when (kind) {
            ShapeKind.Line -> ShapeSpec(kind, height = 0f, fill = null, stroke = 0xFFF4F3EF)
            ShapeKind.Rectangle, ShapeKind.Rounded -> ShapeSpec(kind, width = 0.6f, height = 0.4f)
            ShapeKind.Oval -> ShapeSpec(kind)
        }
    }
}
