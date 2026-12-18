package com.bhavyakorat.ingrediento.ui.theme

/*
 * Motion.kt: the app's animation "tokens". This is where the smooth feeling comes from.
 *
 * A *spring* animation moves like a real spring: fast at first, then it settles
 * naturally. It feels more alive than a fixed-time animation.
 *  - dampingRatio: lower = more bounce (1.0 = no bounce at all)
 *  - stiffness:    higher = faster
 *
 * Accessibility: some people switch on Settings → Accessibility → "Remove animations".
 * When that's on, every token below becomes snap() (an instant change).
 * Always use these tokens in screens instead of writing spring(...) by hand.
 */

import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset

/** True when the phone's "Remove animations" setting is on. Provided by IngredientoTheme. */
val LocalReduceMotion = staticCompositionLocalOf { false }

/** Reads the system animation setting once when the screen is created. */
@Composable
internal fun rememberReduceMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

object Motion {
    /** Tile press/select, check-badge pop: quick with a little bounce. */
    @Composable
    @ReadOnlyComposable
    fun <T> snappy(): FiniteAnimationSpec<T> =
        if (LocalReduceMotion.current) snap()
        else spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)

    /** Sheets, selection bar, layout changes: calm, no bounce. */
    @Composable
    @ReadOnlyComposable
    fun <T> gentle(): FiniteAnimationSpec<T> =
        if (LocalReduceMotion.current) snap()
        else spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessLow)

    /**
     * Lists: a row or tile gliding to its new place when the list changes (search, filter,
     * delete, ↑ ↓ reorder). Calm and without bounce like gentle(), but quicker, so the grid
     * keeps up while you type. Used in every list as:
     *   Modifier.animateItem(Motion.fadeQuick(), Motion.itemMove(), Motion.fadeQuick())
     * (fade in, move, fade out). Change it here and every list in the app follows.
     */
    @Composable
    @ReadOnlyComposable
    fun itemMove(): FiniteAnimationSpec<IntOffset> =
        if (LocalReduceMotion.current) snap()
        else spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
            visibilityThreshold = IntOffset.VisibilityThreshold,
        )

    /** Fades when content swaps (150 ms). */
    @Composable
    @ReadOnlyComposable
    fun <T> fadeQuick(): FiniteAnimationSpec<T> =
        if (LocalReduceMotion.current) snap()
        else tween(durationMillis = 150, easing = FastOutSlowInEasing)

    /** Tab-to-tab fade (220 ms). */
    @Composable
    @ReadOnlyComposable
    fun <T> fadeThrough(): FiniteAnimationSpec<T> =
        if (LocalReduceMotion.current) snap()
        else tween(durationMillis = 220, easing = FastOutSlowInEasing)

    // Results list entrance: each card starts 30 ms after the previous one (max 8 cards).
    const val STAGGER_DELAY_MS = 30
    const val STAGGER_MAX_ITEMS = 8
    const val STAGGER_ITEM_MS = 220

    /** How small a tile/card gets while your finger presses it. */
    const val PRESSED_SCALE = 0.96f
}
