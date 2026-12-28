package tech.idct.clipra.core.designsystem.component

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.feel.Feel

/**
 * The tools' tray: the mode's silk, very dark, under [content]. A still picture, drawn once; it
 * crossfades only when the mode changes.
 */
@Composable
fun SilkTray(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = modifier
            .clip(ClipraTheme.shapes.tray)
            .background(ClipraTheme.colors.tray),
    ) {
        Crossfade(
            targetState = ClipraTheme.mode,
            modifier = Modifier.matchParentSize(),
            animationSpec = tween(Feel.MODE_SWITCH_MS),
            label = "tray silk",
        ) { mode ->
            Image(
                painter = painterResource(mode.traySilk),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        content()
    }
}
