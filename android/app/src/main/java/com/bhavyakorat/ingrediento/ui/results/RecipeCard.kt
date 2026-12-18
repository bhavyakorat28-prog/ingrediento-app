package com.bhavyakorat.ingrediento.ui.results

/*
 * RecipeCard: one dish on the Results screen and on the Saved tab.
 *
 *   ┌──────────┐  Aloo Baingan
 *   │ 🥔    🍆 │  ▣ Veg · 35 min · Serves 3
 *   │    🧅    │  Uses Potato, Brinjal, Onion
 *   └──────────┘  [+ Tomato]          ← only on "Almost there" cards
 *
 * - The left square is an "emoji collage" of the dish's main ingredients on a soft
 *   tinted panel (a real photo can replace it later).
 * - Time and servings only show when the recipe has them (we never invent them).
 * - The veg mark is the familiar Indian one: green square + dot = veg, red = non-veg.
 *   It always has the word "Veg"/"Non-veg" next to it, so it's not colour-only.
 * - Tap: the picture grows into the recipe page's big picture (shared-element transition).
 * - Press: the card shrinks to 96% and springs back, like the Kitchen tiles.
 */

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bhavyakorat.ingrediento.R
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.ui.components.recipePictureTransition
import com.bhavyakorat.ingrediento.ui.kitchen.IngredientEmoji
import com.bhavyakorat.ingrediento.ui.components.maxLinesFor
import com.bhavyakorat.ingrediento.ui.theme.IngredientoTheme
import com.bhavyakorat.ingrediento.ui.theme.Motion
import com.bhavyakorat.ingrediento.ui.theme.NonVegRed
import com.bhavyakorat.ingrediento.ui.theme.PillShape
import com.bhavyakorat.ingrediento.ui.theme.Spacing
import com.bhavyakorat.ingrediento.ui.theme.VegGreen

@Composable
fun RecipeCard(
    card: DishCard,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) Motion.PRESSED_SCALE else 1f, Motion.snappy(), label = "press")

    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
    ) {
        Row(
            Modifier.padding(Spacing.m),
            horizontalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            // The picture flies into the recipe page when you tap (see SharedRecipePicture.kt).
            EmojiCollage(
                card.collage,
                Modifier.recipePictureTransition(card.recipeId, CollageShape).size(96.dp),
            )
            Column(
                Modifier.weight(1f).padding(vertical = Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Text(
                    text = card.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = maxLinesFor(2),
                    overflow = TextOverflow.Ellipsis,
                )
                MetaRow(card)
                if (card.usedNames.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.results_uses, card.usedNames.joinToString(", ")),
                        style = MaterialTheme.typography.bodySmall,
                        color = IngredientoTheme.colors.ready,
                        maxLines = maxLinesFor(2),
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (card.missing.isNotEmpty()) {
                    FlowRow(
                        Modifier.padding(top = Spacing.xs),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                    ) {
                        card.missing.forEach { MissingChip(it) }
                    }
                }
            }
        }
    }
}

/** Rounded corners of the small emoji picture on a card. */
val CollageShape = RoundedCornerShape(18.dp)

/**
 * Up to 3 emojis on a tinted square. 1 emoji = big in the middle;
 * 2 = top-left + bottom-right; 3 = two on top, one below.
 * Also used (bigger) as the picture at the top of the Recipe Detail page.
 * @param emojiSize emoji size in sp when there are 2-3 emojis (a single one is drawn bigger).
 */
@Composable
fun EmojiCollage(
    items: List<Ingredient>,
    modifier: Modifier = Modifier,
    emojiSize: Int = 28,
) {
    val tint = items.firstOrNull()?.let { IngredientoTheme.colors.categoryTint(it.category) }
        ?: IngredientoTheme.colors.defaultTint
    val spots: List<Alignment> = when (items.size) {
        1 -> listOf(Alignment.Center)
        2 -> listOf(Alignment.TopStart, Alignment.BottomEnd)
        else -> listOf(Alignment.TopStart, Alignment.TopEnd, Alignment.BottomCenter)
    }
    Box(
        modifier
            .background(tint, CollageShape)
            .padding(Spacing.s),
    ) {
        items.zip(spots).forEach { (ingredient, spot) ->
            IngredientEmoji(
                ingredient = ingredient,
                size = if (items.size == 1) emojiSize * 3 / 2 else emojiSize,
                modifier = Modifier.align(spot),
            )
        }
    }
}

/** "▣ Veg · 35 min · Serves 3". Time and servings are left out when unknown. */
@Composable
private fun MetaRow(card: DishCard) {
    val parts = buildList {
        add(stringResource(if (card.isVeg) R.string.results_veg else R.string.results_non_veg))
        card.cookTimeMinutes?.let { add(stringResource(R.string.results_minutes, it)) }
        card.servings?.let { add(stringResource(R.string.results_serves, it)) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        VegMark(card.isVeg)
        Text(
            text = parts.joinToString(" · "),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = Spacing.s),
        )
    }
}

/** The Indian food mark: a square outline with a dot inside. */
@Composable
fun VegMark(isVeg: Boolean, modifier: Modifier = Modifier) {
    val color: Color = if (isVeg) VegGreen else NonVegRed
    Box(
        modifier
            .size(14.dp)
            .border(1.5.dp, color, RoundedCornerShape(3.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(6.dp).background(color, CircleShape))
    }
}

/** Terracotta-tinted "+ Tomato" chip: something you still need to buy. */
@Composable
private fun MissingChip(ingredient: Ingredient) {
    Text(
        text = stringResource(R.string.results_missing_chip, ingredient.name),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = Modifier
            .background(MaterialTheme.colorScheme.tertiaryContainer, PillShape)
            .padding(horizontal = Spacing.m, vertical = Spacing.xs),
    )
}
