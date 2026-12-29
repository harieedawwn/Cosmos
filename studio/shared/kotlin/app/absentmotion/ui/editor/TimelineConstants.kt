package app.absentmotion.ui.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.absentmotion.ui.theme.Am


internal val RulerHeight = 42.dp
internal val TrackHeight get() = (if (false) 30.dp else 28.dp) * app.absentmotion.library.TimelineRows.factor


internal val PlayheadWidth = 1.5.dp
internal val TickWidth = 1.dp
internal val TickShort = 5.dp
internal val TickHalfSecond = 12.dp
internal val TickSecond = 18.dp
internal const val MIN_TICK_GAP_DP = 3f

internal val PillWidth = 70.dp
internal val PillTop = 17.8.dp
internal val PillHeight = 16.7.dp
internal val PillNotch = 5.dp

internal val ReadoutHalfWidth = PillWidth / 2 + 12.dp
internal val NoteGap = 3.dp
internal val NotePad = 5.dp
internal val PillInset = 2.dp
internal const val SelectedRowShade = 0.16f
internal val ReadoutTop = PillTop + PillHeight / 2 - 24.dp

internal val BookmarkColor get() = Am.Bookmark
internal const val BOOKMARK_ALPHA = 0.58f
internal val BookmarkLineWidth = 0.7.dp
internal val BookmarkFlagTop = 2.1.dp
internal val BookmarkFlagBottom = 5.dp
internal val BookmarkFlagSide = 2.1.dp
internal val BookmarkPeakHalf = 2.5.dp
internal val PillOutline = 1.1.dp

internal var lockReveal by mutableFloatStateOf(0f)
internal val HeaderWidth: Dp get() = 62.dp + LockZone * lockReveal
internal val HeaderInset = 1.dp
internal val TagStripWidth = 2.1.dp
internal val EyeZone = 36.dp
internal val EyeCentre = 17.dp
internal val LockZone = 22.dp
internal val LockCentre = 45.dp
internal val ThumbLeft: Dp get() = EyeZone + LockZone * lockReveal
internal val ThumbSize = 16.dp
internal val ClipTrim = 8.dp
internal val DeskClipTrim = 12.dp
internal const val HIDDEN_ALPHA = 0.55f
internal val ClipGap = 1.dp
internal val ThinClip = 4.dp
internal val PictureClip = 24.dp

internal val BarInset = 2.5.dp
internal val BarRadius get() = if (false) 4.dp else 2.dp
internal val BarShadowHeight = 2.dp
internal val LabelInset = 14.dp
internal val MaxLabel get() = if (false) 240.dp else 120.dp

internal val ProxyLineHeight = 2.dp
internal val ProxyLineInset = 1.dp

internal val GripZone = 30.dp
internal val GripGap = 1.8.dp

internal val HandleInset = 9.dp
internal val HandleZone = 22.dp

internal val MultiBarHeight = 48.dp

internal val SnapZone = 8.dp
internal val SnapLine = 1.dp
internal val ScrubSnapEscape = 500.dp

internal const val CLIP_LIFT = 1.02f
internal const val LIFT_DIM = 0.3f
internal const val LIFT_SHADOW_ALPHA = 0.07f
internal val LiftShadowStep = 1.5.dp
internal const val TL_LIFT_MS = 100
internal const val TL_SLIDE_MS = 120
internal const val TL_DROP_MS = 150
internal val PushZone get() = if (false) 28.dp else 56.dp
internal const val PUSH_SLOWEST_ROWS = 1f
internal const val PUSH_FASTEST_ROWS = 12f
internal const val PUSH_MAX_STEP_S = 0.1f

internal const val MIN_ZOOM = 10f
internal const val FAR_OUT_MS = 600_000f
internal const val MAX_ZOOM = 1000f

internal val TickColor get() = Am.Line
internal val CacheBarColor = Color(0xFF45C46A)
internal val CacheBarHeight = 3.dp
internal val RulerMajor get() = Am.Inactive
internal val RulerMinor get() = Am.Inactive.copy(alpha = 0.7f)
internal val RetimeMarkColor get() = Am.Gold.copy(alpha = 0.67f)
internal val PillColor get() = Am.Button
internal val HeaderFill get() = Am.Button
internal val HeaderEdge get() = Am.Line
internal val BarStripe get() = Am.LayerBarStripe
internal val TextBar get() = Am.TextBar
internal val TextStripe get() = Am.TextBarStripe
internal val CameraBar = Color(0xFFC32F5B)
internal val CameraStripe = Color(0xFFC83D66)
internal val BarShadow get() = Am.PreviewBg
internal val GripColor get() = Am.Inactive
internal val HandleColor get() = Am.Inactive
internal val LimitColor get() = Am.Warning
internal val SnapColor get() = Am.Accent


internal class TimelineStyles(font: androidx.compose.ui.text.font.FontFamily?, cosmosSide: app.absentmotion.ui.theme.CosmosSide? = null) {
    private val labelFont = if (cosmosSide != null) app.absentmotion.ui.theme.BeVietnamPro else font
    val ruler = TextStyle(color = Am.OnDarkDim, fontSize = 12.sp, fontFamily = labelFont)
    val timecode = TextStyle(color = Am.OnDark, fontSize = 14.sp, fontFamily = labelFont)
    val label = TextStyle(
        color = if (cosmosSide != null) Am.side(cosmosSide).onTitleBar else Am.OnBar,
        fontSize = if (cosmosSide != null) 12.sp else 11.sp,
        fontWeight = if (cosmosSide != null) androidx.compose.ui.text.font.FontWeight.Medium else null,
        fontFamily = labelFont,
        textDirection = androidx.compose.ui.text.style.TextDirection.Content,
    )
    val mediaLabel = label.copy(color = Color.White, fontWeight = if (cosmosSide != null) androidx.compose.ui.text.font.FontWeight.Medium else null)
    val audioLabel = label.copy(color = if (cosmosSide != null) Am.side(cosmosSide).soundWave else Am.OnAudioBar)
    val header = TextStyle(color = Am.OnDark, fontSize = 13.sp, fontFamily = labelFont)
    val hiddenHeader = TextStyle(color = Am.OnDarkDim, fontSize = 13.sp, fontFamily = labelFont)
    val keyNote = TextStyle(color = if (cosmosSide != null) Am.side(cosmosSide).accent else Am.Accent, fontSize = 12.sp, fontFamily = labelFont, fontFeatureSettings = "tnum")
}

internal val CosmosRulerHeight = 8.dp
internal val CosmosMainRowHeight = 50.dp
internal val CosmosSlimRowHeight = 26.dp
internal val CosmosEffectRowHeight = 30.dp
internal val CosmosRowGap = 8.dp
internal val CosmosBarRadius = 7.dp
internal val CosmosClipGap = 2.dp
internal val CosmosKeyframeSize = 10.dp

internal const val STRIP_WINDOW_MS = 2000f
internal const val GLIDE_REST_MS = 150

internal const val KEY_MOVE = "keyframe-move"
internal const val MOVE_EDIT = "clip-move"

internal val KeyFaint = DpSize(6.4.dp, 9.6.dp)
internal val KeyOther = DpSize(9.25.dp, 14.6.dp)
internal val KeyHere = DpSize(12.1.dp, 18.5.dp)
internal val KeyGrab = 14.dp
internal val GripStub = 2.5.dp

internal val MacOs = false

