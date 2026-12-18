package com.bhavyakorat.ingrediento.ui.components

/*
 * SnackbarLift: floating buttons step UP while the little message bar
 * ("Aloo Gobi deleted · Undo") is showing, so the bar never covers them (BUG-003).
 *
 * The problem: the message bar (a "snackbar") lives in the app root, IngredientoAppRoot.
 * The floating things live inside the screens: Studio's ＋ New recipe button, Kitchen's
 * selection bar. They can't see each other.
 *
 * The fix, in two parts:
 *  1. The root MEASURES the snackbar's height and hands it down the screen tree with
 *     LocalSnackbarHeight. (A CompositionLocal is a value every screen can read without
 *     it being passed through every function, like a "global" for one part of the UI.)
 *     No snackbar = 0 dp.
 *  2. A floating button calls rememberSnackbarLift() and moves itself up by that much:
 *
 *        val lift = rememberSnackbarLift()
 *        Button(modifier = Modifier.offset { IntOffset(0, -lift.value.roundToPx()) })
 *
 * The move uses the gentle spring from Motion.kt (instant when "Remove animations" is on).
 * It is read inside offset { } on purpose: then only the button's POSITION is redrawn each
 * frame, not the whole screen, which keeps the animation smooth.
 */

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bhavyakorat.ingrediento.ui.theme.Motion

/** Height of the snackbar showing right now (0 dp when there is none). Set by IngredientoAppRoot. */
val LocalSnackbarHeight = compositionLocalOf { 0.dp }

/** How far a floating button should move up right now, animated. Read `.value` inside `offset { }`. */
@Composable
fun rememberSnackbarLift(): State<Dp> =
    animateDpAsState(
        targetValue = LocalSnackbarHeight.current,
        animationSpec = Motion.gentle(),
        label = "snackbarLift",
    )
