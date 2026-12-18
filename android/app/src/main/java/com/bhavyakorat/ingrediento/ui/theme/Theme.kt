package com.bhavyakorat.ingrediento.ui.theme

/*
 * Theme.kt: wraps the whole app so every screen gets the same colours, fonts,
 * shapes and motion settings.
 *
 * Usage (already done in MainActivity):
 *     IngredientoTheme { ...screens... }
 *
 * Inside a screen:
 *     MaterialTheme.colorScheme.primary      → standard Material colours (Color.kt)
 *     MaterialTheme.typography.displayMedium → text styles (Type.kt)
 *     IngredientoTheme.colors.ready          → our extra brand colours
 *
 * We do NOT use "dynamic colour" (Material You wallpaper colours): the brand palette
 * is the app's personality.
 */

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

private val LocalIngredientoColors = staticCompositionLocalOf { LightIngredientoColors }

@Composable
fun IngredientoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(), // MainActivity passes the Settings choice (System / Light / Dark)
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalIngredientoColors provides if (darkTheme) DarkIngredientoColors else LightIngredientoColors,
        LocalReduceMotion provides rememberReduceMotion(),
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = IngredientoTypography,
            shapes = IngredientoShapes,
            content = content,
        )
    }
}

/** Shortcut to our extra colours: IngredientoTheme.colors.accent */
object IngredientoTheme {
    val colors: IngredientoColors
        @Composable @ReadOnlyComposable
        get() = LocalIngredientoColors.current
}
