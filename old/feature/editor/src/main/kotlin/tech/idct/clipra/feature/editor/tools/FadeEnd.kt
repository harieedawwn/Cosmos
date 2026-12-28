package tech.idct.clipra.feature.editor.tools

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/** A row that goes on past the right edge fades out there, so it never stops in mid letter. */
internal fun Modifier.fadeEnd(scroll: ScrollState): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        if (!scroll.canScrollForward) return@drawWithContent
        val from = size.width - 24.dp.toPx()
        drawRect(
            brush = Brush.horizontalGradient(
                listOf(Color.Black, Color.Transparent),
                startX = from,
                endX = size.width,
            ),
            topLeft = Offset(from, 0f),
            size = Size(24.dp.toPx(), size.height),
            blendMode = BlendMode.DstIn,
        )
    }

/** [fadeEnd], with a small arrow on the fade: what is cut off there would pass for the end. */
internal fun Modifier.moreAtEnd(scroll: ScrollState, color: Color): Modifier = drawWithContent {
    drawContent()
    if (!scroll.canScrollForward) return@drawWithContent
    val high = 4.dp.toPx()
    val tip = Offset(size.width - 2.dp.toPx(), size.height / 2)
    val line = 1.8.dp.toPx()
    drawLine(color, tip, tip + Offset(-high, -high), line, StrokeCap.Round)
    drawLine(color, tip, tip + Offset(-high, high), line, StrokeCap.Round)
}.padding(end = 6.dp).fadeEnd(scroll)
