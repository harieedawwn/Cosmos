package tech.idct.clipra.core.designsystem

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import tech.idct.clipra.core.designsystem.theme.ClipraColors
import tech.idct.clipra.core.designsystem.theme.ClipraDefaultTypography
import tech.idct.clipra.core.designsystem.theme.ClipraDimens
import tech.idct.clipra.core.designsystem.theme.ClipraShapes
import tech.idct.clipra.core.designsystem.theme.ClipraTypography
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.core.designsystem.theme.EditColors
import tech.idct.clipra.core.designsystem.theme.cosmosColors

private val LocalCosmosMode = staticCompositionLocalOf { CosmosMode.Edit }
private val LocalClipraColors = staticCompositionLocalOf { EditColors }
private val LocalClipraTypography = staticCompositionLocalOf { ClipraDefaultTypography }
private val LocalClipraShapes = staticCompositionLocalOf { ClipraShapes() }

/**
 * The Cosmos theme: the colours, type and shapes of docs/DESIGN.md. [mode] picks the bench's
 * colour, orange or violet blue; [porcelain] is home's light surface instead. Themes nest, so one
 * screen can lie in another's. Screens read the values through [ClipraTheme], never as raw values,
 * and Material components get the same palette and fonts.
 */
@Composable
fun ClipraTheme(
    mode: CosmosMode = CosmosMode.Edit,
    porcelain: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = cosmosColors(mode, porcelain)
    val type = ClipraDefaultTypography
    CompositionLocalProvider(
        LocalCosmosMode provides mode,
        LocalClipraColors provides colors,
        LocalClipraTypography provides type,
        LocalClipraShapes provides ClipraShapes(),
        LocalMinimumInteractiveComponentSize provides ClipraDimens.TouchTarget,
        LocalContentColor provides colors.textPrimary,
    ) {
        MaterialTheme(
            colorScheme = (if (porcelain) lightColorScheme() else darkColorScheme()).copy(
                primary = colors.accent,
                onPrimary = colors.onAccent,
                primaryContainer = colors.accentSelectedBackground,
                onPrimaryContainer = colors.accent,
                secondary = colors.textSecondaryAlt,
                onSecondary = colors.onAccent,
                background = colors.background,
                onBackground = colors.textPrimary,
                surface = colors.background,
                onSurface = colors.textPrimary,
                surfaceVariant = colors.surfaceRaised,
                onSurfaceVariant = colors.textSecondary,
                surfaceContainerLowest = colors.background,
                surfaceContainerLow = colors.surfaceSunken,
                surfaceContainer = colors.surface,
                surfaceContainerHigh = colors.surfaceRaised,
                surfaceContainerHighest = colors.surfaceRaised,
                outline = colors.borderStrong,
                outlineVariant = colors.border,
                error = colors.danger,
                onError = colors.onAccent,
            ),
            typography = Typography(
                displayLarge = type.numberLarge,
                headlineLarge = type.heroTitle,
                headlineMedium = type.brand,
                headlineSmall = type.screenTitle,
                titleLarge = type.screenTitle,
                titleMedium = type.bodyStrong,
                titleSmall = type.headerTitle,
                bodyLarge = type.bodyStrong,
                bodyMedium = type.body,
                bodySmall = type.caption,
                labelLarge = type.button,
                labelMedium = type.chip,
                labelSmall = type.toolLabel,
            ),
            content = content,
        )
    }
}

/** Reads the current theme values. */
object ClipraTheme {
    val mode: CosmosMode
        @Composable @ReadOnlyComposable
        get() = LocalCosmosMode.current

    val colors: ClipraColors
        @Composable @ReadOnlyComposable
        get() = LocalClipraColors.current

    val typography: ClipraTypography
        @Composable @ReadOnlyComposable
        get() = LocalClipraTypography.current

    val shapes: ClipraShapes
        @Composable @ReadOnlyComposable
        get() = LocalClipraShapes.current
}
