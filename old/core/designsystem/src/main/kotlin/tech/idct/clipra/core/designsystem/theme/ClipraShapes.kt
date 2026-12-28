package tech.idct.clipra.core.designsystem.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** Corner radii of docs/DESIGN.md. */
@Immutable
data class ClipraShapes(
    val chip: Shape = CircleShape,
    val card: Shape = RoundedCornerShape(16.dp),
    val cardLarge: Shape = RoundedCornerShape(20.dp),
    val button: Shape = RoundedCornerShape(14.dp),
    val buttonLarge: Shape = RoundedCornerShape(16.dp),
    val segmentContainer: Shape = RoundedCornerShape(14.dp),
    val segment: Shape = RoundedCornerShape(10.dp),
    val clip: Shape = RoundedCornerShape(9.dp),
    val pad: Shape = RoundedCornerShape(20.dp),
    val silk: Shape = RoundedCornerShape(28.dp),
    /** The tools' tray, which runs off the bottom of the screen. */
    val tray: Shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    val thumb: Shape = RoundedCornerShape(6.dp),
)
