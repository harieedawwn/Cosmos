package app.absentmotion.ui.cosmos

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * One-family 22dp, 1.6dp stroke, round-end icons matching docs/ref/mock/mock.html.
 * Filled only for Play/Pause.
 */
@Composable
internal fun CosmosPlayGlyph(playing: Boolean, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        if (playing) {
            val w = 4.6f * sx
            val h = 15.5f * sy
            val y = (size.height - h) / 2f
            drawRoundRect(color, Offset(5.5f * sx, y), Size(w, h), CornerRadius(1.5f * sx))
            drawRoundRect(color, Offset(13.9f * sx, y), Size(w, h), CornerRadius(1.5f * sx))
        } else {
            val path = Path().apply {
                moveTo(5.5f * sx, 3.5f * sy)
                lineTo(19.5f * sx, 12f * sy)
                lineTo(5.5f * sx, 20.5f * sy)
                close()
            }
            drawPath(path, color)
            drawPath(path, color, style = Stroke(1.6.dp.toPx(), join = StrokeJoin.Round))
        }
    }
}

@Composable
internal fun CosmosIcon(kind: CosmosToolIcon, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val u = size.minDimension / 24f
        val stroke = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (kind) {
            CosmosToolIcon.Undo -> drawUndo(u, color, stroke)
            CosmosToolIcon.Redo -> drawRedo(u, color, stroke)
            CosmosToolIcon.Cut -> drawScissors(u, color, stroke)
            CosmosToolIcon.Sound -> drawMusic(u, color, stroke)
            CosmosToolIcon.Text -> drawTextGlyph(u, color, stroke)
            CosmosToolIcon.Layer -> drawLayers(u, color, stroke)
            CosmosToolIcon.Color -> drawColourCircles(u, color, stroke)
            CosmosToolIcon.Transition -> drawTransition(u, color, stroke)
            CosmosToolIcon.Motion -> drawMotion(u, color, stroke)
            CosmosToolIcon.Shape -> drawShape(u, color, stroke)
            CosmosToolIcon.Mask -> drawMask(u, color, stroke)
            CosmosToolIcon.Blend -> drawBlend(u, color, stroke)
            CosmosToolIcon.Effect -> drawEffectSpark(u, color, stroke)
        }
    }
}

internal enum class CosmosToolIcon {
    Undo, Redo, Cut, Sound, Text, Layer, Color, Transition, Motion, Shape, Mask, Blend, Effect,
}

private fun DrawScope.drawUndo(u: Float, color: Color, stroke: Stroke) {
    val p = Path().apply {
        moveTo(9f * u, 14f * u)
        lineTo(4f * u, 9f * u)
        lineTo(9f * u, 4f * u)
        moveTo(4f * u, 9f * u)
        lineTo(14f * u, 9f * u)
        cubicTo(19f * u, 9f * u, 20f * u, 12.5f * u, 20f * u, 15f * u)
        cubicTo(20f * u, 18.5f * u, 17f * u, 21f * u, 14f * u, 21f * u)
        lineTo(11f * u, 21f * u)
    }
    drawPath(p, color, style = stroke)
}

private fun DrawScope.drawRedo(u: Float, color: Color, stroke: Stroke) {
    val p = Path().apply {
        moveTo(15f * u, 14f * u)
        lineTo(20f * u, 9f * u)
        lineTo(15f * u, 4f * u)
        moveTo(20f * u, 9f * u)
        lineTo(10f * u, 9f * u)
        cubicTo(5f * u, 9f * u, 4f * u, 12.5f * u, 4f * u, 15f * u)
        cubicTo(4f * u, 18.5f * u, 7f * u, 21f * u, 10f * u, 21f * u)
        lineTo(13f * u, 21f * u)
    }
    drawPath(p, color, style = stroke)
}

private fun DrawScope.drawScissors(u: Float, color: Color, stroke: Stroke) {
    drawCircle(color, 2.5f * u, Offset(6f * u, 7f * u), style = stroke)
    drawCircle(color, 2.5f * u, Offset(6f * u, 17f * u), style = stroke)
    drawLine(color, Offset(8f * u, 8.5f * u), Offset(20f * u, 17f * u), stroke.width, StrokeCap.Round)
    drawLine(color, Offset(8f * u, 15.5f * u), Offset(20f * u, 7f * u), stroke.width, StrokeCap.Round)
}

