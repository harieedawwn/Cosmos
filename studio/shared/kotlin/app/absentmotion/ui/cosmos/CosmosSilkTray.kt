package app.absentmotion.ui.cosmos

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.absentmotion.R
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosMotion
import app.absentmotion.ui.theme.CosmosSide
import app.absentmotion.ui.theme.CosmosType
import kotlin.math.cos
import kotlin.math.sin

internal val CosmosTrayClosedHeight = 110.dp
internal val CosmosTrayEditPanelHeight = 300.dp
internal val CosmosTrayEffectPanelHeight = 312.dp
private val CosmosTrayRadius = 24.dp
private const val TURN_ANGLE_RAD = Math.PI * 48.0 / 180.0
private val EditToolLabelColor = Color(0xFFCFC6C9)
private val EffectToolLabelColor = Color(0xFFCBCBE0)

@Composable
internal fun cosmosAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
        }.getOrDefault(true)
    }
}

/**
 * The dark two-sided silk tray at the bottom of the Cosmos editor (docs/DESIGN.md).
 * - Uses real rendered silk images (`tray_edit.webp` / `tray_effect.webp`), never gradients.
 * - Edit <-> Effect turns along a 48° diagonal from the lower right with a 12dp soft edge shadow (260ms).
 * - When a panel opens, the same silk surface grows upward to 300dp (Edit) / 312dp (Effect) over 220ms
 *   and closes over 160ms; content fades in during the last 120ms.
 */
@Composable
internal fun CosmosSilkTray(
    side: CosmosSide,
    panelOpen: Boolean,
    animate: Boolean = cosmosAnimationsEnabled(),
    onEditTool: (EditTrayTool) -> Unit,
    onEffectTool: (EffectTrayTool) -> Unit,
    modifier: Modifier = Modifier,
    panelContent: @Composable BoxScope.() -> Unit,
) {
    cosmosRecompCounter?.invoke("tray")
    val editBitmap = ImageBitmap.imageResource(R.drawable.tray_edit)
    val effectBitmap = ImageBitmap.imageResource(R.drawable.tray_effect)

    val targetHeight = when {
        !panelOpen -> CosmosTrayClosedHeight
        side == CosmosSide.Effect -> CosmosTrayEffectPanelHeight
        else -> CosmosTrayEditPanelHeight
    }
    val height by if (animate) {
        animateDpAsState(
            targetValue = targetHeight,
            animationSpec = tween(
                durationMillis = if (panelOpen) CosmosMotion.TrayOpenMs else CosmosMotion.TrayCloseMs,
                easing = CosmosMotion.SilkEasing,
            ),
            label = "cosmos-tray-height",
        )
    } else {
        remember(targetHeight) { mutableStateOf(targetHeight) }
    }

    val panelAlpha = remember { Animatable(if (panelOpen) 1f else 0f) }
    LaunchedEffect(panelOpen, animate) {
        if (!animate) {
            panelAlpha.snapTo(if (panelOpen) 1f else 0f)
        } else if (panelOpen) {
            panelAlpha.animateTo(
                1f,
                tween(
                    durationMillis = CosmosMotion.TrayContentMs,
                    delayMillis = CosmosMotion.TrayContentDelayMs,
                    easing = CosmosMotion.SilkEasing,
                ),
            )
        } else {
            panelAlpha.animateTo(0f, tween(durationMillis = CosmosMotion.TrayCloseMs / 2, easing = CosmosMotion.SilkEasing))
        }
    }

    // Track previous silk side for the 48° diagonal turn animation (260ms).
    var fromSide by remember { mutableStateOf(side) }
    val turn = remember { Animatable(1f) }
    LaunchedEffect(side, animate) {
        if (side != fromSide) {
            if (!animate) {
                fromSide = side
                turn.snapTo(1f)
            } else {
                turn.snapTo(0f)
                turn.animateTo(1f, CosmosMotion.silk(CosmosMotion.ModeTurnMs))
                fromSide = side
            }
        }
    }

    val revealPath = remember { Path() }
    val trayShape = remember { RoundedCornerShape(topStart = CosmosTrayRadius, topEnd = CosmosTrayRadius) }
    val nx = remember { sin(TURN_ANGLE_RAD).toFloat() }
    val ny = remember { cos(TURN_ANGLE_RAD).toFloat() }

    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(trayShape)
            .pointerInput(Unit) {},
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val baseBitmap = if (fromSide == CosmosSide.Effect) effectBitmap else editBitmap
            val nextBitmap = if (side == CosmosSide.Effect) effectBitmap else editBitmap
            val progress = turn.value
            if (fromSide == side || progress >= 1f) {
                drawCover(nextBitmap)
            } else {
                drawCover(baseBitmap)
                val maxP = size.width * nx + size.height * ny
                val edge = (1f - progress) * maxP
                buildDiagonalHalfPlane(revealPath, size, nx, ny, edge)
                // Soft 12dp shadow along the turning diagonal edge just behind the incoming silk.
                val shadowW = 12.dp.toPx()
                val baseX = edge * nx
                val baseY = edge * ny
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent),
                        start = Offset(baseX, baseY),
                        end = Offset(baseX - nx * shadowW, baseY - ny * shadowW),
                    ),
                    topLeft = Offset.Zero,
                    size = size,
                )
                clipPath(revealPath) {
                    drawCover(nextBitmap)
                }
            }
        }

        if (!panelOpen || panelAlpha.value < 0.99f) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(CosmosTrayClosedHeight)
                    .align(Alignment.BottomCenter)
                    .graphicsLayer { alpha = (1f - panelAlpha.value).coerceIn(0f, 1f) },
            ) {
                if (side == CosmosSide.Edit) EditTrayTools(onEditTool)
                else EffectTrayTools(onEffectTool)
            }
        }

        if (panelOpen) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = panelAlpha.value },
                content = panelContent,
            )
        }
    }
}

