package app.absentmotion.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Cosmos silk motion constants — exact table "Movement" from docs/DESIGN.md.
 * Heavy, smooth, never bounces, never scales a screen.
 * Curve: CubicBezier(0.2, 0, 0, 1).
 */
object CosmosMotion {
    val SilkEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    // Edit <-> Effect
    const val ModeTurnMs = 260
    const val ModeLineMs = 200

    // Tray <-> Panel
    const val TrayOpenMs = 220
    const val TrayContentDelayMs = 100
    const val TrayContentMs = 120
    const val TrayCloseMs = 160

    // New screen / back (fade + 12dp rise; never scales)
    const val ScreenEnterMs = 200
    const val ScreenExitMs = 160
    val ScreenRise: Dp = 12.dp

    // Home silk press (darkens 6% where touched)
    const val SilkPressMs = 80
    const val SilkPressAlpha = 0.06f

    // Chosen clip, tab, row (weight and colour)
    const val SelectMs = 120

    // Petals (open from the clip, 15ms apart, 180ms each)
    const val PetalStaggerMs = 15
    const val PetalOpenMs = 180

    fun <T> silk(durationMs: Int = ScreenEnterMs) = tween<T>(durationMs, easing = SilkEasing)
    fun <T> screenEnter() = tween<T>(ScreenEnterMs, easing = SilkEasing)
    fun <T> screenExit() = tween<T>(ScreenExitMs, easing = SilkEasing)
    fun <T> silkPress() = tween<T>(SilkPressMs, easing = SilkEasing)
    fun <T> select() = tween<T>(SelectMs, easing = SilkEasing)
}

/** Respects Android "Remove animations" (ANIMATOR_DURATION_SCALE == 0). */
@Composable
fun cosmosAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
        }.getOrDefault(true)
    }
}

/** New screen entrance: fades in over 200 ms and rises 12 dp. Never scales. */
@Composable
fun Modifier.cosmosScreenEnter(animate: Boolean = cosmosAnimationsEnabled()): Modifier {
    if (!animate) return this
    val progress = remember { Animatable(0f) }
    val risePx = with(LocalDensity.current) { CosmosMotion.ScreenRise.toPx() }
    LaunchedEffect(Unit) { progress.animateTo(1f, CosmosMotion.screenEnter()) }
    return graphicsLayer {
        val t = progress.value
        alpha = t
        translationY = (1f - t) * risePx
    }
}

/**
 * Lightweight Cosmos visibility wrapper using only the Movement table:
 * fade in 200 ms (optional rise, no scale), fade out 160 ms.
 */
@Composable
fun CosmosPresence(
    visible: Boolean,
    animate: Boolean = cosmosAnimationsEnabled(),
    rise: Dp = 0.dp,
    content: @Composable () -> Unit,
) {
    if (!animate) {
        if (visible) content()
        return
    }
    val state = remember { MutableTransitionState(false) }
    state.targetState = visible
    val transition = rememberTransition(state, label = "cosmos-presence")
    val progress by transition.animateFloat(
        transitionSpec = { if (targetState) CosmosMotion.screenEnter() else CosmosMotion.screenExit() },
        label = "cosmos-presence",
    ) { if (it) 1f else 0f }
    if (state.currentState || state.targetState) {
        val risePx = with(LocalDensity.current) { rise.toPx() }
        val leaving = !state.targetState
        Box(
            Modifier
                .graphicsLayer {
                    alpha = progress
                    if (risePx != 0f) translationY = (1f - progress) * risePx
                }
                .then(
                    if (leaving) Modifier.pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                        }
                    } else Modifier,
                ),
        ) {
            content()
        }
    }
}

private class CosmosStage(val layer: GraphicsLayer, shown: Boolean) {
    val enter = Animatable(if (shown) 1f else 0f)
    val exit = Animatable(0f)
    var started = false
    var leaving = false
}

private class CosmosBoard {
    var current: CosmosStage? = null
    val ghosts = mutableStateListOf<CosmosStage>()
}

/**
 * Crossfades tray/panel content using the Movement table (120 ms in, 80 ms out, no scale, no jump).
 */
@Composable
fun CosmosSwap(
    key: Any?,
    modifier: Modifier = Modifier,
    animate: Boolean = cosmosAnimationsEnabled(),
    content: @Composable BoxScope.() -> Unit,
) {
    if (!animate) {
        Box(modifier, content = content)
        return
    }
    val layers = arrayOf(rememberGraphicsLayer(), rememberGraphicsLayer(), rememberGraphicsLayer())
    val board = remember { CosmosBoard() }
    val scope = rememberCoroutineScope()
    val stage = remember(key) {
        val prev = board.current
        if (prev != null && prev !in board.ghosts) board.ghosts.add(prev)
        if (board.ghosts.size >= layers.size) board.ghosts.removeAt(0)
        val layer = layers.first { l -> board.ghosts.none { it.layer === l } }
        CosmosStage(layer, shown = prev == null).also { board.current = it }
    }
    SideEffect {
        if (!stage.started) {
            stage.started = true
            if (stage.enter.value < 1f) {
                scope.launch { stage.enter.animateTo(1f, CosmosMotion.silk(CosmosMotion.TrayContentMs)) }
            }
        }
        for (ghost in board.ghosts.toList()) {
            if (ghost.leaving) continue
            ghost.leaving = true
            scope.launch {
                ghost.exit.animateTo(1f, CosmosMotion.silk(CosmosMotion.TrayCloseMs / 2))
                board.ghosts.remove(ghost)
            }
        }
    }
    Box(modifier) {
        Box(
            Modifier.matchParentSize().drawBehind {
                for (ghost in board.ghosts) {
                    val a = ghost.enter.value * (1f - ghost.exit.value)
                    if (a <= 0f) continue
                    ghost.layer.alpha = a
                    drawLayer(ghost.layer)
                }
            },
        )
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = stage.enter.value }
                .drawWithContent { recordIntoLayer(stage.layer) },
            content = content,
        )
    }
}

private fun ContentDrawScope.recordIntoLayer(layer: GraphicsLayer) {
    layer.record { this@recordIntoLayer.drawContent() }
    layer.alpha = 1f
    drawLayer(layer)
}
