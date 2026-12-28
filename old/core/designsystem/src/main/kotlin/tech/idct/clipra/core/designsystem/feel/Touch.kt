package tech.idct.clipra.core.designsystem.feel

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView

/** The two touches Cosmos gives back: a light [tick], and the firmer [hold] as the petals open. */
class Haptics(val tick: () -> Unit, val hold: () -> Unit)

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    return remember(view) {
        Haptics(
            tick = {
                if (Feel.haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            },
            hold = {
                if (Feel.haptics) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            },
        )
    }
}

/** Shrinks a little while [source] is pressed; drawn in a layer, so nothing is laid out again. */
@Composable
fun Modifier.pressScale(source: InteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (pressed) Feel.PRESS_SCALE else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 900f),
        label = "press",
    )
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}
