package com.bhavyakorat.ingrediento.ui.guide

/*
 * QuickGuide: the 3-step "how to use the app" guide that new users see ONCE.
 *
 *   Step 1 (Kitchen)  the screen goes dark except the ingredient tiles → tick what you have → Next
 *   Step 2 (Kitchen)  the light glides to the bar at the bottom → "Tap Find dishes"
 *   Step 3 (Results)  a small card explains Ready to cook / Almost there → "Got it"
 *
 * The user does the REAL thing at each step (taps the real tile, the real button),
 * so after the guide they have already used the app once. "Skip guide" ends it at any time.
 * When it ends, DataStore remembers it ("guide_done"), so it never shows again;
 * Settings → "Show the quick guide again" switches it back on.
 *
 * Words you will see below:
 *   SPOTLIGHT = a dark see-through layer over the screen with a bright "hole" over one thing.
 *   WINDOW COORDINATES = x/y measured from the top-left corner of the whole app window.
 *     The screens report where the tile/bar is in window coordinates, and the spotlight
 *     turns them into its own coordinates (it may not start at the very top of the window).
 */

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.Animatable
import com.bhavyakorat.ingrediento.R
import com.bhavyakorat.ingrediento.ui.theme.IngredientoTheme
import com.bhavyakorat.ingrediento.ui.theme.LocalReduceMotion
import com.bhavyakorat.ingrediento.ui.theme.Motion
import com.bhavyakorat.ingrediento.ui.theme.Spacing
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The three steps, in order. [number] is what the user sees ("Step 2 of 3"). */
enum class GuideStep(val number: Int) {
    /** Kitchen: tick the ingredient tiles you have, then Next. */
    PICK(1),
    /** Kitchen: tap Find dishes in the bar. */
    FIND(2),
    /** Results: what Ready to cook / Almost there mean, tap a dish. */
    OPEN(3);

    companion object {
        val COUNT = entries.size

        /**
         * Which step the KITCHEN screen shows (pure rule, tested in QuickGuideTest).
         * null = no guide (already done, or the recipe book isn't loaded yet).
         * Step 1 until you ticked something AND pressed Next ([pressedNext]); then step 2.
         * (Untick everything in step 2 and you're back at step 1.)
         */
        fun forKitchen(guideOn: Boolean, dataReady: Boolean, hasSelection: Boolean, pressedNext: Boolean): GuideStep? = when {
            !guideOn || !dataReady -> null
            hasSelection && pressedNext -> FIND
            else -> PICK
        }
    }
}

/**
 * The spotlight for steps 1 and 2. Put it as the LAST child of a full-screen Box, so it lies
 * on top of everything else.
 *
 * [target] = where the thing to tap is, in window coordinates (null = not measured yet:
 * then the whole screen is dimmed and the card sits in the middle).
 * Taps inside the bright hole reach the real tile/button underneath; taps anywhere else
 * are swallowed, so the user can't wander off by accident.
 */
