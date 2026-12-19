package com.zulvaza.sellercenter.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

val LocalThemePreset = staticCompositionLocalOf { ThemePreset.SUNSET }
val LocalIsDarkTheme = staticCompositionLocalOf { false }

val ZulvazaShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

@Composable
fun statusSoftContainer(accent: Color, lightFallback: Color): Color {
    return if (LocalIsDarkTheme.current) accent.copy(alpha = 0.16f) else lightFallback
}

@Composable
fun statusForeground(lightColor: Color, darkColor: Color): Color {
    return if (LocalIsDarkTheme.current) darkColor else lightColor
}

@Composable
fun ZulvazaSellerTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    themePreset: ThemePreset = ThemePreset.SUNSET,
    darkStatusBarIcons: Boolean? = null,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = themePreset.primaryOnDark,
            onPrimary = Color(0xFF0A0C10),
            primaryContainer = themePreset.softDark,
            onPrimaryContainer = themePreset.onSoftDark,
            secondary = themePreset.secondaryDark,
            onSecondary = Color(0xFF0A0C10),
            secondaryContainer = themePreset.softDark,
            onSecondaryContainer = themePreset.onSoftDark,
            tertiary = themePreset.tertiaryDark,
            onTertiary = Color(0xFF0A0C10),
            tertiaryContainer = themePreset.softDark,
            onTertiaryContainer = themePreset.onSoftDark,
            background = DarkBackground,
            onBackground = DarkTextPrimary,
            surface = DarkCard,
            onSurface = DarkTextPrimary,
            surfaceVariant = DarkSurface,
            onSurfaceVariant = DarkTextSecondary,
            outline = DarkBorder,
            outlineVariant = Color(0xFF1E2533),
            error = ErrorRedLight,
            onError = Color(0xFF4C0519),
            errorContainer = Color(0xFF3E1220),
            onErrorContainer = Color(0xFFFFD6DD)
        )
    } else {
        lightColorScheme(
            primary = themePreset.primary,
            onPrimary = Color.White,
            primaryContainer = themePreset.softLight,
            onPrimaryContainer = themePreset.primaryDark,
            secondary = themePreset.secondaryLight,
            onSecondary = Color.White,
            secondaryContainer = themePreset.softLight,
            onSecondaryContainer = themePreset.primaryDark,
            tertiary = themePreset.tertiaryLight,
            onTertiary = Color.White,
            tertiaryContainer = themePreset.softLight,
            onTertiaryContainer = themePreset.primaryDark,
            background = LightBackground,
            onBackground = CharcoalText,
            surface = CardWhite,
            onSurface = CharcoalText,
            surfaceVariant = SurfaceWarm,
            onSurfaceVariant = SlateMuted,
            outline = SlateBorder,
            outlineVariant = SlateBorder,
            error = ErrorRed,
            onError = Color.White,
            errorContainer = ErrorRedSoft,
            onErrorContainer = ErrorRed
        )
    }

    val resolvedLightStatusBars = darkStatusBarIcons ?: !isDark

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = resolvedLightStatusBars
                controller.isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(
        LocalThemePreset provides themePreset,
        LocalIsDarkTheme provides isDark
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ZulvazaTypography,
            shapes = ZulvazaShapes,
            content = content
        )
    }
}
