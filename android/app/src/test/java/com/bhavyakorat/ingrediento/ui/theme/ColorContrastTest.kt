package com.bhavyakorat.ingrediento.ui.theme

/*
 * ColorContrastTest: checks that every important text/background pair in Color.kt
 * is easy to read (contrast ratio ≥ 4.5:1, the WCAG accessibility rule for normal text).
 *
 * If you change a colour in Color.kt and this test fails, the message tells you
 * which pair became hard to read. Run with: gradlew.bat testDebugUnitTest
 */

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class ColorContrastTest {

    /** "Relative luminance" = how bright a colour looks to the human eye (0 = black, 1 = white). */
    private fun luminance(c: Color): Double {
        fun channel(v: Float): Double =
            if (v <= 0.03928f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        return 0.2126 * channel(c.red) + 0.7152 * channel(c.green) + 0.0722 * channel(c.blue)
    }

    private fun contrast(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    private fun assertReadable(name: String, text: Color, background: Color, minimum: Double = 4.5) {
        val ratio = contrast(text, background)
        assertTrue("$name contrast is %.2f, needs at least %.1f".format(ratio, minimum), ratio >= minimum)
    }

    @Test
    fun lightThemeTextIsReadable() {
        val c = LightColors
        assertReadable("Light: text on background", c.onBackground, c.background)
        assertReadable("Light: muted text on background", c.onSurfaceVariant, c.background)
        assertReadable("Light: muted text on white card", c.onSurfaceVariant, c.surfaceContainerLowest)
        assertReadable("Light: button text", c.onPrimary, c.primary)
        assertReadable("Light: primary on background", c.primary, c.background)
        assertReadable("Light: selected chip text", c.onSecondaryContainer, c.secondaryContainer)
        assertReadable("Light: secondary text", c.secondary, c.background)
        assertReadable("Light: tertiary text", c.tertiary, c.background)
        assertReadable("Light: accent badge text", LightIngredientoColors.onAccent, LightIngredientoColors.accent)
        assertReadable("Light: snackbar text", c.inverseOnSurface, c.inverseSurface)
        assertReadable("Light: snackbar Undo", c.inversePrimary, c.inverseSurface)
        LightIngredientoColors.categoryTints.forEach { (category, tint) ->
            assertReadable("Light: text on $category tile", c.onSurface, tint)
        }
    }

    @Test
    fun darkThemeTextIsReadable() {
        val c = DarkColors
        assertReadable("Dark: text on background", c.onBackground, c.background)
        assertReadable("Dark: muted text on background", c.onSurfaceVariant, c.background)
        assertReadable("Dark: muted text on high surface", c.onSurfaceVariant, c.surfaceContainerHigh)
        assertReadable("Dark: button text", c.onPrimary, c.primary)
        assertReadable("Dark: selected chip text", c.onSecondaryContainer, c.secondaryContainer)
        assertReadable("Dark: tertiary text", c.tertiary, c.background)
        assertReadable("Dark: accent badge text", DarkIngredientoColors.onAccent, DarkIngredientoColors.accent)
        assertReadable("Dark: snackbar text", c.inverseOnSurface, c.inverseSurface)
        assertReadable("Dark: snackbar Undo", c.inversePrimary, c.inverseSurface)
        DarkIngredientoColors.categoryTints.forEach { (category, tint) ->
            assertReadable("Dark: text on $category tile", c.onSurface, tint)
        }
    }

    /**
     * Cards (surfaceContainerLowest) must be a little LIGHTER than the page in both themes,
     * otherwise they look sunk in instead of raised (dark theme pass, Session 9).
     */
    @Test
    fun cardsAreLighterThanThePage() {
        listOf("Light" to LightColors, "Dark" to DarkColors).forEach { (theme, c) ->
            assertTrue(
                "$theme: cards must be lighter than the page background",
                luminance(c.surfaceContainerLowest) > luminance(c.background),
            )
        }
    }

    /** Recipe cards (Results screen): text on the card, the "+ Tomato" chip, the veg mark. */
    @Test
    fun recipeCardColoursAreReadable() {
        listOf(
            Triple("Light", LightColors, LightIngredientoColors),
            Triple("Dark", DarkColors, DarkIngredientoColors),
        ).forEach { (theme, c, brand) ->
            val card = c.surfaceContainerLowest
            assertReadable("$theme: dish name on card", c.onSurface, card)
            assertReadable("$theme: meta text on card", c.onSurfaceVariant, card)
            assertReadable("$theme: 'Uses ...' text on card", brand.ready, card)
            assertReadable("$theme: missing chip text", c.onTertiaryContainer, c.tertiaryContainer)
            // Icons only need 3:1 (WCAG "non-text contrast").
            assertReadable("$theme: veg mark on card", VegGreen, card, minimum = 3.0)
            assertReadable("$theme: non-veg mark on card", NonVegRed, card, minimum = 3.0)
        }
    }

    @Test
    fun brandCoreColoursAreExact() {
        // The brand guidelines say these must never change silently.
        assertTrue(Forest == Color(0xFF263C32))
        assertTrue(Cream == Color(0xFFF1EBDD))
        assertTrue(Sage == Color(0xFFA6B69A))
        assertTrue(Terracotta == Color(0xFFD58C61))
    }
}