@Composable
fun GuideSpotlight(
    step: GuideStep,
    target: Rect?,
    title: String,
    body: String,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    /** Step 1 only: the Next button (null = no Next button). */
    onNext: (() -> Unit)? = null,
    nextEnabled: Boolean = true,
) {
    val reduceMotion = LocalReduceMotion.current
    // Where this layer starts in the window (to turn window coordinates into our own).
    var origin by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    val holePadding = with(density) { 6.dp.toPx() }
    val cornerRadius = with(density) { 22.dp.toPx() }
    val ringWidth = with(density) { 3.dp.toPx() }

    // Where the hole should be, in OUR coordinates, a little bigger than the target.
    val wantedHole = target?.translate(-origin)?.inflate(holePadding)
    // The hole GLIDES from the tile to the bar when the step changes (a spring), but within
    // one step it sticks to its target exactly (e.g. while the tiles scroll), with no lag.
    val holeAnim = remember { Animatable(Rect.Zero, Rect.VectorConverter) }
    var holeReady by remember { mutableStateOf(false) }
    var holeStep by remember { mutableStateOf(step) }
    var gliding by remember { mutableStateOf(false) }
    val glideSpec = Motion.gentle<Rect>()
    LaunchedEffect(wantedHole, step) {
        val goal = wantedHole ?: return@LaunchedEffect
        when {
            !holeReady -> { holeAnim.snapTo(goal); holeReady = true; holeStep = step }
            holeStep != step || gliding -> {
                // (If a newer position interrupts this, gliding stays true and the next run carries on.)
                holeStep = step
                gliding = true
                holeAnim.animateTo(goal, glideSpec)
                gliding = false
            }
            else -> holeAnim.snapTo(goal)
        }
    }
    val hole: Rect? = if (holeReady) holeAnim.value else null

    // Fade the dark layer in, so it never just "slams" onto the screen.
    val appear = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val fadeSpec = Motion.fadeThrough<Float>()
    LaunchedEffect(Unit) { appear.animateTo(1f, fadeSpec) }

    // A soft ring around the hole that breathes, to say "tap here". Still when "Remove animations" is on.
    val pulse = if (reduceMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "guide pulse")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
            label = "guide pulse value",
        )
        value
    }
    val ringColor = MaterialTheme.colorScheme.primaryContainer

    Box(modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInWindow() }) {
        // 1) The picture: dark layer, then "erase" the hole out of it.
        //    Offscreen = draw this layer on its own first, so BlendMode.Clear only erases
        //    our dark layer and not the screen underneath.
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    alpha = appear.value
                },
        ) {
            drawRect(SCRIM)
            if (hole != null) {
                val radius = CornerRadius(cornerRadius)
                drawRoundRect(Color.Black, hole.topLeft, hole.size, radius, blendMode = BlendMode.Clear)
                val grow = ringWidth * (1f + 2f * pulse)
                val ring = hole.inflate(grow)
                drawRoundRect(
                    color = ringColor.copy(alpha = 0.9f - 0.5f * pulse),
                    topLeft = ring.topLeft,
                    size = ring.size,
                    cornerRadius = CornerRadius(cornerRadius + grow),
                    style = Stroke(width = ringWidth),
                )
            }
        }

        // 2) The touch blockers (4 invisible boxes AROUND the hole) and the card.
        GuideLayout(hole) {
            repeat(4) { Box(Modifier.layoutId(BLOCKER).swallowTouches()) }
            GuideCard(
                step = step,
                title = title,
                body = body,
                modifier = Modifier.layoutId(CARD),
            ) {
                TextButton(onClick = onSkip) { Text(stringResource(R.string.guide_skip)) }
                if (onNext != null) {
                    Spacer(Modifier.width(Spacing.s))
                    Button(onClick = onNext, enabled = nextEnabled) { Text(stringResource(R.string.guide_next)) }
                }
            }
        }
    }
}

/**
 * Places the 4 blockers around [hole] (above, below, left, right) and the card next to the hole:
 * BELOW it when the hole is in the top half of the screen, ABOVE it otherwise.
 */
