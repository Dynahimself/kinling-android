package dev.dyna.kinling.ui.theme

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val LocalPalette = staticCompositionLocalOf { Storybook }
val palette
    @Composable get() = LocalPalette.current

/**
 * What lies behind the clock and the battery. That is the page of the house, unless something in a skin of its own
 * reaches up to the top of the window: it says how dark it is for as long as it is there.
 */
@Stable
class Overhead {
    var dark by mutableStateOf<Boolean?>(null)
}

val LocalOverhead = staticCompositionLocalOf { Overhead() }

/** The one place that turns the icons of the system bars, so they always match the page they are read on. */
@Composable
private fun SystemBars(p: Palette, overhead: Overhead) {
    val view = LocalView.current
    LaunchedEffect(view, p) {
        val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
        // Seen for a moment while the app opens and at the edge of a window being resized.
        window.setBackgroundDrawable(ColorDrawable(p.paper.toArgb()))
        val bars = WindowCompat.getInsetsController(window, view)
        bars.isAppearanceLightNavigationBars = !p.isDark
        snapshotFlow { overhead.dark ?: p.isDark }.collect { bars.isAppearanceLightStatusBars = !it }
    }
}

@Composable
fun KinlingTheme(theme: Theme, content: @Composable () -> Unit) {
    val p = theme.palette()
    val scheme =
        remember(theme) {
            (if (p.isDark) darkColorScheme() else lightColorScheme()).copy(
                primary = p.primary,
                onPrimary = p.onPrimary,
                background = p.paper,
                onBackground = p.ink,
                surface = p.card,
                onSurface = p.ink,
                onSurfaceVariant = p.quiet,
                surfaceVariant = p.chosen,
                primaryContainer = p.chosen,
                onPrimaryContainer = p.ink,
                error = p.danger,
                onError = p.legible(p.ink, p.danger),
                outline = p.quiet,
                outlineVariant = p.edge,
                scrim = p.scrim,
            )
        }
    val overhead = remember { Overhead() }
    SystemBars(p, overhead)
    CompositionLocalProvider(LocalPalette provides p, LocalContentColor provides p.ink, LocalOverhead provides overhead) {
        MaterialTheme(
            colorScheme = scheme,
            typography = remember(theme) { lettering(p) },
            content = content,
        )
    }
}