private fun DrawScope.drawCover(bitmap: ImageBitmap) {
    val srcW = bitmap.width.toFloat()
    val srcH = bitmap.height.toFloat()
    if (srcW <= 0f || srcH <= 0f || size.width <= 0f || size.height <= 0f) return
    val scale = maxOf(size.width / srcW, size.height / srcH)
    val cropW = (size.width / scale).toInt().coerceIn(1, bitmap.width)
    val cropH = (size.height / scale).toInt().coerceIn(1, bitmap.height)
    val srcX = ((bitmap.width - cropW) / 2).coerceAtLeast(0)
    val srcY = ((bitmap.height - cropH) / 2).coerceAtLeast(0)
    drawImage(
        image = bitmap,
        srcOffset = IntOffset(srcX, srcY),
        srcSize = IntSize(cropW, cropH),
        dstOffset = IntOffset.Zero,
        dstSize = IntSize(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1)),
    )
}

/**
 * Clips the rectangle [0..W, 0..H] against the half-plane `x * nx + y * ny >= edge`
 * (Sweeping from lower-right toward upper-left as edge decreases from maxP to 0).
 */
internal fun buildDiagonalHalfPlane(path: Path, size: Size, nx: Float, ny: Float, edge: Float) {
    path.rewind()
    val corners = arrayOf(
        Offset(0f, 0f),
        Offset(size.width, 0f),
        Offset(size.width, size.height),
        Offset(0f, size.height),
    )
    var started = false
    for (i in 0 until 4) {
        val a = corners[i]
        val b = corners[(i + 1) % 4]
        val da = a.x * nx + a.y * ny - edge
        val db = b.x * nx + b.y * ny - edge
        if (da >= 0f) {
            if (!started) { path.moveTo(a.x, a.y); started = true } else path.lineTo(a.x, a.y)
        }
        if ((da >= 0f) != (db >= 0f)) {
            val t = da / (da - db)
            val ix = a.x + (b.x - a.x) * t
            val iy = a.y + (b.y - a.y) * t
            if (!started) { path.moveTo(ix, iy); started = true } else path.lineTo(ix, iy)
        }
    }
    if (started) path.close()
}

internal enum class EditTrayTool { Cut, Sound, Text, Layer, Color, Transition }
internal enum class EffectTrayTool { Motion, Shape, Mask, Blend, Effect }

@Composable
private fun EditTrayTools(onClick: (EditTrayTool) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .padding(top = 14.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Top,
    ) {
        TrayToolItem(CosmosToolIcon.Cut, stringResource(R.string.cosmos_tool_cut), EditToolLabelColor, Modifier.weight(1f)) { onClick(EditTrayTool.Cut) }
        TrayToolItem(CosmosToolIcon.Sound, stringResource(R.string.cosmos_tool_sound), EditToolLabelColor, Modifier.weight(1f)) { onClick(EditTrayTool.Sound) }
        TrayToolItem(CosmosToolIcon.Text, stringResource(R.string.cosmos_tool_text), EditToolLabelColor, Modifier.weight(1f)) { onClick(EditTrayTool.Text) }
        TrayToolItem(CosmosToolIcon.Layer, stringResource(R.string.cosmos_tool_layer), EditToolLabelColor, Modifier.weight(1f)) { onClick(EditTrayTool.Layer) }
        TrayToolItem(CosmosToolIcon.Color, stringResource(R.string.cosmos_tool_color), EditToolLabelColor, Modifier.weight(1f)) { onClick(EditTrayTool.Color) }
        TrayToolItem(CosmosToolIcon.Transition, stringResource(R.string.cosmos_tool_transition), EditToolLabelColor, Modifier.weight(1f)) { onClick(EditTrayTool.Transition) }
    }
}

@Composable
private fun EffectTrayTools(onClick: (EffectTrayTool) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .padding(top = 14.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Top,
    ) {
        TrayToolItem(CosmosToolIcon.Motion, stringResource(R.string.cosmos_tool_motion), EffectToolLabelColor, Modifier.weight(1.38f)) { onClick(EffectTrayTool.Motion) }
        TrayToolItem(CosmosToolIcon.Shape, stringResource(R.string.cosmos_tool_shape), EffectToolLabelColor, Modifier.weight(0.92f)) { onClick(EffectTrayTool.Shape) }
        TrayToolItem(CosmosToolIcon.Mask, stringResource(R.string.cosmos_tool_mask), EffectToolLabelColor, Modifier.weight(0.90f)) { onClick(EffectTrayTool.Mask) }
        TrayToolItem(CosmosToolIcon.Blend, stringResource(R.string.cosmos_tool_blend), EffectToolLabelColor, Modifier.weight(0.90f)) { onClick(EffectTrayTool.Blend) }
        TrayToolItem(CosmosToolIcon.Effect, stringResource(R.string.cosmos_tool_effect), EffectToolLabelColor, Modifier.weight(0.90f)) { onClick(EffectTrayTool.Effect) }
    }
}

@Composable
private fun TrayToolItem(
    icon: CosmosToolIcon,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    Column(
        modifier
            .heightIn(min = 60.dp)
            .clickable(source, null, role = Role.Button, onClick = onClick)
            .padding(top = 8.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CosmosIcon(icon, tint)
        Spacer(Modifier.height(6.dp))
        Text(
            label,
            color = tint,
            style = CosmosType.Tool,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