@Composable
private fun GuideLayout(hole: Rect?, content: @Composable () -> Unit) {
    val margin = Spacing.screen
    val gap = Spacing.l
    val maxCardWidth = 480.dp
    Layout(content = content, modifier = Modifier.fillMaxSize()) { measurables, constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val marginPx = margin.roundToPx()
        val gapPx = gap.roundToPx()

        // The hole in whole pixels, kept inside the screen.
        val left = hole?.left?.roundToInt()?.coerceIn(0, w) ?: 0
        val top = hole?.top?.roundToInt()?.coerceIn(0, h) ?: 0
        val right = hole?.right?.roundToInt()?.coerceIn(left, w) ?: 0
        val bottom = hole?.bottom?.roundToInt()?.coerceIn(top, h) ?: 0

        // x, y, width, height of each blocker. No hole = one blocker over everything.
        val blocks = if (hole == null) {
            listOf(Block(0, 0, w, h), Block(0, 0, 0, 0), Block(0, 0, 0, 0), Block(0, 0, 0, 0))
        } else {
            listOf(
                Block(0, 0, w, top),                       // above
                Block(0, bottom, w, h - bottom),           // below
                Block(0, top, left, bottom - top),         // left
                Block(right, top, w - right, bottom - top), // right
            )
        }
        val blockers = measurables.filter { it.layoutId == BLOCKER }.mapIndexed { i, m ->
            m.measure(Constraints.fixed(max(0, blocks[i].width), max(0, blocks[i].height)))
        }
        val cardWidth = min(w - 2 * marginPx, maxCardWidth.roundToPx()).coerceAtLeast(0)
        val card = measurables.first { it.layoutId == CARD }
            .measure(Constraints(minWidth = cardWidth, maxWidth = cardWidth, maxHeight = h))

        val lowestY = max(marginPx, h - card.height - marginPx)
        val cardY = when {
            hole == null -> (h - card.height) / 2
            (top + bottom) / 2 < h / 2 -> (bottom + gapPx).coerceAtMost(lowestY)
            else -> (top - gapPx - card.height).coerceAtLeast(marginPx)
        }
        layout(w, h) {
            blockers.forEachIndexed { i, p -> p.place(blocks[i].x, blocks[i].y) }
            card.place((w - card.width) / 2, cardY)
        }
    }
}

private data class Block(val x: Int, val y: Int, val width: Int, val height: Int)

/** Eats every touch that lands on it, so nothing underneath reacts. */
private fun Modifier.swallowTouches(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent().changes.forEach { it.consume() }
        }
    }
}

/**
 * The white card with "Step 1 of 3", the dots, a title, a short text and buttons.
 * Used by the spotlight (steps 1-2) and on its own on the Results screen (step 3).
 */
@Composable
fun GuideCard(
    step: GuideStep,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    buttons: @Composable () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shadowElevation = 8.dp,
        // A soft green edge, so the card stands out from the dish cards (especially in dark mode).
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = modifier,
    ) {
        // The words cross-fade when the step changes (the card itself stays).
        val fadeInSpec = Motion.fadeThrough<Float>()
        val fadeOutSpec = Motion.fadeQuick<Float>()
        AnimatedContent(
            targetState = Triple(step, title, body),
            transitionSpec = { fadeIn(fadeInSpec) togetherWith fadeOut(fadeOutSpec) },
            label = "guide card",
        ) { (shownStep, shownTitle, shownBody) ->
            Column(Modifier.fillMaxWidth().padding(Spacing.l)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    GuideStep.entries.forEach { dot ->
                        val on = dot.number <= shownStep.number
                        Box(
                            Modifier
                                .size(width = if (dot == shownStep) 18.dp else 8.dp, height = 8.dp)
                                .background(
                                    if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    CircleShape,
                                ),
                        )
                    }
                    Spacer(Modifier.width(Spacing.xs))
                }
                Text(
                    stringResource(R.string.guide_step, shownStep.number, GuideStep.COUNT),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.s),
                )
                Text(
                    shownTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = IngredientoTheme.colors.title,
                    // liveRegion: TalkBack reads the new title out loud when the step changes.
                    modifier = Modifier
                        .padding(top = Spacing.xs)
                        .semantics {
                            heading()
                            liveRegion = LiveRegionMode.Polite
                        },
                )
                Text(
                    shownBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = Spacing.s),
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = Spacing.s),
                    horizontalArrangement = Arrangement.End,
                ) { buttons() }
            }
        }
    }
}

/** Step 3, on the Results screen: just the card (no dark layer), with "Got it". */
@Composable
fun GuideResultsCard(onDone: () -> Unit, modifier: Modifier = Modifier) {
    GuideCard(
        step = GuideStep.OPEN,
        title = stringResource(R.string.guide_open_title),
        body = stringResource(R.string.guide_open_body),
        modifier = modifier,
    ) {
        Button(onClick = onDone) { Text(stringResource(R.string.guide_done)) }
    }
}

/** The dark see-through layer: black at 62%, the same in light and dark theme. */
private val SCRIM = Color.Black.copy(alpha = 0.62f)
private const val BLOCKER = "blocker"
private const val CARD = "card"
