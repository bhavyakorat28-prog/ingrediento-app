package com.bhavyakorat.ingrediento.ui.theme

/*
 * Color.kt: every colour the app uses, in one place.
 *
 * The colours come from the INGREDIENTO brand guidelines (Vault/INGREDIENTO_Brand_Guidelines.md).
 * A colour is written as Color(0xFFRRGGBB): "FF" = fully opaque, then the usual hex code.
 *
 * Want to change a colour? Change the hex value here, then run the app.
 * Run the unit tests afterwards: ColorContrastTest checks that text stays readable.
 */

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// ── Brand core palette (exact values from the brand guidelines) ─────────────────
val Forest = Color(0xFF263C32)      // primary brand colour: buttons, titles
val Cream = Color(0xFFF1EBDD)       // main background
val Sage = Color(0xFFA6B69A)        // selected states, chips
val Terracotta = Color(0xFFD58C61)  // small highlights only (ink text on it)

// ── Supporting neutrals ─────────────────────────────────────────────────────
val White = Color(0xFFFFFFFF)
val Ink = Color(0xFF202522)          // body text
val SoftSage = Color(0xFFE4EADD)     // gentle selected backgrounds
val Border = Color(0xFFDEDCCF)       // dividers

// The brand's muted text colour (#6F756D) is only 3.98:1 on cream, below the 4.5:1
// accessibility minimum. This slightly darker version passes (5.27:1).
val MutedText = Color(0xFF5C625A)

// Darker brand-family shades used for text, because Sage and Terracotta are too light
// to read as text on cream.
val SageDeep = Color(0xFF4E6450)        // "Ready to cook" text, success
val TerracottaDeep = Color(0xFF9A4F2A)  // missing-ingredient chips text

// The Indian veg / non-veg food mark (a small icon, not text). Chosen to stay at least
// 3:1 against both the white card (light theme) and the near-black card (dark theme).
val VegGreen = Color(0xFF2E9E4F)
val NonVegRed = Color(0xFFD9412E)

// ── Dark theme shades (deep forest-charcoal, cream text) ──────────────────────
val NightBackground = Color(0xFF141A16)
val NightSage = Color(0xFFB9C9AD)
val NightTerracotta = Color(0xFFE8A882)
val NightMuted = Color(0xFFBFC5BA)

/** Light colours, mapped onto Material 3's named "roles" (primary, surface, …). */
val LightColors = lightColorScheme(
    primary = Forest,
    onPrimary = Cream,
    primaryContainer = SoftSage,
    onPrimaryContainer = Forest,
    secondary = SageDeep,
    onSecondary = White,
    secondaryContainer = Sage,
    onSecondaryContainer = Forest,
    tertiary = TerracottaDeep,
    onTertiary = White,
    tertiaryContainer = Color(0xFFF6DCCB),
    onTertiaryContainer = Color(0xFF5A2A12),
    error = Color(0xFFA3392B),
    onError = White,
    background = Cream,
    onBackground = Ink,
    surface = Cream,
    onSurface = Ink,
    surfaceVariant = SoftSage,
    onSurfaceVariant = MutedText,
    surfaceContainerLowest = White,
    surfaceContainerLow = Color(0xFFF7F3EA),
    surfaceContainer = Color(0xFFEEE8D9),
    surfaceContainerHigh = Color(0xFFE9E3D3),
    surfaceContainerHighest = Color(0xFFE3DDCC),
    outline = Color(0xFF7A8077),
    outlineVariant = Border,
    // "Inverse" = the opposite colours, used by the snackbar ("Aloo Gobi deleted · Undo").
    inverseSurface = Forest,
    inverseOnSurface = Cream,
    inversePrimary = Sage,
)

