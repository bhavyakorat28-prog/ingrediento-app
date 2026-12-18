package com.bhavyakorat.ingrediento.ui.theme

/*
 * Type.kt: the app's fonts and text sizes.
 *
 * Two free Google Fonts (SIL Open Font License, licence files in android/licenses/):
 *  - DM Serif Display: elegant serif, only for big moments (screen titles, recipe names).
 *  - Inter: clean and very readable, for everything else.
 * The font files live in app/src/main/res/font/.
 *
 * Inter is a "variable font": one file holds every weight (thin → black).
 * FontVariation.weight(600) asks that file for the SemiBold version.
 *
 * Sizes use "sp" (scale-independent pixels), so text grows when the user picks
 * a bigger font size in phone settings.
 */

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.bhavyakorat.ingrediento.R

val DmSerifDisplay = FontFamily(
    Font(R.font.dm_serif_display, FontWeight.Normal),
)

/** Makes one Inter weight from the variable font file. */
private fun interWeight(weight: FontWeight) = Font(
    resId = R.font.inter,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

val Inter = FontFamily(
    interWeight(FontWeight.Normal),
    interWeight(FontWeight.Medium),
    interWeight(FontWeight.SemiBold),
    interWeight(FontWeight.Bold),
)

private fun serif(size: Int, lineHeight: Int, spacing: Double = -0.01) = TextStyle(
    fontFamily = DmSerifDisplay,
    fontWeight = FontWeight.Normal,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = spacing.em, // slightly tight looks premium on big serif text
)

private fun sans(size: Int, lineHeight: Int, weight: FontWeight, spacing: Double = 0.0) = TextStyle(
    fontFamily = Inter,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = spacing.em,
)

/**
 * Which style to use where:
 *  displayMedium  → screen titles ("What's in your kitchen?")
 *  displaySmall   → recipe name on the detail page
 *  titleMedium    → card titles, section headers
 *  bodyLarge      → normal reading text (recipe steps)
 *  labelLarge     → buttons and chips
 *  labelMedium    → small meta text (⏱ 35 min)
 */
val IngredientoTypography = Typography(
    displayLarge = serif(44, 52, -0.02),
    displayMedium = serif(34, 40, -0.015),
    displaySmall = serif(28, 34),
    headlineLarge = serif(28, 34),
    headlineMedium = serif(24, 30),
    headlineSmall = sans(22, 28, FontWeight.SemiBold),
    titleLarge = sans(20, 26, FontWeight.SemiBold),
    titleMedium = sans(18, 24, FontWeight.SemiBold),
    titleSmall = sans(14, 20, FontWeight.SemiBold),
    bodyLarge = sans(16, 24, FontWeight.Normal),
    bodyMedium = sans(14, 20, FontWeight.Normal),
    bodySmall = sans(12, 16, FontWeight.Normal),
    labelLarge = sans(14, 20, FontWeight.SemiBold, 0.005),
    labelMedium = sans(12, 16, FontWeight.Medium, 0.01),
    labelSmall = sans(11, 16, FontWeight.Medium, 0.02),
)
