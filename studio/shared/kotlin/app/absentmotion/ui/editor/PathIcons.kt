package app.absentmotion.ui.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

internal object PathIcons {
    val PathClosed = vec("PathClosed", 23f, 23f, 24f, 24f) {
        stroke("M4.5 12A7.5 7.5 0 1 0 19.5 12A7.5 7.5 0 1 0 4.5 12Z", 1.5f)
        fill("M10 4.5A2 2 0 1 0 14 4.5A2 2 0 1 0 10 4.5ZM17.5 12A2 2 0 1 0 21.5 12A2 2 0 1 0 17.5 12ZM10 19.5A2 2 0 1 0 14 19.5A2 2 0 1 0 10 19.5ZM2.5 12" +
            "A2 2 0 1 0 6.5 12A2 2 0 1 0 2.5 12Z")
    }

    val PathOpen = vec("PathOpen", 23f, 23f, 24f, 24f) {
        stroke("M12 4.5A7.5 7.5 0 1 1 4.5 12", 1.5f)
        fill("M10 4.5A2 2 0 1 0 14 4.5A2 2 0 1 0 10 4.5ZM17.5 12A2 2 0 1 0 21.5 12A2 2 0 1 0 17.5 12ZM10 19.5A2 2 0 1 0 14 19.5A2 2 0 1 0 10 19.5ZM2.5 12" +
            "A2 2 0 1 0 6.5 12A2 2 0 1 0 2.5 12Z")
    }

    val VertexCurved = vec("VertexCurved", 25f, 13f, 25f, 13f) {
        stroke("M2 11.5C6 3 19 3 23 11.5", 1.2f, 0.3f)
        stroke("M4 6.5H21M10.1 6.5A2.4 2.4 0 1 0 14.9 6.5A2.4 2.4 0 1 0 10.1 6.5Z", 1.5f)
        fill("M2.1 6.5A1.9 1.9 0 1 0 5.9 6.5A1.9 1.9 0 1 0 2.1 6.5ZM19.1 6.5A1.9 1.9 0 1 0 22.9 6.5A1.9 1.9 0 1 0 19.1 6.5Z")
    }

    val VertexSharp = vec("VertexSharp", 22f, 13f, 22f, 13f) {
        stroke("M2.5 11L11 3.2L19.5 11", 1.2f, 0.3f)
        stroke("M9.4 4.7L4.9 9.2M12.6 4.7L17.1 9.2M9.3 1.1L12.7 1.1A0.6 0.6 0 0 1 13.3 1.7L13.3 5.1A0.6 0.6 0 0 1 12.7 5.7L9.3 5.7A0.6 0.6 0 0 1 8.7 5.1L8.7 1.7" +
            "A0.6 0.6 0 0 1 9.3 1.1Z", 1.5f)
        fill("M2.9 8.7L5.5 8.7A0.5 0.5 0 0 1 6 9.2L6 11.8A0.5 0.5 0 0 1 5.5 12.3L2.9 12.3A0.5 0.5 0 0 1 2.4 11.8L2.4 9.2A0.5 0.5 0 0 1 2.9 8.7ZM16.5 8.7L19.1 8.7" +
            "A0.5 0.5 0 0 1 19.6 9.2L19.6 11.8A0.5 0.5 0 0 1 19.1 12.3L16.5 12.3A0.5 0.5 0 0 1 16 11.8L16 9.2A0.5 0.5 0 0 1 16.5 8.7Z")
    }

    val DeletePoint = vec("DeletePoint", 16.25f, 16.25f, 24f, 24f) {
        stroke("M2 12A10 10 0 1 0 22 12A10 10 0 1 0 2 12ZM8 12L16 12", 2.2f)
    }

    val AddPoint = vec("AddPoint", 20f, 20f, 24f, 24f) {
        stroke("M2 12A10 10 0 1 0 22 12A10 10 0 1 0 2 12ZM8 12L16 12M12 8L12 16", 2.2f)
    }

    val SizeDot = vec("SizeDot", 22f, 22f, 22f, 22f) {
        fill("M1 11A10 10 0 1 0 21 11A10 10 0 1 0 1 11Z", 0.2f)
        fill("M4.2 11A6.8 6.8 0 1 0 17.8 11A6.8 6.8 0 1 0 4.2 11Z", 0.3f)
        fill("M7.2 11A3.8 3.8 0 1 0 14.8 11A3.8 3.8 0 1 0 7.2 11Z", 0.45f)
    }

    val Tune = vec("Tune", 24f, 24f, 24f, 24f) {
        stroke("M4 7H10M14 7H20M4 17H6M10 17H20M12 4.5V9.5M8 14.5V19.5", 1.7f)
    }

    val Prev = vec("Prev", 24f, 24f, 24f, 24f) {
        stroke("M15 18L9 12L15 6", 2.2f)
    }

    val Next = vec("Next", 24f, 24f, 24f, 24f) {
        stroke("M9 18L15 12L9 6", 2.2f)
    }

    private fun vec(name: String, width: Float, height: Float, vw: Float, vh: Float, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(name, width.dp, height.dp, vw, vh).apply(block).build()

    private fun ImageVector.Builder.stroke(path: String, width: Float, alpha: Float = 1f) = addPath(
        addPathNodes(path), stroke = SolidColor(Color.Black), strokeAlpha = alpha, strokeLineWidth = width,
        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
    )

    private fun ImageVector.Builder.fill(path: String, alpha: Float = 1f) = addPath(
        addPathNodes(path), fill = SolidColor(Color.Black), fillAlpha = alpha, pathFillType = PathFillType.NonZero,
    )
}
