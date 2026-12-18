package com.bhavyakorat.ingrediento.ui.kitchen

/*
 * IngredientTile: one tappable square in the Kitchen grid (picture + name).
 *
 * What happens when you touch it:
 *  - While your finger is down it shrinks to 96% (Motion.PRESSED_SCALE) and springs back.
 *  - When selected: the background turns sage, a forest-green border appears, and a
 *    terracotta check badge "pops" in (springy scale 0 -> 1 with a little overshoot).
 *    Selection is shown by border + check, not only colour, so colour-blind users see it too.
 *  - The phone gives a tiny haptic "tick" (done in KitchenScreen).
 *  - TalkBack reads "Potato, checkbox, checked".
 */

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.ui.components.IngredientIcon
import com.bhavyakorat.ingrediento.ui.components.decorative
import com.bhavyakorat.ingrediento.ui.components.maxLinesFor
import com.bhavyakorat.ingrediento.ui.components.rememberIngredientIcon
import com.bhavyakorat.ingrediento.ui.theme.IngredientoTheme
import com.bhavyakorat.ingrediento.ui.theme.Motion
import com.bhavyakorat.ingrediento.ui.theme.Spacing

@Composable
fun IngredientTile(
    ingredient: Ingredient,
    selected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    // Every value below animates smoothly to its new target when `selected`/`pressed` change.
    val scale by animateFloatAsState(if (pressed) Motion.PRESSED_SCALE else 1f, Motion.snappy(), label = "press")
    val background by animateColorAsState(
        if (selected) colors.secondaryContainer else IngredientoTheme.colors.categoryTint(ingredient.category),
        Motion.fadeQuick(),
        label = "fill",
    )
    val borderWidth by animateDpAsState(if (selected) 2.dp else 0.dp, Motion.snappy(), label = "border")
    val badgeScale by animateFloatAsState(if (selected) 1f else 0f, Motion.snappy(), label = "badge")

    Box(
        modifier
            // graphicsLayer { } reads `scale` while drawing only: no recomposition per frame.
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(background)
            .border(borderWidth, colors.primary, shape)
            .toggleable(
                value = selected,
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Checkbox,
                onValueChange = { onToggle() },
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 112.dp)
                .padding(vertical = Spacing.m, horizontal = Spacing.s),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            Box(Modifier.fillMaxWidth().aspectRatio(1.7f), contentAlignment = Alignment.Center) {
                IngredientEmoji(ingredient, size = 41)
            }
            Text(
                // "​" = an invisible "you may break here" mark after each hyphen, so
                // "Ginger-Garlic Paste" wraps as "Ginger-/Garlic Paste", not "Ginger-Garli/c Paste".
                text = ingredient.name.replace("-", "-​"),
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) colors.onSecondaryContainer else colors.onSurface,
                textAlign = TextAlign.Center,
                maxLines = maxLinesFor(2),
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Check badge in the top-right corner. Scale 0 = invisible.
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(Spacing.s)
                .graphicsLayer {
                    scaleX = badgeScale
                    scaleY = badgeScale
                }
                .size(24.dp)
                .clip(CircleShape)
                .background(IngredientoTheme.colors.accent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null, // TalkBack already says "checked"
                tint = IngredientoTheme.colors.onAccent,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/**
 * The ingredient's picture, used everywhere in the app:
 *  1. our own icon, when there is one (all built-in ingredients, see IngredientIcons.kt),
 *  2. otherwise its emoji (ingredients you made yourself),
 *  3. otherwise its first letter in the serif font on a soft circle, so every tile looks finished.
 * decorative(): the name is always written next to it, so TalkBack skips the picture.
 */
@Composable
fun IngredientEmoji(ingredient: Ingredient, size: Int, modifier: Modifier = Modifier) {
    val icon = rememberIngredientIcon(ingredient.id)
    if (icon != null) {
        IngredientIcon(icon, modifier.size((size * 1.3f).dp))
        return
    }
    val emoji = ingredient.emoji
    if (!emoji.isNullOrBlank()) {
        // An emoji is a picture, not text: it grows only a little (15%) with the phone's font size.
        // Otherwise the 3 emojis of a dish picture pile up on each other at 200%.
        val density = LocalDensity.current
        val growth = density.fontScale.coerceAtMost(1.15f)
        // The invisible line around the emoji (line height) must stay just as small.
        val normalLine = LocalTextStyle.current.lineHeight.takeIf { it.isSp } ?: 24.sp
        val (fontSize, lineHeight) = with(density) {
            (size * growth).dp.toSp() to (normalLine.value * growth).dp.toSp()
        }
        Text(text = emoji, fontSize = fontSize, lineHeight = lineHeight, modifier = modifier.decorative())
    } else {
        Box(
            modifier
                .decorative()
                .size((size * 1.35f).dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.7f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = ingredient.name.take(1).uppercase(),
                style = MaterialTheme.typography.headlineMedium,
                fontSize = (size * 0.7f).sp,
                color = IngredientoTheme.colors.title,
            )
        }
    }
}
