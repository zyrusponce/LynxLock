package com.lynxlock.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val LynxDarkColorScheme = darkColorScheme(
    primary = FocusAmber,
    onPrimary = AmberOnPrimary,
    primaryContainer = AmberContainer,
    onPrimaryContainer = WarmIvory,
    secondary = WarmIvory,
    onSecondary = AmberOnPrimary,
    secondaryContainer = SurfaceElevated,
    onSecondaryContainer = WarmIvory,
    tertiary = FocusAmber,
    onTertiary = AmberOnPrimary,
    background = ObsidianBlack,
    onBackground = WarmIvory,
    surface = ObsidianBlack,
    onSurface = WarmIvory,
    surfaceVariant = GraphiteSlate,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = GraphiteSlate,
    surfaceContainer = GraphiteSlate,
    surfaceContainerHigh = SurfaceElevated,
    surfaceContainerHighest = SurfaceElevated,
    outline = BorderStrong,
    outlineVariant = BorderSubtle,
    error = SignalCrimson,
    onError = WarmIvory,
    errorContainer = CrimsonContainer,
    onErrorContainer = WarmIvory,
    scrim = ModalScrim,
)

/** LynxLock is dark-only by design. */
@Composable
fun LynxLockTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LynxDarkColorScheme,
        typography = LynxTypography,
        shapes = LynxShapes,
        content = content,
    )
}
