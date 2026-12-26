package tech.idct.clipra.feedback

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import tech.idct.clipra.core.designsystem.theme.EditColors
import tech.idct.clipra.core.designsystem.theme.PorcelainColors

/**
 * What the user drew on the picture, each stroke's points as parts (0 to 1) of its width and
 * height. The line is orange with a light edge, so it shows on any picture.
 */
internal val StrokeColor = EditColors.accent
internal val StrokeEdge = PorcelainColors.surface

/** The line's width as a part of the picture's shorter side, and its edge's. */
internal const val STROKE_WIDTH = 0.012f
internal const val STROKE_EDGE_WIDTH = 0.02f

/** A copy of this picture with [strokes] on it. */
internal fun Bitmap.withStrokes(strokes: List<List<Offset>>): Bitmap {
    if (strokes.isEmpty()) return this
    val drawn = copy(Bitmap.Config.ARGB_8888, true)
    val canvas = Canvas(drawn)
    val side = minOf(width, height)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    for (stroke in strokes) {
        val path = Path()
        stroke.forEachIndexed { index, point ->
            val x = point.x * width
            val y = point.y * height
            if (index == 0) path.moveTo(x, y)
            // Also for the first point, so a tap leaves a dot.
            path.lineTo(x, y)
        }
        paint.color = StrokeEdge.toArgb()
        paint.strokeWidth = side * STROKE_EDGE_WIDTH
        canvas.drawPath(path, paint)
        paint.color = StrokeColor.toArgb()
        paint.strokeWidth = side * STROKE_WIDTH
        canvas.drawPath(path, paint)
    }
    return drawn
}
