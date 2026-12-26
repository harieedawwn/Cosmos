package tech.idct.clipra.core.engine.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.LruCache
import tech.idct.clipra.core.model.ShapeKind
import tech.idct.clipra.core.model.ShapeSpec

/** Draws a shape clip as a clear picture of the whole frame, as text is, for both renders. */
object ShapeDrawer {
    private data class Key(val spec: ShapeSpec, val width: Int, val height: Int)

    /** The last few, so an edit elsewhere doesn't draw them again. */
    private val drawn = LruCache<Key, Bitmap>(KEPT)

    fun draw(spec: ShapeSpec, width: Int, height: Int): Bitmap {
        val key = Key(spec, width, height)
        drawn[key]?.let { return it }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        drawInto(bitmap, spec)
        drawn.put(key, bitmap)
        return bitmap
    }

    /** Draws [spec] over all of [bitmap], which is the whole frame at any size. */
    fun drawInto(bitmap: Bitmap, spec: ShapeSpec) {
        bitmap.eraseColor(Color.TRANSPARENT)
        val at = spec.drawnIn(bitmap.width.toFloat(), bitmap.height.toFloat())
        paint(Canvas(bitmap), spec, at)
    }

    private fun paint(canvas: Canvas, spec: ShapeSpec, at: ShapeSpec.Drawn) {
        val fill = spec.fill?.let { color ->
            Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color.toInt() }
        }
        val stroke = spec.stroke?.let { color ->
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color.toInt()
                style = Paint.Style.STROKE
                strokeWidth = at.strokeWidth
                strokeCap = Paint.Cap.ROUND
            }
        }
        for (paint in listOfNotNull(fill, stroke)) {
            when (spec.kind) {
                ShapeKind.Line -> if (paint === stroke) {
                    canvas.drawLine(at.left, at.top, at.right, at.bottom, paint)
                }

                ShapeKind.Oval -> canvas.drawOval(at.left, at.top, at.right, at.bottom, paint)

                ShapeKind.Rectangle, ShapeKind.Rounded -> canvas.drawRoundRect(
                    at.left,
                    at.top,
                    at.right,
                    at.bottom,
                    at.radius,
                    at.radius,
                    paint,
                )
            }
        }
    }

    private const val KEPT = 4
}
