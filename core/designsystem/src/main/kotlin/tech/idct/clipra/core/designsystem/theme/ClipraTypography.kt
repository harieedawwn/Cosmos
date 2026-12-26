package tech.idct.clipra.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import tech.idct.clipra.core.fonts.R as FontsR

/** Be Vietnam Pro (OFL) for everything on screen: drawn for Vietnamese, with even digits. */
val BeVietnamPro: FontFamily = FontFamily(
    Font(FontsR.font.be_vietnam_pro_400, FontWeight(400)),
    Font(FontsR.font.be_vietnam_pro_500, FontWeight(500)),
    Font(FontsR.font.be_vietnam_pro_600, FontWeight(600)),
    Font(FontsR.font.be_vietnam_pro_700, FontWeight(700)),
)

/** The text styles of docs/DESIGN.md. */
@Immutable
data class ClipraTypography(
    val heroTitle: TextStyle,
    val screenTitle: TextStyle,
    val cardTitle: TextStyle,
    val sectionTitle: TextStyle,
    val brand: TextStyle,
    val headerTitle: TextStyle,
    val sectionLabel: TextStyle,
    val body: TextStyle,
    val bodyStrong: TextStyle,
    val caption: TextStyle,
    val label: TextStyle,
    val button: TextStyle,
    val primaryButton: TextStyle,
    val chip: TextStyle,
    val toolLabel: TextStyle,
    val navLabel: TextStyle,
    val meta: TextStyle,
    val metaStrong: TextStyle,
    val clipLabel: TextStyle,
    val clipTitle: TextStyle,
    val numberLarge: TextStyle,
    val numberMedium: TextStyle,
)

private fun text(size: Int, weight: Int, lineHeight: Float = 1.35f) = TextStyle(
    fontFamily = BeVietnamPro,
    fontWeight = FontWeight(weight),
    fontSize = size.sp,
    lineHeight = (size * lineHeight).sp,
)

/** Digits of one width, so a running number does not shake. */
private fun number(size: Int, weight: Int) =
    text(size, weight, lineHeight = 1.3f).copy(fontFeatureSettings = "tnum")

val ClipraDefaultTypography = ClipraTypography(
    heroTitle = text(34, 700, lineHeight = 1.2f),
    screenTitle = text(22, 700, lineHeight = 1.2f),
    cardTitle = text(22, 700, lineHeight = 1.2f),
    sectionTitle = text(18, 700),
    brand = text(22, 700, lineHeight = 1.2f),
    headerTitle = text(15, 600),
    sectionLabel = text(13, 600),
    body = text(14, 500),
    bodyStrong = text(15, 600),
    caption = text(12, 400),
    label = text(13, 500),
    button = text(15, 600),
    primaryButton = text(16, 700),
    chip = text(13, 600),
    toolLabel = text(12, 500, lineHeight = 1.25f),
    navLabel = text(12, 600),
    meta = number(12, 400),
    metaStrong = number(15, 600),
    clipLabel = number(11, 600),
    clipTitle = text(12, 600),
    numberLarge = number(56, 700),
    numberMedium = number(34, 700),
)
