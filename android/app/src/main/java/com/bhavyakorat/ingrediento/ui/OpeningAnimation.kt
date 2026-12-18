package com.bhavyakorat.ingrediento.ui

/*
 * OpeningAnimation: the first second of the app.
 *
 *   1. It starts as an exact copy of Android's splash screen (green, bowl in the middle), so you
 *      never see the change from one to the other.
 *   2. The letters of "INGREDIENTO" float up softly, one after the other from the middle
 *      outwards; then "Version 1.0.0" does the same. A short wait.
 *   3. We zoom into the big leaf. The bowl and the words fade, the leaf turns into a window,
 *      and through it you see the app. The window grows until the green is gone.
 *
 * How does a leaf become a window? We draw ONE shape: a rectangle as big as the screen with the
 * leaf inside it, filled with the "even-odd" rule. That rule means: where two shapes overlap,
 * paint nothing. So the leaf is a real hole, and the app (already running underneath) shows.
 *
 * - A tap skips the waiting.
 * - Phone setting "Remove animations" on: the logo and version stand still, then the app is there.
 * - It only plays on a real app start, not when you turn the phone (see MainActivity).
 *
 * Want it slower or faster? Change WORDS_MS, HOLD_MS and ZOOM_MS.
 */

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.bhavyakorat.ingrediento.R
import com.bhavyakorat.ingrediento.ui.theme.IngredientoTheme
import com.bhavyakorat.ingrediento.ui.theme.Inter
import com.bhavyakorat.ingrediento.ui.theme.LocalReduceMotion
import com.bhavyakorat.ingrediento.ui.theme.Spacing
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow

private const val WORDS_MS = 1500   // letters, then the version, float in
private const val HOLD_MS = 450L    // then everything stands still
private const val ZOOM_MS = 950     // the leaf opens

// Slow start, then faster and faster: it feels like flying INTO the leaf.
private val ZoomEasing = CubicBezierEasing(0.5f, 0f, 0.75f, 0.6f)

// Each letter: quick at first, then it glides very softly into its place.
private val WordsEasing = CubicBezierEasing(0.2f, 0.6f, 0.2f, 1f)
private const val NAME = "INGREDIENTO"

// The same shapes and colours as res/drawable/ic_bowl_mark.xml (108 x 108 grid, shrunk to 84%).
private const val BOWL = "M26,56 H82 C82,72 70,82 54,82 C38,82 26,72 26,56 Z"
private const val BIG_LEAF = "M54,51 C54,36 63,27 78,26 C78,41 69,51 54,51 Z"
private const val SMALL_LEAF = "M51,51 C51,41 44,35 33,34 C33,45 40,51 51,51 Z"
private val Cream = Color(0xFFF1EBDD)
private val Sage = Color(0xFFA6B69A)
private val GRID_CENTER = Offset(54f, 54f)

/** The middle of the big leaf, and how far its edge is from there at the narrowest spot (grid units). */
private val LEAF_CENTER = Offset(66f, 38.7f)
private const val LEAF_HALF_WIDTH = 7.8f

/** Android draws the splash icon 288 dp big. Ours must be exactly as big, or the logo would jump. */
private val SPLASH_ICON = 288.dp

/** How much the leaf must grow so that the whole screen fits inside it (a little extra to be safe). */
internal fun leafZoomToCover(screen: Size, unit: Float): Float =
    hypot(screen.width, screen.height) / 2f / (LEAF_HALF_WIDTH * unit) * 1.15f

/** 1 → 0 while `progress` goes from 0 to `end`; stays 0 afterwards. */
internal fun fadeOutBy(progress: Float, end: Float): Float = (1f - progress / end).coerceIn(0f, 1f)

/**
 * The words share one clock (0 → 1). Each part gets its own slice of it: it starts at `from` and
 * needs `length`. Returns how far that part is, already softened by WordsEasing.
 */
internal fun slice(clock: Float, from: Float, length: Float): Float =
    WordsEasing.transform(((clock - from) / length).coerceIn(0f, 1f))

/** When letter number `index` starts: the middle one first, the outer ones last (0 … 0.3). */
internal fun letterStart(index: Int, count: Int): Float {
    val middle = (count - 1) / 2f
    return if (middle == 0f) 0f else abs(index - middle) / middle * 0.3f
}

/**
 * Right after the start the phone is still busy building the first screen and skips frames.
 * An animation started then would jump ("pop"). So wait until 4 frames in a row came on time,
 * but never longer than 1.2 seconds.
 */
private suspend fun waitUntilSmooth() {
    withTimeoutOrNull(1_200) {
        var last = withFrameNanos { it }
        var good = 0
        while (good < 4) {
            val now = withFrameNanos { it }
            good = if (now - last < 34_000_000L) good + 1 else 0   // 34 ms = 2 frames
            last = now
        }
    }
}