private fun DrawScope.drawMusic(u: Float, color: Color, stroke: Stroke) {
    val p = Path().apply {
        moveTo(9f * u, 18f * u)
        lineTo(9f * u, 6f * u)
        lineTo(19f * u, 4f * u)
        lineTo(19f * u, 16f * u)
    }
    drawPath(p, color, style = stroke)
    drawCircle(color, 2.5f * u, Offset(6.5f * u, 18f * u), style = stroke)
    drawCircle(color, 2.5f * u, Offset(16.5f * u, 16f * u), style = stroke)
}

private fun DrawScope.drawTextGlyph(u: Float, color: Color, stroke: Stroke) {
    drawLine(color, Offset(5f * u, 6f * u), Offset(19f * u, 6f * u), stroke.width, StrokeCap.Round)
    drawLine(color, Offset(12f * u, 6f * u), Offset(12f * u, 19f * u), stroke.width, StrokeCap.Round)
}

private fun DrawScope.drawLayers(u: Float, color: Color, stroke: Stroke) {
    val top = Path().apply {
        moveTo(12f * u, 4f * u)
        lineTo(21f * u, 9f * u)
        lineTo(12f * u, 14f * u)
        lineTo(3f * u, 9f * u)
        close()
    }
    val bottom = Path().apply {
        moveTo(3f * u, 14f * u)
        lineTo(12f * u, 19f * u)
        lineTo(21f * u, 14f * u)
    }
    drawPath(top, color, style = stroke)
    drawPath(bottom, color, style = stroke)
}

private fun DrawScope.drawColourCircles(u: Float, color: Color, stroke: Stroke) {
    drawCircle(color, 5f * u, Offset(12f * u, 9f * u), style = stroke)
    drawCircle(color, 5f * u, Offset(8.5f * u, 15f * u), style = stroke)
    drawCircle(color, 5f * u, Offset(15.5f * u, 15f * u), style = stroke)
}

private fun DrawScope.drawTransition(u: Float, color: Color, stroke: Stroke) {
    val left = Path().apply {
        moveTo(4f * u, 6f * u)
        lineTo(4f * u, 18f * u)
        lineTo(11f * u, 12f * u)
        close()
    }
    val right = Path().apply {
        moveTo(20f * u, 6f * u)
        lineTo(20f * u, 18f * u)
        lineTo(13f * u, 12f * u)
        close()
    }
    drawPath(left, color, style = stroke)
    drawPath(right, color, style = stroke)
}

private fun DrawScope.drawMotion(u: Float, color: Color, stroke: Stroke) {
    val d = Path().apply {
        moveTo(12f * u, 4f * u)
        lineTo(20f * u, 12f * u)
        lineTo(12f * u, 20f * u)
        lineTo(4f * u, 12f * u)
        close()
    }
    drawPath(d, color, style = stroke)
    drawLine(color, Offset(12f * u, 9f * u), Offset(12f * u, 15f * u), stroke.width, StrokeCap.Round)
    drawLine(color, Offset(9f * u, 12f * u), Offset(15f * u, 12f * u), stroke.width, StrokeCap.Round)
}

private fun DrawScope.drawShape(u: Float, color: Color, stroke: Stroke) {
    drawRoundRect(color, Offset(4f * u, 4f * u), Size(9f * u, 9f * u), CornerRadius(2f * u), style = stroke)
    drawCircle(color, 5f * u, Offset(15f * u, 15f * u), style = stroke)
}

private fun DrawScope.drawMask(u: Float, color: Color, stroke: Stroke) {
    drawRoundRect(color, Offset(4f * u, 5f * u), Size(16f * u, 14f * u), CornerRadius(3f * u), style = stroke)
    drawCircle(color, 4f * u, Offset(12f * u, 12f * u), style = stroke)
}

private fun DrawScope.drawBlend(u: Float, color: Color, stroke: Stroke) {
    drawCircle(color, 6f * u, Offset(9.5f * u, 12f * u), style = stroke)
    drawCircle(color, 6f * u, Offset(14.5f * u, 12f * u), style = stroke)
}

private fun DrawScope.drawEffectSpark(u: Float, color: Color, stroke: Stroke) {
    val star = Path().apply {
        moveTo(12f * u, 3.5f * u)
        quadraticTo(13.2f * u, 10.8f * u, 20.5f * u, 12f * u)
        quadraticTo(13.2f * u, 13.2f * u, 12f * u, 20.5f * u)
        quadraticTo(10.8f * u, 13.2f * u, 3.5f * u, 12f * u)
        quadraticTo(10.8f * u, 10.8f * u, 12f * u, 3.5f * u)
        close()
    }
    drawPath(star, color, style = stroke)
}
