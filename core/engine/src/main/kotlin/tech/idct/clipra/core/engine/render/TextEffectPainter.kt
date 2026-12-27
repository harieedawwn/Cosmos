package tech.idct.clipra.core.engine.render

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.StaticLayout
import android.text.TextPaint
import tech.idct.clipra.core.model.TextColors
import tech.idct.clipra.core.model.TextEffects
import tech.idct.clipra.core.model.TextSpec
import kotlin.math.max

/**
 * Draws a laid-out text in its effect (#32), as the design's CSS draws it (Text board): text
 * shadows, the last listed first, as copies of the letters moved and blurred; strokes over the
 * letters; a box behind each line. Sizes are in
 * ems of the text (the design's pixels at its 30 px preview), so an effect scales with it.
 */
internal class TextEffectPainter(
    private val layout: StaticLayout,
    private val paint: TextPaint,
    private val spec: TextSpec,
    private val card: Boolean,
) {
    private val em = paint.textSize
    private val text = spec.color.toInt()
    private val effectColor =
        (spec.effectColor ?: TextEffects.ownColor(spec.effect) ?: TextColors.BLACK).toInt()

    fun draw(canvas: Canvas) {
        when (spec.effect) {
            "outline" -> {
                // The letters over a stroke twice as wide: the same line outside them, and no
                // lines inside where the font's outlines overlap.
                stroke(canvas, effectColor, 3f)
                fill(canvas, text)
            }

            "shadow" -> {
                shadow(canvas, 0f, 8f, 18f, effectColor.at(0x8C))
                shadow(canvas, 0f, 3f, 0f, effectColor.at(0x59))
                fill(canvas, text)
            }

            "box" -> {
                // White on a yellow card, where yellow would vanish.
                val box = if (card && spec.background == TextColors.YELLOW) WHITE else YELLOW
                lines(canvas, box, padding = 0.18f * DESIGN_EM, radius = 4f)
                fill(canvas, INK)
            }

            else -> fill(canvas, text)
        }
    }

    /** The colour, as see-through as [alpha] of 255. */
    private fun Int.at(alpha: Int): Int = (this and 0xFFFFFF) or (alpha shl 24)

    /** [px] of the design's 30 px text, in pixels of this text. */
    private fun px(px: Float): Float = px / DESIGN_EM * em

    private fun fill(canvas: Canvas, color: Int) {
        paint.style = Paint.Style.FILL
        paint.color = color
        layout.draw(canvas)
    }

    private fun stroke(canvas: Canvas, color: Int, width: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = px(width)
        paint.strokeJoin = Paint.Join.ROUND
        paint.color = color
        layout.draw(canvas)
        paint.style = Paint.Style.FILL
    }

    /** A CSS text shadow: the letters in [color], moved and blurred by [blur] (its radius). */
    private fun shadow(canvas: Canvas, dx: Float, dy: Float, blur: Float, color: Int) {
        paint.style = Paint.Style.FILL
        paint.color = color
        if (blur > 0f) {
            // CSS blurs with a sigma of half the radius; Skia takes sigma = 0.577 r + 0.5.
            val sigma = px(blur) / 2
            paint.maskFilter = BlurMaskFilter(
                max(0.5f, (sigma - 0.5f) / 0.57735f),
                BlurMaskFilter.Blur.NORMAL,
            )
        }
        canvas.save()
        canvas.translate(px(dx), px(dy))
        layout.draw(canvas)
        canvas.restore()
        paint.maskFilter = null
    }

    /** Behind each line: a box, [padding] wider each side. */
    private fun lines(canvas: Canvas, color: Int, padding: Float, radius: Float) {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val pad = px(padding)
        val corner = px(radius)
        for (line in 0 until layout.lineCount) {
            val top = layout.getLineTop(line).toFloat()
            val bottom = layout.getLineBottom(line).toFloat()
            val rect = RectF(
                layout.getLineLeft(line) - pad,
                top,
                layout.getLineRight(line) + pad,
                bottom,
            )
            canvas.drawRoundRect(rect, corner, corner, fillPaint)
        }
    }

    private companion object {
        /** The design draws its text effects on 30 px text. */
        const val DESIGN_EM = 30f

        const val WHITE = 0xFFFFFFFF.toInt()
        const val YELLOW = 0xFFFFD23F.toInt()
        const val INK = 0xFF141210.toInt()
    }
}
