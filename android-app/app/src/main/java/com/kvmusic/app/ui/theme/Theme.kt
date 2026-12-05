package com.kvmusic.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

object AppleTheme {
    val colors: AppleColors
        @Composable
        @ReadOnlyComposable
        get() = LocalAppleColors.current

    val typography: AppleTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalAppleTypography.current
}

@Composable
fun KVMusicTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isDesktop: Boolean = false,
    content: @Composable () -> Unit
) {
    val appleColors = if (darkTheme) AppleDarkColors else AppleLightColors
    val appleTypography = if (isDesktop) DesktopAppleTypography else MobileAppleTypography

    val materialScheme = if (darkTheme) {
        darkColorScheme(
            primary = appleColors.accentButtonBg,
            onPrimary = appleColors.accentButtonText,
            primaryContainer = appleColors.accentSoft,
            onPrimaryContainer = appleColors.accent,
            secondary = appleColors.accent,
            onSecondary = appleColors.accentButtonText,
            background = appleColors.bgPrimary,
            onBackground = appleColors.labelPrimary,
            surface = appleColors.bgSecondary,
            onSurface = appleColors.labelPrimary,
            surfaceVariant = appleColors.bgTertiary,
            onSurfaceVariant = appleColors.labelSecondary,
            outline = appleColors.separator,
            error = appleColors.signalRed
        )
    } else {
        lightColorScheme(
            primary = appleColors.accentButtonBg,
            onPrimary = appleColors.accentButtonText,
            primaryContainer = appleColors.accentSoft,
            onPrimaryContainer = appleColors.accent,
            secondary = appleColors.accent,
            onSecondary = appleColors.accentButtonText,
            background = appleColors.bgPrimary,
            onBackground = appleColors.labelPrimary,
            surface = appleColors.bgSecondary,
            onSurface = appleColors.labelPrimary,
            surfaceVariant = appleColors.bgTertiary,
            onSurfaceVariant = appleColors.labelSecondary,
            outline = appleColors.separator,
            error = appleColors.signalRed
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalAppleColors provides appleColors,
        LocalAppleTypography provides appleTypography
    ) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = AppleMaterialTypography(isDesktop = isDesktop),
            content = content
        )
    }
}
