package tech.idct.clipra.core.designsystem.petal

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.R
import tech.idct.clipra.core.designsystem.component.ClipraIcon
import tech.idct.clipra.core.designsystem.feel.Feel
import tech.idct.clipra.core.designsystem.feel.isTalkBackOn
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.core.designsystem.theme.cosmosColors

/**
 * The layer the petal menu opens in: put it last in the box it may cover. While [state] is
 * closed it draws nothing and lets every touch through. With a screen reader the same commands
 * are a plain list.
 */
@Composable
fun PetalMenu(state: PetalMenuState, modifier: Modifier = Modifier) {
    val px = LocalDensity.current.density
    val opening = remember { Animatable(0f) }
    var drawn by remember { mutableStateOf(false) }
    LaunchedEffect(state.isOpen) {
        if (state.isOpen) {
            drawn = true
            opening.snapTo(0f)
            opening.animateTo(1f, tween(OPENING_MS, easing = LinearEasing))
        } else if (drawn) {
            opening.animateTo(0f, tween(CLOSING_MS, easing = LinearEasing))
            drawn = false
        }
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned {
                state.px = px
                state.corner = it.positionInRoot()
                state.area = Size(it.size.width / px, it.size.height / px)
            },
    ) {
        if (isTalkBackOn()) {
            if (state.isOpen) PetalList(state)
            return@Box
        }
        if (!drawn && !state.isOpen) return@Box
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val shade = (opening.value * SHADE_SOONER).coerceAtMost(1f) * SCRIM
                    drawRect(Color.Black, alpha = shade)
                }
                .then(if (state.isOpen) Modifier.petalTaps(state) else Modifier)
                .testTag("petal-menu"),
        ) {
            Flower(state) { opening.value }
        }
    }
}

/** Touches on the open menu that did not begin with the hold. */
private fun Modifier.petalTaps(state: PetalMenuState) = pointerInput(state) {
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        var at = down.position / density
        state.press(at)
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            at = change.position / density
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
private fun Flower(state: PetalMenuState, opening: () -> Float) {
    val middle = state.center ?: state.last
    val side = (2 * PetalGeometry.REACH).dp
    Box(
        modifier = Modifier
            .offset(
                x = (middle.x - PetalGeometry.REACH).dp,
                y = (middle.y - PetalGeometry.REACH).dp,
            )
            .size(side),
        contentAlignment = Alignment.Center,
    ) {
        // The chosen petal lies over its neighbours.
        val order = state.petals.indices.sortedBy { it == state.chosen }
        order.forEach { index ->
            PetalLeaf(state.petals[index], index, chosen = index == state.chosen, opening)
        }
        Heart(state.heart, opening)
    }
}

@Composable
private fun PetalLeaf(petal: Petal, index: Int, chosen: Boolean, opening: () -> Float) {
    val colors = ClipraTheme.colors
    val violet = petal.color == CosmosMode.Effect
    val fill = when {
        chosen && violet -> cosmosColors(CosmosMode.Effect, porcelain = false).accent
        chosen -> colors.accent
        violet -> VioletPetal
        else -> PetalColor
    }
    val content = when {
        chosen && violet -> cosmosColors(CosmosMode.Effect, porcelain = false).onAccent
        chosen -> colors.onAccent
        petal.enabled -> colors.textPrimary
        else -> colors.textPrimary.copy(alpha = 0.32f)
    }
    val gap = colors.background
    val way = PetalGeometry.direction(index)
    Box(
        modifier = Modifier
            .size((2 * PetalGeometry.REACH).dp)
            .graphicsLayer {
                val shown = leafShown(opening(), index)
                val scale = 0.35f + 0.65f * unfold.transform(shown)
                scaleX = scale
                scaleY = scale
                alpha = (shown * 2).coerceAtMost(1f)
            }
            .drawWithCache {
                val leaf = PetalGeometry.petal(density)
                val edge = Stroke(width = 5.dp.toPx(), join = StrokeJoin.Round)
                onDrawBehind {
                    rotate(index * 360f / PetalGeometry.COUNT) {
                        translate(center.x, center.y) {
                            drawPath(leaf, gap, style = edge)
                            drawPath(leaf, fill)
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .offset(
                    x = (way.x * PetalGeometry.LABEL_AT).dp,
                    y = (way.y * PetalGeometry.LABEL_AT).dp,
                )
                .width(LABEL_WIDTH.dp)
                .testTag("petal:${petal.id}"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            ClipraIcon(petal.icon, contentDescription = null, tint = content, size = 24.dp)
            Text(
                text = petal.label,
                style = ClipraTheme.typography.chip,
                color = content,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun Heart(text: String, opening: () -> Float) {
    val colors = ClipraTheme.colors
    Box(
        modifier = Modifier
            .size((2 * PetalGeometry.HEART_RADIUS).dp)
            .graphicsLayer {
                val scale = 0.6f + 0.4f * unfold.transform(leafShown(opening(), 0))
                scaleX = scale
                scaleY = scale
                alpha = (opening() * 3).coerceAtMost(1f)
            }
            .background(HeartColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = ClipraTheme.typography.toolLabel.copy(
                fontWeight = ClipraTheme.typography.button.fontWeight,
            ),
            color = colors.onAccent,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

/** The same commands as a list, for a screen reader. */
@Composable
private fun PetalList(state: PetalMenuState) {
    AlertDialog(
        onDismissRequest = state::close,
        title = { Text(state.heart) },
        text = {
            Column {
                state.petals.forEachIndexed { index, petal ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(enabled = petal.enabled, role = Role.Button) {
                                state.run(index)
                            }
                            .testTag("petal-row:${petal.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ClipraIcon(petal.icon, contentDescription = null)
                        Text(petal.label, style = ClipraTheme.typography.bodyStrong)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = state::close) { Text(stringResource(R.string.designsystem_close)) }
        },
    )
}

/** How far petal [index] is out, 0 to 1, when the whole flower is [opening] of the way. */
internal fun leafShown(opening: Float, index: Int): Float =
    ((opening * OPENING_MS - index * Feel.PETAL_STAGGER_MS) / Feel.PETAL_OPEN_MS).coerceIn(0f, 1f)

private const val OPENING_MS =
    Feel.PETAL_OPEN_MS + (PetalGeometry.COUNT - 1) * Feel.PETAL_STAGGER_MS
private const val CLOSING_MS = 90
private const val SCRIM = 0.62f

/** The shade is there before the flower is. */
private const val SHADE_SOONER = 2f
private const val LABEL_WIDTH = 84

/** Out quickly, a hair too far, and back. */
private val unfold = CubicBezierEasing(0.16f, 0.9f, 0.3f, 1.12f)

/** Lighter than a control on the tray: petals lie on the shade, not on silk. */
private val PetalColor = Color(0xFF3B2A22)
private val VioletPetal = Color(0xFF4A4FC4)
private val HeartColor = Color(0xFFFFE3BC)
