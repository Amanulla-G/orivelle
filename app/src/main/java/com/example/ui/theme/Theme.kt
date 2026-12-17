package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.core.findActivity

private val OrivelleDarkColorScheme = darkColorScheme(
    primary = OrivelleDarkAccent,
    onPrimary = Color(0xFF111318),
    primaryContainer = OrivelleDarkAccentContainer,
    onPrimaryContainer = Color(0xFFE6E3FF),
    secondary = Color(0xFF7B8499),
    onSecondary = Color(0xFF111318),
    secondaryContainer = OrivelleDarkSurfaceVariant,
    onSecondaryContainer = OrivelleDarkPrimaryText,
    tertiary = OrivelleSuccess,
    onTertiary = Color.White,
    background = OrivelleDarkBackground,
    onBackground = OrivelleDarkPrimaryText,
    surface = OrivelleDarkBackground,
    onSurface = OrivelleDarkPrimaryText,
    surfaceVariant = OrivelleDarkSurfaceVariant,
    onSurfaceVariant = OrivelleDarkSecondaryText,
    outline = OrivelleDarkBorder,
    outlineVariant = OrivelleDarkBorder,
    error = Color(0xFFF87171),
    onError = Color(0xFF111318)
)

private val OrivelleLightColorScheme = lightColorScheme(
    primary = OrivelleLightAccent,
    onPrimary = Color.White,
    primaryContainer = OrivelleLightAccentContainer,
    onPrimaryContainer = Color(0xFF28208A),
    secondary = OrivelleLightSecondaryText,
    onSecondary = Color.White,
    secondaryContainer = OrivelleLightSurfaceVariant,
    onSecondaryContainer = OrivelleLightPrimaryText,
    tertiary = OrivelleSuccess,
    onTertiary = Color.White,
    background = OrivelleLightBackground,
    onBackground = OrivelleLightPrimaryText,
    surface = OrivelleLightBackground,
    onSurface = OrivelleLightPrimaryText,
    surfaceVariant = OrivelleLightSurfaceVariant,
    onSurfaceVariant = OrivelleLightSecondaryText,
    outline = OrivelleLightBorder,
    outlineVariant = OrivelleLightBorder,
    error = OrivelleError,
    onError = Color.White
)

val OrivelleShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun OrivelleTheme(
    themeMode: String = "system",
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) OrivelleDarkColorScheme else OrivelleLightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = OrivelleShapes,
        content = content
    )
}
