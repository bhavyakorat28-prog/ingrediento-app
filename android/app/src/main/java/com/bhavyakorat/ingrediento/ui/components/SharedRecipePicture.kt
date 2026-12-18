package com.bhavyakorat.ingrediento.ui.components

/*
 * SharedRecipePicture: the "card grows into the recipe page" animation.
 *
 * What the user sees: tap a dish card and its small tinted emoji picture smoothly
 * moves and grows into the big picture at the top of the recipe page. Press Back
 * (or swipe back) and it shrinks back into the card.
 *
 * How it works (a "shared-element transition"):
 *  1. IngredientoAppRoot wraps the whole NavHost in a SharedTransitionLayout. That is
 *     the stage on which the flying picture is drawn while two screens swap.
 *  2. Each screen that takes part (Results, Saved, recipe page) tells us which
 *     animation it belongs to (ProvideNavAnimationScope below).
 *  3. Both pictures use Modifier.recipePictureTransition(recipeId). Same recipe id = same key,
 *     so Compose knows "these two are the same thing" and animates one into the other.
 *  4. Both pictures are SQUARE emoji collages drawn in the same proportions (card 96dp,
 *     recipe page 184dp), so we simply SCALE the picture (ScaleToBounds) instead of
 *     laying it out again at every in-between size. Laying out again made the big emojis
 *     spill out of the small box mid-flight (seen on the emulator, Session 6).
 *
 * In Android Studio previews (no SharedTransitionLayout around them) and when the phone's
 * "Remove animations" setting is on, recipePictureTransition simply does nothing.
 */

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import com.bhavyakorat.ingrediento.ui.theme.LocalReduceMotion

/** The stage (set once in IngredientoAppRoot). null = no shared animations here (e.g. previews). */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

/** The enter/exit animation of the screen we are inside (set per screen in AppNavHost). */
val LocalNavAnimationScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/** Gives [content] the screen's animation scope, so its pictures can fly to the next screen. */
@Composable
fun ProvideNavAnimationScope(scope: AnimatedVisibilityScope, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalNavAnimationScope provides scope, content = content)
}

/**
 * The flight path: a calm spring (no bounce), like Motion.gentle() but for a rectangle
 * (position + size). A little stiffer than gentle so the page doesn't feel slow to open.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
private val PictureBounds = BoundsTransform { _, _ ->
    spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
        visibilityThreshold = Rect.VisibilityThreshold,
    )
}

/**
 * Put this FIRST on the tinted picture of a dish, before size and background.
 * @param shape the picture's rounded corners, so the flying copy is clipped the same way.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.recipePictureTransition(recipeId: String, shape: Shape = RectangleShape): Modifier {
    val stage = LocalSharedTransitionScope.current ?: return this
    val screen = LocalNavAnimationScope.current ?: return this
    if (LocalReduceMotion.current) return this
    return with(stage) {
        this@recipePictureTransition.sharedBounds(
            sharedContentState = rememberSharedContentState(key = "recipe-picture-$recipeId"),
            animatedVisibilityScope = screen,
            boundsTransform = PictureBounds,
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.Fit),
            clipInOverlayDuringTransition = OverlayClip(shape),
        )
    }
}
