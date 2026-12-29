package app.absentmotion.ui.cosmos

import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.absentmotion.R
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosMotion
import app.absentmotion.ui.theme.CosmosSide
import app.absentmotion.ui.theme.CosmosType
import app.absentmotion.ui.theme.cosmosAnimationsEnabled
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Six-petal flower geometry & hit-testing ported directly from old/core/designsystem/petal/PetalGeometry.kt.
 * Petals run clockwise from the top (12 o'clock): Tách, Tốc độ, Tách tiếng, Tách nền, Xóa, Mở Effect.
 */
object CosmosPetalGeometry {
    const val COUNT = 6
    const val HEART_RADIUS = 33f
    const val TIP = 39f
    const val REACH = 156f
    const val REACH_ACROSS = 154f
    const val HALF_WIDTH = 57f
    const val LABEL_AT = 107f
    const val LEAVE = 210f
    const val MARGIN = 6f

    fun direction(index: Int): Offset {
        val angle = index * 2.0 * PI / COUNT
        return Offset(sin(angle).toFloat(), -cos(angle).toFloat())
    }

    fun petalAt(from: Offset): Int? {
        val distance = from.getDistance()
        if (distance < HEART_RADIUS || distance > LEAVE) return null
        val turn = atan2(from.x.toDouble(), -from.y.toDouble()) / (2.0 * PI) * COUNT
        return Math.floorMod(turn.roundToInt(), COUNT)
    }

    fun place(at: Offset, area: Size): Offset {
        val across = REACH_ACROSS + MARGIN
        val up = REACH + MARGIN
        return Offset(within(at.x, across, area.width), within(at.y, up, area.height))
    }

    private fun within(at: Float, room: Float, length: Float): Float =
        if (length < 2f * room) length / 2f else at.coerceIn(room, length - room)

    fun petal(px: Float): Path = Path().apply {
        val w = HALF_WIDTH * px
        moveTo(-7f * px, -49f * px)
        cubicTo(-0.36f * w, -62f * px, -w, -82f * px, -w, -108f * px)
        cubicTo(-w, -140f * px, -0.62f * w, -REACH * px, 0f, -REACH * px)
        cubicTo(0.62f * w, -REACH * px, w, -140f * px, w, -108f * px)
        cubicTo(w, -82f * px, 0.36f * w, -62f * px, 7f * px, -49f * px)
        quadraticTo(0f, -(TIP - 3f) * px, -7f * px, -49f * px)
        close()
    }
}

internal enum class CosmosPetalId { Split, Speed, Extract, Cutout, Delete, OpenEffect }

internal data class CosmosPetal(
    val id: CosmosPetalId,
    val label: String,
    val enabled: Boolean = true,
    val effectLining: Boolean = false,
    val action: () -> Unit,
)

@Stable
internal class CosmosPetalMenuState {
    var isOpen by mutableStateOf(false)
        private set
    var heart by mutableStateOf("")
        private set
    var petals by mutableStateOf<List<CosmosPetal>>(emptyList())
        private set
    var center by mutableStateOf<Offset?>(null)
        private set
    var chosen by mutableStateOf<Int?>(null)
        private set
    var clipId by mutableStateOf<Long?>(null)
        private set

    internal var px: Float = 1f
    internal var corner: Offset = Offset.Zero
    internal var area: Size = Size(360f, 800f)
    internal var last: Offset = Offset(180f, 400f)
    private var onTick: () -> Unit = {}

    internal fun attachTick(tick: () -> Unit) { onTick = tick }

    fun open(rootOffset: Offset, clipId: Long, heart: String, petals: List<CosmosPetal>) {
        val local = (rootOffset - corner) / px.coerceAtLeast(0.01f)
        this.clipId = clipId
        this.heart = heart
        this.petals = petals
        this.center = CosmosPetalGeometry.place(local, area)
        this.last = this.center ?: last
        this.chosen = null
        this.isOpen = true
    }

    fun openAtDp(dpCenter: Offset, clipId: Long, heart: String, petals: List<CosmosPetal>) {
        this.clipId = clipId
        this.heart = heart
        this.petals = petals
        this.center = CosmosPetalGeometry.place(dpCenter, area)
        this.last = this.center ?: last
        this.chosen = null
        this.isOpen = true
    }

    fun press(localDp: Offset) {
        val c = center ?: return
        val hit = CosmosPetalGeometry.petalAt(localDp - c)?.takeIf { petals.getOrNull(it)?.enabled == true }
        if (hit != chosen) {
            chosen = hit
            if (hit != null) onTick()
        }
    }

    fun tap(localDp: Offset) {
        press(localDp)
        val picked = chosen
        close()
        if (picked != null) petals.getOrNull(picked)?.takeIf { it.enabled }?.action?.invoke()
    }

    fun run(index: Int) {
        val petal = petals.getOrNull(index)?.takeIf { it.enabled } ?: return
        close()
        petal.action()
    }

    fun close() {
        isOpen = false
        chosen = null
        clipId = null
    }
}

private const val PETAL_TOTAL_OPEN_MS =
    CosmosMotion.PetalOpenMs + (CosmosPetalGeometry.COUNT - 1) * CosmosMotion.PetalStaggerMs

internal fun petalLeafProgress(opening: Float, index: Int): Float =
    ((opening * PETAL_TOTAL_OPEN_MS - index * CosmosMotion.PetalStaggerMs) / CosmosMotion.PetalOpenMs)
        .coerceIn(0f, 1f)

@Composable
internal fun CosmosPetalMenu(
    state: CosmosPetalMenuState,
    side: CosmosSide,
    animate: Boolean = cosmosAnimationsEnabled(),
    hapticsEnabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val px = LocalDensity.current.density
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val talkBack = remember(context) {
        runCatching {
            val am = context.getSystemService(AccessibilityManager::class.java)
            am != null && am.isEnabled && am.isTouchExplorationEnabled
        }.getOrDefault(false)
    }
    state.attachTick {
        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
    }
    val opening = remember { Animatable(if (state.isOpen && !animate) 1f else 0f) }
    var drawn by remember { mutableStateOf(state.isOpen) }
    LaunchedEffect(state.isOpen, animate) {
        if (!animate) {
            drawn = state.isOpen
            opening.snapTo(if (state.isOpen) 1f else 0f)
        } else if (state.isOpen) {
            drawn = true
            opening.snapTo(0f)
            opening.animateTo(1f, tween(PETAL_TOTAL_OPEN_MS, easing = LinearEasing))
        } else if (drawn) {
            opening.animateTo(0f, CosmosMotion.silk(CosmosMotion.TrayCloseMs))
            drawn = false
        }
    }

    Box(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                state.px = px
                state.corner = coords.positionInRoot()
                state.area = Size(coords.size.width / px, coords.size.height / px)
            },
    ) {
        if (talkBack) {
            if (state.isOpen) CosmosPetalList(state, side)
            return@Box
        }
        if (!drawn && !state.isOpen) return@Box
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val shade = (opening.value * 2f).coerceAtMost(1f)
                    drawRect(Am.CosmosPetalScrim.copy(alpha = Am.CosmosPetalScrim.alpha * shade))
                }
                .then(if (state.isOpen) Modifier.cosmosPetalTaps(state) else Modifier)
                .testTag("cosmos-petal-menu"),
        ) {
            CosmosFlower(state, side) { opening.value }
        }
    }
}

