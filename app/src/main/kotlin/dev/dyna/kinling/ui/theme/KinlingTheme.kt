package dev.dyna.kinling.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.*

val LocalPalette = staticCompositionLocalOf { Storybook }
val palette
    @Composable get() = LocalPalette.current

@Composable
fun KinlingTheme(theme: Theme, content: @Composable () -> Unit) {
    val p = theme.palette()
    val scheme =
        remember(theme) {
            lightColorScheme(
                primary = p.primary,
                onPrimary = Snow,
                background = p.paper,
                onBackground = p.ink,
                surface = p.card,
                onSurface = p.ink,
                onSurfaceVariant = p.quiet,
                surfaceVariant = p.sage,
                primaryContainer = p.sage,
                onPrimaryContainer = p.ink,
                error = p.danger,
                outline = p.quiet,
            )
        }
    CompositionLocalProvider(LocalPalette provides p, LocalContentColor provides p.ink) {
        MaterialTheme(
            colorScheme = scheme,
            typography = remember(theme) { lettering(theme) },
            content = content,
        )
    }
}
