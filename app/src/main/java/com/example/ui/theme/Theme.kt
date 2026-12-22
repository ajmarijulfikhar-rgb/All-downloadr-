package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class AjmeriExtraColors(
    val success: Color,
    val warning: Color,
    val cyanAccent: Color,
    val cardBorder: Color,
    val subtleSurface: Color,
    val brandYellow: Color,
    val isDark: Boolean,
)

val LocalAjmeriColors = staticCompositionLocalOf {
    AjmeriExtraColors(
        success = EmeraldOkDark,
        warning = AmberWarnDark,
        cyanAccent = BrandYellowDeep,
        cardBorder = HairlineGrey,
        subtleSurface = SurfaceMuted,
        brandYellow = BrandYellow,
        isDark = false
    )
}

private val LightColorScheme = lightColorScheme(
    primary = BrandYellow,
    onPrimary = TextDark,
    primaryContainer = BrandYellowSoft,
    onPrimaryContainer = TextDark,
    secondary = TextDark,
    onSecondary = PureWhite,
    secondaryContainer = SurfaceMuted,
    onSecondaryContainer = TextDark,
    tertiary = BrandYellowDeep,
    onTertiary = TextDark,
    background = PureWhite,
    onBackground = TextDark,
    surface = PureWhite,
    onSurface = TextDark,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = TextMuted,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = PureWhite,
    surfaceContainer = SoftOffWhite,
    surfaceContainerHigh = SurfaceMuted,
    surfaceContainerHighest = HairlineGrey,
    outline = BorderGrey,
    outlineVariant = HairlineGrey,
    error = CoralErrorDark,
    onError = PureWhite,
)

private val DarkColorScheme = darkColorScheme(
    primary = BrandYellow,
    onPrimary = TextDark,
    primaryContainer = DarkSurfaceHigh,
    onPrimaryContainer = BrandYellow,
    secondary = DarkText,
    onSecondary = DarkBackground,
    secondaryContainer = DarkSurfaceHigh,
    onSecondaryContainer = DarkText,
    tertiary = BrandYellowDeep,
    onTertiary = TextDark,
    background = DarkBackground,
    onBackground = DarkText,
    surface = DarkSurface,
    onSurface = DarkText,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = DarkTextMuted,
    surfaceContainerLowest = Color(0xFF0A0A0C),
    surfaceContainerLow = DarkBackground,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkBorder,
    outline = DarkBorder,
    outlineVariant = DarkSurfaceHigh,
    error = CoralError,
    onError = DarkBackground,
)

val AjmeriShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

enum class AppThemeMode(val storageKey: String, val label: String) {
    LIGHT("light", "Clean White"),
    DARK("dark", "Dark Mode"),
    SYSTEM("system", "System Default");

    companion object {
        fun fromKey(key: String?): AppThemeMode = entries.firstOrNull { it.storageKey == key } ?: LIGHT
    }
}

@Composable
fun AjmeriDownloaderTheme(
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (useDark) DarkColorScheme else LightColorScheme
    val extras = if (useDark) {
        AjmeriExtraColors(
            success = EmeraldOk,
            warning = AmberWarn,
            cyanAccent = BrandYellow,
            cardBorder = DarkBorder,
            subtleSurface = DarkSurfaceHigh,
            brandYellow = BrandYellow,
            isDark = true
        )
    } else {
        AjmeriExtraColors(
            success = EmeraldOkDark,
            warning = AmberWarnDark,
            cyanAccent = BrandYellowDeep,
            cardBorder = HairlineGrey,
            subtleSurface = SurfaceMuted,
            brandYellow = BrandYellow,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalAjmeriColors provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AjmeriTypography,
            shapes = AjmeriShapes,
            content = content
        )
    }
}