@Composable
fun OpeningAnimation(onFinished: () -> Unit, modifier: Modifier = Modifier) {
    val finished by rememberUpdatedState(onFinished)
    val reduceMotion = LocalReduceMotion.current
    val words = remember { Animatable(if (reduceMotion) 1f else 0f) }   // 0 = no text, 1 = text
    val zoom = remember { Animatable(0f) }                               // 0 = logo, 1 = the app
    val tapped = remember { CompletableDeferred<Unit>() }

    LaunchedEffect(Unit) {
        // The words float in, then a short wait. A tap stops this part: we go on at once.
        // (We wait for the words to FINISH, not for a fixed time: phones can be set to play
        // animations slower, and then the zoom would start before the version is there.)
        val show = launch {
            if (!reduceMotion) {
                waitUntilSmooth()
                words.animateTo(1f, tween(WORDS_MS, easing = LinearEasing))
            }
            delay(if (reduceMotion) 900L else HOLD_MS)
        }
        val skip = launch { tapped.await(); show.cancel() }
        show.join()
        skip.cancel()
        if (!reduceMotion) zoom.animateTo(1f, tween(ZOOM_MS, easing = ZoomEasing))
        finished()
    }

    OpeningPicture(
        words = { words.value },
        zoom = { zoom.value },
        modifier = modifier
            // Catches touches, so you can't press a button you can't see yet.
            .pointerInput(Unit) { detectTapGestures { tapped.complete(Unit) } }
            // TalkBack doesn't need to read a logo: it goes straight to the app underneath.
            .clearAndSetSemantics { },
    )
}

/**
 * Draws one moment of the animation. `words` and `zoom` are functions, not plain numbers: they
 * are read while DRAWING, so Compose doesn't have to rebuild anything 60-120 times a second.
 */
@Composable
private fun OpeningPicture(words: () -> Float, zoom: () -> Float, modifier: Modifier = Modifier) {
    val green = colorResource(R.color.splash_background)
    val bowl = remember { PathParser().parsePathString(BOWL).toPath() }
    val bigLeaf = remember { PathParser().parsePathString(BIG_LEAF).toPath() }
    val smallLeaf = remember { PathParser().parsePathString(SMALL_LEAF).toPath() }
    // Re-used in every frame instead of making new ones (less work = smoother).
    val moved = remember { Path() }
    val matrix = remember { Matrix() }

    Box(modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val p = zoom()
            val unit = SPLASH_ICON.toPx() / 108f * 0.84f               // one grid step in pixels
            // Growing ×2, ×2, ×2 … (a power) looks like a steady zoom. Plain adding looks jerky.
            val size = unit * leafZoomToCover(this.size, unit).pow(p)
            // The leaf starts where the logo has it, and glides to the middle of the screen.
            val start = center + (LEAF_CENTER - GRID_CENTER) * unit
            val leafAt = lerp(start, center, p)

            fun place(shape: Path): Path = moved.apply {
                reset()
                addPath(shape)
                matrix.reset()
                matrix.translate(leafAt.x, leafAt.y)
                matrix.scale(size, size)
                matrix.translate(-LEAF_CENTER.x, -LEAF_CENTER.y)
                transform(matrix)
            }

            // 1. Green everywhere, except inside the leaf.
            place(bigLeaf)
            moved.fillType = PathFillType.EvenOdd
            moved.addRect(Rect(Offset.Zero, this.size))
            drawPath(moved, green)
            moved.fillType = PathFillType.NonZero
            // 2. The cream leaf in the hole: it fades, and the app appears.
            val leafAlpha = fadeOutBy(p, 0.45f)
            if (leafAlpha > 0f) drawPath(place(bigLeaf), Cream, alpha = leafAlpha)
            // 3. The rest of the logo fades a bit sooner.
            val restAlpha = fadeOutBy(p, 0.35f)
            if (restAlpha > 0f) {
                drawPath(place(bowl), Cream, alpha = restAlpha)
                drawPath(place(smallLeaf), Sage, alpha = restAlpha)
            }
        }

        // When the zoom starts, the words fade first (before the growing bowl reaches them).
        val leaving = { fadeOutBy(zoom(), 0.1f) }
        // The name is part of the logo, so it doesn't grow with the phone's font size.
        val density = LocalDensity.current
        val nameSize = with(density) { 22.dp.toSp() }
        val rise = with(density) { 14.dp.toPx() }
        // One Text per letter, so each can move on its own.
        Row(Modifier.align(Alignment.Center).offset(y = 112.dp)) {
            NAME.forEachIndexed { index, letter ->
                val from = letterStart(index, NAME.length)
                Text(
                    letter.toString(),
                    fontFamily = Inter,
                    fontWeight = FontWeight.Medium,
                    fontSize = nameSize,
                    color = Cream,
                    modifier = Modifier
                        .padding(horizontal = 2.4.dp)   // the wide spacing of the wordmark
                        .graphicsLayer {
                            val p = slice(words(), from, length = 0.5f)
                            alpha = p * leaving()
                            translationY = (1f - p) * rise
                        },
                )
            }
        }
        Text(
            stringResource(R.string.opening_version, appVersion()),
            style = MaterialTheme.typography.labelLarge,
            color = Sage,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = Spacing.xl)
                .graphicsLayer {
                    val p = slice(words(), from = 0.5f, length = 0.5f)
                    alpha = p * leaving()
                    translationY = (1f - p) * rise
                },
        )
    }
}

/** "1.0.0": the versionName from app/build.gradle.kts. Change it there and it changes here. */
@Composable
private fun appVersion(): String {
    val context = LocalContext.current
    return remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }
}

@Preview(name = "Opening · logo", widthDp = 360, heightDp = 720)
@Composable
private fun OpeningLogoPreview() {
    IngredientoTheme { OpeningPicture(words = { 1f }, zoom = { 0f }) }
}

@Preview(name = "Opening · halfway", widthDp = 360, heightDp = 720, showBackground = true)
@Composable
private fun OpeningZoomPreview() {
    IngredientoTheme { OpeningPicture(words = { 1f }, zoom = { 0.5f }) }
}
