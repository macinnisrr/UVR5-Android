package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val StudioColorScheme = darkColorScheme(
    primary = SignalCyan,
    onPrimary = Color(0xFF031F26),
    primaryContainer = SignalCyanDim,
    onPrimaryContainer = Color(0xFFB5F4FF),
    secondary = SignalAmber,
    onSecondary = Color(0xFF281700),
    secondaryContainer = SignalAmberDim,
    onSecondaryContainer = Color(0xFFFFDEA6),
    tertiary = SignalViolet,
    onTertiary = Color(0xFF1D1040),
    tertiaryContainer = SignalVioletDim,
    onTertiaryContainer = Color(0xFFE5DBFF),
    background = StudioBg,
    onBackground = StudioTextPrimary,
    surface = StudioSurface,
    onSurface = StudioTextPrimary,
    surfaceVariant = StudioSurfaceContainer,
    onSurfaceVariant = StudioTextSecondary,
    surfaceContainerLowest = StudioBg,
    surfaceContainerLow = StudioSurfaceLow,
    surfaceContainer = StudioSurfaceContainer,
    surfaceContainerHigh = StudioSurfaceHigh,
    surfaceContainerHighest = StudioSurfaceHighest,
    outline = StudioOutline,
    outlineVariant = StudioOutlineVariant,
    error = SignalCoral,
    onError = Color(0xFF2E0710),
    errorContainer = SignalCoralDim,
    onErrorContainer = Color(0xFFFFCCD4)
)

val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = StudioColorScheme,
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content
    )
}
