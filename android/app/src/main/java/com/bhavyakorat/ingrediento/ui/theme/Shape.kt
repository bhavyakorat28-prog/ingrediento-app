package com.bhavyakorat.ingrediento.ui.theme

/*
 * Shape.kt: how round the corners are, plus the spacing scale.
 * Rounded, soft corners are part of the calm, premium feel.
 */

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val IngredientoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),     // ingredient tiles
    large = RoundedCornerShape(24.dp),      // recipe cards
    extraLarge = RoundedCornerShape(28.dp), // bottom sheets
)

/** Fully rounded ends, for chips and buttons. */
val PillShape = RoundedCornerShape(percent = 50)

/**
 * Spacing scale: always use these instead of random numbers, so the whole app
 * lines up. Example: Modifier.padding(horizontal = Spacing.screen)
 */
object Spacing {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    val xxxl = 48.dp

    /** Left/right padding of every screen. */
    val screen = 20.dp
}
