package com.jaroapps.automotivetycoon.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = TycoonAmber,
    onPrimary = TycoonInk,
    primaryContainer = TycoonSlate,
    onPrimaryContainer = TycoonWhite,
    secondary = TycoonTeal,
    onSecondary = TycoonInk,
    tertiary = TycoonAmberLight,
    onTertiary = TycoonInk,
    background = TycoonInk,
    onBackground = TycoonWhite,
    surface = TycoonNavy,
    onSurface = TycoonWhite,
    surfaceVariant = TycoonSlate,
    onSurfaceVariant = Color(0xFFB6C2CE),
    outline = Color(0xFF53677B)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF89520A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE2B8),
    onPrimaryContainer = Color(0xFF2D1A00),
    secondary = Color(0xFF286E61),
    onSecondary = Color.White,
    tertiary = Color(0xFF8A4D00),
    onTertiary = Color.White,
    background = TycoonPaper,
    onBackground = TycoonInk,
    surface = Color.White,
    onSurface = TycoonInk,
    surfaceVariant = Color(0xFFE2E8EE),
    onSurfaceVariant = Color(0xFF4F5F6F),
    outline = Color(0xFF7D8B98)
)

@Composable
fun AutomotiveTycoonTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