/** Dark colours: same brand family, with light text on a deep background. */
val DarkColors = darkColorScheme(
    primary = NightSage,
    onPrimary = Color(0xFF1C2B24),
    primaryContainer = Color(0xFF31493D),
    onPrimaryContainer = SoftSage,
    secondary = Sage,
    onSecondary = Color(0xFF1C2B24),
    secondaryContainer = Color(0xFF3A4A3C),
    onSecondaryContainer = SoftSage,
    tertiary = NightTerracotta,
    onTertiary = Color(0xFF4A2410),
    tertiaryContainer = Color(0xFF6B3A20),
    onTertiaryContainer = Color(0xFFFFDCC8),
    error = Color(0xFFFFB4A9),
    onError = Color(0xFF690005),
    background = NightBackground,
    onBackground = Cream,
    surface = NightBackground,
    onSurface = Cream,
    surfaceVariant = Color(0xFF2A332D),
    onSurfaceVariant = NightMuted,
    // In this app "surfaceContainerLowest" is the CARD colour (recipe cards, settings cards,
    // the floating selection bar, search boxes). In light mode it is white on the cream page.
    // Material's own dark value is the DARKEST shade, which made every card look sunk into the
    // page. So in dark mode it is a little LIGHTER than the page: cards look raised, as in light
    // mode (dark theme pass, Session 9). ColorContrastTest checks this stays true.
    surfaceContainerLowest = Color(0xFF1D2520),
    surfaceContainerLow = Color(0xFF1A211C),
    surfaceContainer = Color(0xFF1E2620),
    surfaceContainerHigh = Color(0xFF252E28),
    surfaceContainerHighest = Color(0xFF2E3831),
    outline = Color(0xFF8C9387),
    outlineVariant = Color(0xFF3A443D),
    inverseSurface = Cream,
    inverseOnSurface = Ink,
    inversePrimary = Forest,
)

/**
 * Extra brand colours that Material 3 has no slot for: the terracotta accent,
 * the "Ready to cook" colour, and one soft tint per ingredient category.
 * Read them in a screen with: IngredientoTheme.colors.categoryTint("Vegetables")
 */
@Immutable
data class IngredientoColors(
    val accent: Color,          // terracotta badges (use onAccent text on it)
    val onAccent: Color,
    val ready: Color,           // "Ready to cook" text / icons
    val missing: Color,         // "missing tomato" text / icons
    val title: Color,           // big serif titles
    val categoryTints: Map<String, Color>,
    val defaultTint: Color,
) {
    /** The soft tile colour for an ingredient category (falls back to a neutral tint). */
    fun categoryTint(category: String): Color = categoryTints[category] ?: defaultTint
}

val LightIngredientoColors = IngredientoColors(
    accent = Terracotta,
    onAccent = Ink,
    ready = SageDeep,
    missing = TerracottaDeep,
    title = Forest,
    categoryTints = mapOf(
        "Vegetables" to Color(0xFFE4EADD),
        "Dals & Pulses" to Color(0xFFF3E3C8),
        "Grains & Flours" to Color(0xFFEFE6D2),
        "Dairy" to Color(0xFFE6ECF0),
        "Fruits & Nuts" to Color(0xFFF3E7C4),
        "Meat, Fish & Eggs" to Color(0xFFF3DEDC),
        "Spices & Masala" to Color(0xFFF6DDD0),
        "Others" to Color(0xFFECE6EF),
    ),
    defaultTint = Color(0xFFEEE8D9),
)

val DarkIngredientoColors = IngredientoColors(
    accent = NightTerracotta,
    onAccent = Color(0xFF2A1408),
    ready = NightSage,
    missing = NightTerracotta,
    title = Cream,
    categoryTints = mapOf(
        "Vegetables" to Color(0xFF26302A),
        "Dals & Pulses" to Color(0xFF3A3122),
        "Grains & Flours" to Color(0xFF353024),
        "Dairy" to Color(0xFF252D33),
        "Fruits & Nuts" to Color(0xFF38331F),
        "Meat, Fish & Eggs" to Color(0xFF3A2929),
        "Spices & Masala" to Color(0xFF3D2A22),
        "Others" to Color(0xFF312B35),
    ),
    defaultTint = Color(0xFF252E28),
)
