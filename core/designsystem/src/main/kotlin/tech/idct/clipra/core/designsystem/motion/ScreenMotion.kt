package tech.idct.clipra.core.designsystem.motion

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/** How long screens take to change, and how far a new one rises (docs/DESIGN.md, Motion). */
private const val FORWARD_MS = 200
private const val BACK_MS = 160
private val Rise = 12.dp
private val EaseOut = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/**
 * How one screen gives way to another, the same everywhere: a new one fades in while it rises a
 * little, over the old one, which stays put; going back, the old one fades out and the one below
 * is simply there. Nothing is ever scaled, and no size is animated.
 *
 * With the system's animations off there is no motion at all, not even under a back gesture.
 */
class ScreenMotion internal constructor(private val context: Context, private val risePx: Int) {
    /** Asked at each change, as the setting can change while the app is open. */
    private val still: Boolean
        get() = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f

    fun enter(): EnterTransition = if (still) {
        EnterTransition.None
    } else {
        fadeIn(tween(FORWARD_MS, easing = EaseOut)) +
            slideInVertically(tween(FORWARD_MS, easing = EaseOut)) { risePx }
    }

    /** The old screen stays whole under the new one until that covers it. */
    fun exit(): ExitTransition =
        if (still) ExitTransition.None else fadeOut(snap(delayMillis = FORWARD_MS))

    fun popEnter(): EnterTransition = EnterTransition.None

    fun popExit(): ExitTransition =
        if (still) ExitTransition.None else fadeOut(tween(BACK_MS, easing = EaseOut))

    /** Under the finger the fade is even, so it goes as far as the finger went. */
    fun gestureExit(): ExitTransition =
        if (still) ExitTransition.None else fadeOut(tween(BACK_MS, easing = LinearEasing))
}

@Composable
fun rememberScreenMotion(): ScreenMotion {
    val context = LocalContext.current
    val rise = with(LocalDensity.current) { Rise.roundToPx() }
    return remember(context, rise) { ScreenMotion(context, rise) }
}
