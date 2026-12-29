package app.absentmotion.ui.cosmos

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosMotion
import app.absentmotion.ui.theme.CosmosType
import java.util.Locale

internal val CosmosMaxColumnWidth = 420.dp
internal val CosmosSideMargin = 22.dp
internal val CosmosTouchSize = 44.dp
internal const val CosmosRefWidthDp = 360f

/** Centers content inside a max-420dp column on the flat Cosmos light ground. */
@Composable
internal fun CosmosLightColumn(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.(colWidth: Dp) -> Unit,
) {
    Box(
        modifier.fillMaxSize().background(Am.CosmosLight.ground),
        contentAlignment = Alignment.TopCenter,
    ) {
        androidx.compose.foundation.layout.BoxWithConstraints(
            Modifier.widthIn(max = CosmosMaxColumnWidth).fillMaxWidth().fillMaxHeight(),
        ) {
            content(maxWidth)
        }
    }
}

/** Fades a Cosmos screen in over 200 ms with a 12 dp rise (docs/DESIGN.md). */
@Composable
internal fun Modifier.cosmosScreenEnter(): Modifier {
    val progress = remember { Animatable(0f) }
    val risePx = with(LocalDensity.current) { 12.dp.toPx() }
    LaunchedEffect(Unit) { progress.animateTo(1f, CosmosMotion.screenEnter()) }
    return graphicsLayer {
        val t = progress.value
        alpha = t
        translationY = (1f - t) * risePx
    }
}

/** One-family 22dp, 1.6dp stroke, round-end icons matching docs/ref/mock/mock.html. */
@Composable
internal fun CosmosBackIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val u = size.minDimension / 24f
        val path = Path().apply {
            moveTo(15f * u, 5f * u)
            lineTo(8f * u, 12f * u)
            lineTo(15f * u, 19f * u)
        }
        drawPath(path, color, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun CosmosSettingsIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val u = size.minDimension / 22f
        val stroke = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawLine(color, Offset(2f * u, 7f * u), Offset(13f * u, 7f * u), stroke.width, StrokeCap.Round)
        drawLine(color, Offset(19f * u, 7f * u), Offset(20f * u, 7f * u), stroke.width, StrokeCap.Round)
        drawLine(color, Offset(2f * u, 15f * u), Offset(3f * u, 15f * u), stroke.width, StrokeCap.Round)
        drawLine(color, Offset(9f * u, 15f * u), Offset(20f * u, 15f * u), stroke.width, StrokeCap.Round)
        drawCircle(color, 2.4f * u, Offset(16f * u, 7f * u), style = stroke)
        drawCircle(color, 2.4f * u, Offset(6f * u, 15f * u), style = stroke)
    }
}

@Composable
internal fun CosmosCheckIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val u = size.minDimension / 24f
        val path = Path().apply {
            moveTo(5f * u, 12f * u)
            lineTo(10f * u, 17f * u)
            lineTo(20f * u, 7f * u)
        }
        drawPath(path, color, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun CosmosBackButton(description: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = Am.CosmosLight.ink) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier
            .size(CosmosTouchSize)
            .clickable(source, null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        CosmosBackIcon(tint)
    }
}

/** Primary pill button on light screens: flat ink fill (#251A21), height 50dp, radius 25dp. */
@Composable
internal fun CosmosPrimaryButton(
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    outlined: Boolean = false,
    onClick: () -> Unit,
) {
    val light = Am.CosmosLight
    val shape = RoundedCornerShape(25.dp)
    val bg = if (outlined) Color.Transparent else light.ink.copy(alpha = if (enabled) 1f else 0.35f)
    val fg = if (outlined) light.ink.copy(alpha = if (enabled) 1f else 0.35f) else light.onInk
    val borderMod = if (outlined) Modifier.border(1.dp, light.soft.copy(alpha = 0.35f), shape) else Modifier
    Box(
        modifier
            .height(50.dp)
            .clip(shape)
            .background(bg)
            .then(borderMod)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = fg,
            style = CosmosType.Button,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Short duration format matching mock: 0:24, 0:41, 1:05, 1:02:03. */
internal fun formatShortDuration(ms: Int): String {
    val totalSec = ((ms.coerceAtLeast(0) + 500) / 1000)
    val h = totalSec / 3600
    val m = (totalSec / 60) % 60
    val s = totalSec % 60
    return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.ROOT, "%d:%02d", m, s)
}

/** Project card width at fixed 210dp height, clamped between 118 and 200 dp (P21 spec). */
internal fun projectCardWidthDp(width: Int, height: Int): Float {
    if (width <= 0 || height <= 0) return 148f
    return (210f * width / height).coerceIn(118f, 200f)
}

/** Forces dark status bar icons over #FDF8F3 cream screens and restores prior state on exit. */
@Composable
internal fun CosmosLightBarsEffect() {
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(view) {
        val activity = view.context as? androidx.activity.ComponentActivity
        val before = app.absentmotion.platform.SystemBars.cover
        activity?.let { app.absentmotion.platform.SystemBars.cover(it, true) }
        onDispose { activity?.let { app.absentmotion.platform.SystemBars.cover(it, before) } }
    }
}
