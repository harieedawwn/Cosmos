package app.absentmotion.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Exact type scale from docs/DESIGN.md using Be Vietnam Pro only.
 * Tracking is -0.35 sp at 21 sp titles, 0 sp elsewhere.
 */
object CosmosType {
    val Value = TextStyle(
        fontFamily = BeVietnamPro,
        fontSize = 30.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum",
    )

    val Title = TextStyle(
        fontFamily = BeVietnamPro,
        fontSize = 21.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.35).sp,
        lineHeight = 28.5.sp,
    )

    val SilkLabel = TextStyle(
        fontFamily = BeVietnamPro,
        fontSize = 21.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.35).sp,
        lineHeight = 24.4.sp,
    )

    val Row = TextStyle(
        fontFamily = BeVietnamPro,
        fontSize = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp,
        lineHeight = 22.sp,
    )

    val Button = TextStyle(
        fontFamily = BeVietnamPro,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp,
        lineHeight = 22.sp,
    )

    val Section = TextStyle(
        fontFamily = BeVietnamPro,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp,
        lineHeight = 20.5.sp,
    )

    val Mode = TextStyle(
        fontFamily = BeVietnamPro,
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp,
        lineHeight = 20.5.sp,
    )

    val Tab = TextStyle(
        fontFamily = BeVietnamPro,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp,
        lineHeight = 19.sp,
    )

    val DetailMedium = TextStyle(
        fontFamily = BeVietnamPro,
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.sp,
        lineHeight = 19.sp,
    )

    val Caption = TextStyle(
        fontFamily = BeVietnamPro,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp,
        lineHeight = 18.sp,
    )

    val Detail = TextStyle(
        fontFamily = BeVietnamPro,
        fontSize = 12.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.sp,
        lineHeight = 16.5.sp,
    )

    val DetailNum = Detail.copy(fontFeatureSettings = "tnum")

    val Tool = TextStyle(
        fontFamily = BeVietnamPro,
        fontSize = 11.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.sp,
        lineHeight = 15.sp,
    )
}
