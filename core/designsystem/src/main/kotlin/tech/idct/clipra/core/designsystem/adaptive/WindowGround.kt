package tech.idct.clipra.core.designsystem.adaptive

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.ColorDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.core.designsystem.theme.cosmosColors

/**
 * Fits the window to the screen in it: dark status and navigation icons on [porcelain], light
 * ones on the bench, whatever the system's own theme is, and the same colour behind the screen,
 * for the moments (a turn, a resize) when the window shows before the screen does.
 */
@Composable
fun WindowGround(porcelain: Boolean) {
    val view = LocalView.current
    LaunchedEffect(view, porcelain) {
        val window = view.context.activity()?.window ?: return@LaunchedEffect
        val ground = cosmosColors(CosmosMode.Edit, porcelain).background
        window.setBackgroundDrawable(ColorDrawable(ground.toArgb()))
        // Every screen draws under the bar and keeps its controls off it: no scrim is needed.
        window.isNavigationBarContrastEnforced = false
        WindowCompat.getInsetsController(window, view).run {
            isAppearanceLightStatusBars = porcelain
            isAppearanceLightNavigationBars = porcelain
        }
    }
}

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}