private fun Modifier.cosmosPetalTaps(state: CosmosPetalMenuState) = pointerInput(state) {
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        state.press(down.position / density)
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            val at = change.position / density
            val lifted = change.changedToUp()
            change.consume()
            if (lifted) {
                state.tap(at)
                break
            }
            if (!change.pressed) break
            state.press(at)
        }
    }
}

@Composable
private fun CosmosFlower(state: CosmosPetalMenuState, side: CosmosSide, opening: () -> Float) {
    val middle = state.center ?: state.last
    val diameter = (2f * CosmosPetalGeometry.REACH).dp
    Box(
        Modifier
            .offset(
                x = (middle.x - CosmosPetalGeometry.REACH).dp,
                y = (middle.y - CosmosPetalGeometry.REACH).dp,
            )
            .size(diameter),
        contentAlignment = Alignment.Center,
    ) {
        val order = state.petals.indices.sortedBy { it == state.chosen }
        order.forEach { idx ->
            CosmosPetalLeaf(state.petals[idx], idx, chosen = idx == state.chosen, side = side, opening = opening)
        }
        CosmosPetalHeart(state.heart, side, opening)
    }
}

@Composable
private fun CosmosPetalLeaf(
    petal: CosmosPetal,
    index: Int,
    chosen: Boolean,
    side: CosmosSide,
    opening: () -> Float,
) {
    val palette = Am.side(side)
    val fill = when {
        chosen && petal.effectLining -> Am.CosmosEffect.accent
        chosen -> palette.accent
        petal.effectLining -> Am.CosmosPetalEffect
        else -> Am.CosmosPetalEdit
    }
    val ink = when {
        chosen -> if (petal.effectLining) Am.CosmosEffect.ground else palette.ground
        petal.enabled -> palette.text
        else -> palette.off
    }
    val gap = palette.ground
    val way = CosmosPetalGeometry.direction(index)
    Box(
        Modifier
            .size((2f * CosmosPetalGeometry.REACH).dp)
            .graphicsLayer {
                val p = petalLeafProgress(opening(), index)
                val eased = CosmosMotion.SilkEasing.transform(p)
                val s = 0.4f + 0.6f * eased
                scaleX = s
                scaleY = s
                alpha = (p * 2f).coerceAtMost(1f)
            }
            .drawWithCache {
                val leaf = CosmosPetalGeometry.petal(density)
                val edge = Stroke(width = 3.5.dp.toPx(), join = StrokeJoin.Round)
                onDrawBehind {
                    rotate(index * 360f / CosmosPetalGeometry.COUNT) {
                        translate(center.x, center.y) {
                            drawPath(leaf, gap.copy(alpha = 0.75f), style = edge)
                            drawPath(leaf, fill)
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .offset(
                    x = (way.x * CosmosPetalGeometry.LABEL_AT).dp,
                    y = (way.y * CosmosPetalGeometry.LABEL_AT).dp,
                )
                .width(84.dp)
                .testTag("petal:${petal.id.name.lowercase()}"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            CosmosPetalGlyph(petal.id, ink)
            Text(
                text = petal.label,
                color = ink,
                style = CosmosType.Tool.copy(fontSize = 11.sp, fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Medium),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CosmosPetalHeart(text: String, side: CosmosSide, opening: () -> Float) {
    val palette = Am.side(side)
    Box(
        Modifier
            .size((2f * CosmosPetalGeometry.HEART_RADIUS).dp)
            .graphicsLayer {
                val p = CosmosMotion.SilkEasing.transform(petalLeafProgress(opening(), 0))
                val s = 0.65f + 0.35f * p
                scaleX = s
                scaleY = s
                alpha = (opening() * 3f).coerceAtMost(1f)
            }
            .background(palette.text, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = palette.ground,
            style = CosmosType.Tool.copy(fontWeight = FontWeight.SemiBold),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(54.dp),
        )
    }
}

@Composable
private fun CosmosPetalList(state: CosmosPetalMenuState, side: CosmosSide) {
    val palette = Am.side(side)
    AlertDialog(
        onDismissRequest = state::close,
        containerColor = palette.trayTint,
        title = { Text(state.heart, color = palette.text, style = CosmosType.Section) },
        text = {
            Column {
                state.petals.forEachIndexed { idx, petal ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(enabled = petal.enabled, role = Role.Button) { state.run(idx) }
                            .testTag("petal-row:${petal.id.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CosmosPetalGlyph(petal.id, if (petal.enabled) palette.text else palette.off)
                        Text(petal.label, color = if (petal.enabled) palette.text else palette.off, style = CosmosType.Row)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = state::close) { Text(stringResource(R.string.cosmos_done), color = palette.accentSoft) }
        },
    )
}

@Composable
internal fun CosmosPetalGlyph(id: CosmosPetalId, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val u = size.minDimension / 24f
        val stroke = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (id) {
            CosmosPetalId.Split -> {
                drawCircle(tint, 2.5f * u, Offset(6f * u, 7f * u), style = stroke)
                drawCircle(tint, 2.5f * u, Offset(6f * u, 17f * u), style = stroke)
                drawLine(tint, Offset(8f * u, 8.5f * u), Offset(20f * u, 17f * u), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(8f * u, 15.5f * u), Offset(20f * u, 7f * u), stroke.width, StrokeCap.Round)
            }
            CosmosPetalId.Speed -> drawSpeedGlyph(u, tint, stroke)
            CosmosPetalId.Extract -> drawExtractGlyph(u, tint, stroke)
            CosmosPetalId.Cutout -> drawCutoutGlyph(u, tint, stroke)
            CosmosPetalId.Delete -> drawTrashGlyph(u, tint, stroke)
            CosmosPetalId.OpenEffect -> drawEffectSparkGlyph(u, tint, stroke)
        }
    }
}

private fun DrawScope.drawSpeedGlyph(u: Float, tint: Color, stroke: Stroke) {
    drawArc(tint, startAngle = 150f, sweepAngle = 240f, useCenter = false, topLeft = Offset(4f * u, 5f * u), size = Size(16f * u, 16f * u), style = stroke)
    drawLine(tint, Offset(12f * u, 13f * u), Offset(16.5f * u, 8.5f * u), stroke.width, StrokeCap.Round)
    drawCircle(tint, 1.5f * u, Offset(12f * u, 13f * u))
}

private fun DrawScope.drawExtractGlyph(u: Float, tint: Color, stroke: Stroke) {
    val p = Path().apply {
        moveTo(9f * u, 15f * u)
        lineTo(9f * u, 5f * u)
        lineTo(18f * u, 3.5f * u)
        lineTo(18f * u, 13f * u)
    }
    drawPath(p, tint, style = stroke)
    drawCircle(tint, 2.3f * u, Offset(6.7f * u, 15f * u), style = stroke)
    drawCircle(tint, 2.3f * u, Offset(15.7f * u, 13f * u), style = stroke)
    drawLine(tint, Offset(12f * u, 17f * u), Offset(12f * u, 21f * u), stroke.width, StrokeCap.Round)
    drawLine(tint, Offset(9.5f * u, 19f * u), Offset(12f * u, 21.3f * u), stroke.width, StrokeCap.Round)
    drawLine(tint, Offset(14.5f * u, 19f * u), Offset(12f * u, 21.3f * u), stroke.width, StrokeCap.Round)
}

private fun DrawScope.drawCutoutGlyph(u: Float, tint: Color, stroke: Stroke) {
    drawRoundRect(tint, Offset(4f * u, 4f * u), Size(16f * u, 16f * u), CornerRadius(3f * u), style = stroke)
    drawCircle(tint, 2.8f * u, Offset(12f * u, 10f * u), style = stroke)
    val shoulders = Path().apply {
        moveTo(7.2f * u, 18.5f * u)
        cubicTo(7.8f * u, 14.5f * u, 16.2f * u, 14.5f * u, 16.8f * u, 18.5f * u)
    }
    drawPath(shoulders, tint, style = stroke)
}

private fun DrawScope.drawTrashGlyph(u: Float, tint: Color, stroke: Stroke) {
    drawLine(tint, Offset(4f * u, 6.5f * u), Offset(20f * u, 6.5f * u), stroke.width, StrokeCap.Round)
    drawLine(tint, Offset(9.5f * u, 4f * u), Offset(14.5f * u, 4f * u), stroke.width, StrokeCap.Round)
    val body = Path().apply {
        moveTo(6.5f * u, 6.5f * u)
        lineTo(7.5f * u, 19.5f * u)
        lineTo(16.5f * u, 19.5f * u)
        lineTo(17.5f * u, 6.5f * u)
    }
    drawPath(body, tint, style = stroke)
    drawLine(tint, Offset(10.5f * u, 10.5f * u), Offset(10.5f * u, 16f * u), stroke.width, StrokeCap.Round)
    drawLine(tint, Offset(13.5f * u, 10.5f * u), Offset(13.5f * u, 16f * u), stroke.width, StrokeCap.Round)
}

private fun DrawScope.drawEffectSparkGlyph(u: Float, tint: Color, stroke: Stroke) {
    val star = Path().apply {
        moveTo(12f * u, 3.5f * u)
        quadraticTo(13.2f * u, 10.8f * u, 20.5f * u, 12f * u)
        quadraticTo(13.2f * u, 13.2f * u, 12f * u, 20.5f * u)
        quadraticTo(10.8f * u, 13.2f * u, 3.5f * u, 12f * u)
        quadraticTo(10.8f * u, 10.8f * u, 12f * u, 3.5f * u)
        close()
    }
    drawPath(star, tint, style = stroke)
}
