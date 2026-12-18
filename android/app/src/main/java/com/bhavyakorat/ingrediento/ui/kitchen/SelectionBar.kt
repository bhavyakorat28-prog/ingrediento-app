package com.bhavyakorat.ingrediento.ui.kitchen

/*
 * SelectionBar: the floating card at the bottom of the Kitchen screen.
 *
 *   [🥔🍆🧅]  3 selected                 Clear
 *            2 ready to cook · 5 almost
 *   [            Find dishes  →            ]
 *
 * - Slides up (springGentle) when you pick your first ingredient, slides away when empty.
 *   (The slide itself is in KitchenScreen, with AnimatedVisibility.)
 * - The numbers "roll" when they change (AnimatedContent).
 * - The dish counts come from RecipeMatcher, live, as you tap.
 * Two rows instead of one so nothing gets cut off on small phones or with big fonts.
 * With big text the dish counts are left out, so the bar leaves room for the tiles.
 * While the keyboard is open (searching) it turns SLIM: just the circles + Find dishes,
 * so on a small phone it never covers the search box (BUG-001). KitchenScreen decides when.
 */

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.bhavyakorat.ingrediento.R
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.ui.components.decorative
import com.bhavyakorat.ingrediento.ui.components.isLargeText
import com.bhavyakorat.ingrediento.ui.theme.Motion
import com.bhavyakorat.ingrediento.ui.theme.PillShape
import com.bhavyakorat.ingrediento.ui.theme.Spacing

/** How many little ingredient circles to show before "+2". */
private const val MAX_AVATARS = 3

@Composable
fun SelectionBar(
    selected: List<Ingredient>,
    readyCount: Int,
    almostCount: Int,
    onClear: () -> Unit,
    onFindDishes: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    // The card's size change (big <-> slim) is a calm spring; the two layouts cross-fade.
    val fade = Motion.fadeQuick<Float>()
    val resize = Motion.gentle<IntSize>()
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = colors.surfaceContainerLowest,
        shadowElevation = 8.dp, // the one soft shadow in the app: this card floats
    ) {
        AnimatedContent(
            targetState = compact,
            transitionSpec = { fadeIn(fade) togetherWith fadeOut(fade) using SizeTransform { _, _ -> resize } },
            label = "selectionBarSize",
        ) { slim ->
            if (slim) {
                // SLIM version, while the keyboard is open (you're searching):
                //   [🥔🍆🧅]                 [ Find dishes → ]
                // One row only, so on a small phone it never covers the search box.
                Row(
                    modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatars(selected)
                    Spacer(Modifier.weight(1f).widthIn(min = Spacing.m))
                    FindDishesButton(onFindDishes)
                }
            } else {
                Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatars(selected)
                        Column(Modifier.weight(1f).padding(start = Spacing.m)) {
                            RollingText(
                                value = selected.size,
                                text = pluralStringResource(R.plurals.kitchen_selected_count, selected.size, selected.size),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                            )
                            if (!isLargeText()) {
                                RollingText(
                                    value = readyCount * 1000 + almostCount,
                                    text = stringResource(R.string.kitchen_match_preview, readyCount, almostCount),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }
                        TextButton(onClick = onClear) { Text(stringResource(R.string.kitchen_clear)) }
                    }
                    FindDishesButton(onFindDishes, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/** The green "Find dishes →" pill: full width in the big bar, just wide enough in the slim one. */
@Composable
private fun FindDishesButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        shape = PillShape,
        modifier = modifier.heightIn(min = 52.dp),
    ) {
        Text(stringResource(R.string.kitchen_find_dishes), style = MaterialTheme.typography.labelLarge)
        Icon(
            Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            modifier = Modifier.padding(start = Spacing.s).size(18.dp),
        )
    }
}

/** Overlapping circles with the first few picked ingredients, plus "+N" for the rest. */
@Composable
private fun Avatars(selected: List<Ingredient>) {
    val shown = selected.takeLast(MAX_AVATARS) // newest picks, so you see what you just tapped
    val extra = selected.size - shown.size
    // Negative spacing = the circles overlap a little.
    Row(Modifier.decorative(), horizontalArrangement = Arrangement.spacedBy((-10).dp)) {
        shown.forEach { ingredient ->
            AvatarCircle {
                IngredientEmoji(ingredient, size = 18)
            }
        }
        if (extra > 0) {
            AvatarCircle {
                Text("+$extra", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
        }
    }
}

@Composable
private fun AvatarCircle(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(colors.secondaryContainer)
            .border(2.dp, colors.surfaceContainerLowest, CircleShape),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Text that slides up when the number grows and down when it shrinks. */
@Composable
private fun RollingText(
    value: Int,
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    color: androidx.compose.ui.graphics.Color,
) {
    val spec = Motion.snappy<androidx.compose.ui.unit.IntOffset>()
    val fade = Motion.fadeQuick<Float>()
    AnimatedContent(
        targetState = value to text,
        transitionSpec = {
            val up = targetState.first > initialState.first
            (slideInVertically(spec) { if (up) it else -it } + fadeIn(fade)) togetherWith
                (slideOutVertically(spec) { if (up) -it else it } + fadeOut(fade))
        },
        label = "rolling",
    ) { (_, shownText) ->
        Text(shownText, style = style, color = color)
    }
}
