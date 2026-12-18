package com.bhavyakorat.ingrediento.ui.detail

/*
 * RecipeDetailScreen: the recipe page. Opens when you tap a dish card.
 *
 * Layout, top to bottom:
 *   ←                       ✏️  ♡     top bar (the dish name fades in once you scroll)
 *   [   big emoji picture   ]
 *   Aloo Baingan                      serif title + short description
 *   Also called: Alu Baingan
 *   ▣ Veg · ⏱ 35 min · 🍽 Serves 3 · 🥣 Main dish · 📍 North India
 *   Ingredients
 *     "You have everything…" or "You still need: Onion"
 *     ✓ 🥔 Potato   2 medium, cubed
 *     ○ 🧅 Onion    1 large, chopped
 *       🍅 Tomato   1, chopped            optional
 *     Masala & basics                     (salt, oil, haldi… under their own small heading)
 *     ✓ 🧂 Salt     to taste
 *     Contains: milk, nuts (optional)
 *   Steps
 *     (1) Heat oil…
 *   Amounts from: …                     (only when the recipe names a source)
 *
 * Opening animation: the dish card's small picture grows into the big picture here
 * (shared-element transition, see ui/components/SharedRecipePicture.kt).
 * ♡ saves the recipe (it will appear in the Saved tab). The heart pops when you save.
 * ✏️ opens the recipe in the Studio editor (every recipe can be edited; see Vault/02 Decisions).
 *    For a recipe that came with the app it first asks "Edit this recipe?" (Bhavya's wish):
 *    Edit → editor, Cancel → stay on the page. Your own recipes open straight away.
 * This file only DRAWS; RecipeDetailViewModel decides what to show.
 */

import android.content.res.Configuration
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bhavyakorat.ingrediento.R
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.Recipe
import com.bhavyakorat.ingrediento.domain.model.RecipeIngredient
import com.bhavyakorat.ingrediento.domain.model.isMasalaOrBasic
import com.bhavyakorat.ingrediento.ui.components.InfoCard
import com.bhavyakorat.ingrediento.ui.components.containsLabel
import com.bhavyakorat.ingrediento.ui.components.mealLabel
import com.bhavyakorat.ingrediento.ui.components.recipePictureTransition
import com.bhavyakorat.ingrediento.ui.components.regionLabel
import com.bhavyakorat.ingrediento.ui.kitchen.IngredientEmoji
import com.bhavyakorat.ingrediento.ui.results.CollageShape
import com.bhavyakorat.ingrediento.ui.results.EmojiCollage
import com.bhavyakorat.ingrediento.ui.results.VegMark
import com.bhavyakorat.ingrediento.ui.theme.IngredientoTheme
import com.bhavyakorat.ingrediento.ui.theme.Motion
import com.bhavyakorat.ingrediento.ui.theme.PillShape
import com.bhavyakorat.ingrediento.ui.theme.Spacing

/** Entry point used by navigation. */
@Composable
fun RecipeDetailScreen(
    viewModel: RecipeDetailViewModel,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    RecipeDetailContent(state, onBack, onEdit, viewModel::toggleFavorite, modifier)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecipeDetailContent(
    state: RecipeDetailUiState,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    // The small title appears once the big one has scrolled away (item 0 = picture, 1 = title).
    val showSmallTitle by remember { derivedStateOf { listState.firstVisibleItemIndex >= 2 } }
    val detail = (state as? RecipeDetailUiState.Ready)?.detail
    var askEdit by rememberSaveable { mutableStateOf(false) }

    Column(modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                if (detail != null && showSmallTitle) {
                    Text(
                        detail.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.detail_back))
                }
            },
            actions = {
                if (detail != null) {
                    IconButton(onClick = { if (detail.isBuiltIn) askEdit = true else onEdit() }) {
                        Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.editor_title_edit))
                    }
                    FavoriteButton(detail.isFavorite, onToggleFavorite)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        )

        when (state) {
            RecipeDetailUiState.Loading -> Unit // loads in a blink from the local database
            RecipeDetailUiState.NotFound -> InfoCard(
                emoji = "🔍",
                title = stringResource(R.string.detail_not_found_title),
                message = stringResource(R.string.detail_not_found_message),
                modifier = Modifier.padding(Spacing.screen),
            )
            is RecipeDetailUiState.Ready -> DetailList(state.detail, listState)
        }
    }

    // "Edit this recipe?" for a recipe that came with the app.
    if (askEdit) {
        AlertDialog(
            onDismissRequest = { askEdit = false },
            title = { Text(stringResource(R.string.detail_edit_confirm_title)) },
            text = { Text(stringResource(R.string.detail_edit_confirm_message)) },
            confirmButton = {
                TextButton(onClick = { askEdit = false; onEdit() }) { Text(stringResource(R.string.detail_edit_confirm_yes)) }
            },
            dismissButton = {
                TextButton(onClick = { askEdit = false }) { Text(stringResource(R.string.detail_edit_confirm_no)) }
            },
        )
    }
}

@Composable
private fun DetailList(detail: RecipeDetail, listState: LazyListState) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Spacing.screen, end = Spacing.screen, bottom = Spacing.xxxl),
    ) {
        // 0: the big picture
        item(key = "hero") {
            // A wide tinted panel with the emojis grouped in a square in the middle
            // (spread over the full width they looked lost in the corners).
            // recipePictureTransition: the card's small square picture grows into the square
            // in the middle; the wide panel around it simply fades in with the page.
            val tint = detail.collage.firstOrNull()?.let { IngredientoTheme.colors.categoryTint(it.category) }
                ?: IngredientoTheme.colors.defaultTint
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .background(tint, MaterialTheme.shapes.large),
                contentAlignment = Alignment.Center,
            ) {
                EmojiCollage(
                    items = detail.collage,
                    emojiSize = 52,
                    modifier = Modifier.recipePictureTransition(detail.id, CollageShape).size(184.dp),
                )
            }
        }
        // 1: name, description, meta
        item(key = "title") {
            Column(Modifier.padding(top = Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                Text(
                    text = detail.name,
                    style = MaterialTheme.typography.displaySmall,
                    color = IngredientoTheme.colors.title,
                    modifier = Modifier.semantics { heading() },
                )
                if (!detail.description.isNullOrBlank()) {
                    Text(
                        text = detail.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (detail.aliases.isNotEmpty()) {
                    MutedNote(stringResource(R.string.detail_also_called, detail.aliases.joinToString(", ")))
                }
                MetaPills(detail)
            }
        }

        // Ingredients
        item(key = "ingredients-header") {
            SectionTitle(stringResource(R.string.detail_ingredients))
            if (detail.checking) HaveSummary(detail.missing)
        }
        // Main ingredients first, then "Masala & basics" (salt, oil, haldi…) under a small heading.
        val (masala, main) = detail.ingredients.partition { it.ingredient.isMasalaOrBasic }
        itemsIndexed(main, key = { i, row -> "ing-$i-${row.ingredient.id}" }) { _, row ->
            IngredientLine(row)
        }
        if (masala.isNotEmpty()) {
            item(key = "masala-header") {
                Text(
                    text = stringResource(R.string.section_masala_basics),
                    style = MaterialTheme.typography.titleMedium,
                    color = IngredientoTheme.colors.title,
                    modifier = Modifier
                        .padding(top = Spacing.l, bottom = Spacing.xs)
                        .semantics { heading() },
                )
            }
            itemsIndexed(masala, key = { i, row -> "masala-$i-${row.ingredient.id}" }) { _, row ->
                IngredientLine(row)
            }
        }

        if (detail.contains.isNotEmpty()) {
            item(key = "contains") {
                val words = detail.contains.map {
                    val word = containsLabel(it.what)
                    if (it.optional) stringResource(R.string.detail_contains_optional, word) else word
                }
                MutedNote(stringResource(R.string.detail_contains, words.joinToString(", ")), Modifier.padding(top = Spacing.m))
            }
        }

        // Steps
        item(key = "steps-header") { SectionTitle(stringResource(R.string.detail_steps)) }
        itemsIndexed(detail.steps, key = { i, _ -> "step-$i" }) { i, step ->
            StepLine(number = i + 1, text = step)
        }
        detail.source?.let {
            item(key = "source") {
                MutedNote(stringResource(R.string.detail_source, it), Modifier.padding(top = Spacing.l))
            }
        }
    }
}

/** ▣ Veg · ⏱ 35 min · 🍽 Serves 3 as soft pills that wrap on small phones.
 *  (There is no "Not checked yet" pill any more: Bhavya, 2026-12-17. `verified` stays hidden in the data.) */
@Composable
private fun MetaPills(detail: RecipeDetail) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Pill {
            VegMark(detail.isVeg)
            Text(stringResource(if (detail.isVeg) R.string.results_veg else R.string.results_non_veg))
        }
        detail.cookTimeMinutes?.let { Pill { EmojiText("⏱", stringResource(R.string.results_minutes, it)) } }
        detail.servings?.let { Pill { EmojiText("🍽", stringResource(R.string.results_serves, it)) } }
        if (detail.meals.isNotEmpty()) Pill { EmojiText("🥣", detail.meals.map { mealLabel(it) }.joinToString(" · ")) }
        if (detail.regions.isNotEmpty()) Pill { EmojiText("📍", detail.regions.map { regionLabel(it) }.joinToString(" · ")) }
    }
}

/** A small grey line of extra information. */
@Composable
private fun MutedNote(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** "⏱ 35 min" on screen, but TalkBack reads only "35 min" (not "stopwatch"). */
@Composable
private fun EmojiText(emoji: String, text: String) {
    Text("$emoji $text", Modifier.semantics { contentDescription = text })
}

/** One soft rounded label (▣ Veg, ⏱ 35 min…). */
@Composable
private fun Pill(body: @Composable () -> Unit) {
    Surface(
        shape = PillShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            Modifier.padding(horizontal = Spacing.m, vertical = Spacing.s),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs + 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(
                LocalTextStyle provides MaterialTheme.typography.labelLarge,
            ) { body() }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineMedium,
        color = IngredientoTheme.colors.title,
        modifier = Modifier
            .padding(top = Spacing.xxl, bottom = Spacing.m)
            .semantics { heading() },
    )
}

/** Sage "you have everything" or terracotta "you still need: …" box above the list. */
@Composable
private fun HaveSummary(missing: List<Ingredient>) {
    val colors = MaterialTheme.colorScheme
    val ready = missing.isEmpty()
    Text(
        text = if (ready) stringResource(R.string.detail_have_everything)
        else stringResource(R.string.detail_still_need, missing.joinToString(", ") { it.name }),
        style = MaterialTheme.typography.bodyMedium,
        color = if (ready) colors.onSecondaryContainer else colors.onTertiaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = Spacing.s)
            .background(if (ready) colors.secondaryContainer else colors.tertiaryContainer, MaterialTheme.shapes.small)
            .padding(horizontal = Spacing.l, vertical = Spacing.m),
    )
}

/** ✓/○ · emoji · name + quantity · "optional". Read by TalkBack as one sentence. */
@Composable
private fun IngredientLine(row: IngredientRow) {
    val colors = MaterialTheme.colorScheme
    val statusWord = when {
        row.have == true -> stringResource(R.string.detail_have)
        row.have == false && !row.isOptional -> stringResource(R.string.detail_missing)
        else -> null
    }
    val optionalWord = stringResource(R.string.detail_optional)
    val spoken = listOfNotNull(
        row.ingredient.name,
        row.quantity.ifBlank { null },
        optionalWord.takeIf { row.isOptional },
        statusWord,
    ).joinToString(", ")

    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.s)
            .clearAndSetSemantics { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusMark(row)
        Box(Modifier.width(44.dp), contentAlignment = Alignment.Center) {
            IngredientEmoji(row.ingredient, size = 22)
        }
        Column(Modifier.weight(1f).padding(start = Spacing.s)) {
            Text(row.ingredient.name, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
            if (row.quantity.isNotBlank()) {
                Text(row.quantity, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
        if (row.isOptional) {
            Text(
                optionalWord,
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(start = Spacing.s),
            )
        }
    }
}

/** ✓ in a sage circle (have), ○ terracotta ring (missing), nothing when not checking / optional. */
@Composable
private fun StatusMark(row: IngredientRow) {
    val box = Modifier.padding(end = Spacing.s).size(24.dp)
    when {
        row.have == true -> Box(
            box.background(IngredientoTheme.colors.ready, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.surface, modifier = Modifier.size(16.dp))
        }
        row.have == false && !row.isOptional -> Box(
            box.padding(3.dp).border(2.dp, IngredientoTheme.colors.missing, CircleShape),
        )
        row.have == null -> Unit // not checking: no column at all, the list starts at the emoji
        else -> Box(box) // optional, not had: keep the column lined up
    }
}

/** A big numbered circle and the step text. TalkBack reads "Step 1. Heat oil…" in one go. */
@Composable
private fun StepLine(number: Int, text: String) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(R.string.detail_step_number, number)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.m)
            .clearAndSetSemantics { contentDescription = "$label. $text" },
    ) {
        Box(
            Modifier
                .size(36.dp)
                .background(colors.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(number.toString(), style = MaterialTheme.typography.titleMedium, color = colors.onPrimary)
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurface,
            modifier = Modifier.weight(1f).padding(start = Spacing.l, top = 6.dp),
        )
    }
}

/** ♡ / ♥ with a little "pop" when you save. */
@Composable
private fun FavoriteButton(isFavorite: Boolean, onToggle: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val scale = remember { Animatable(1f) }
    val spec: FiniteAnimationSpec<Float> = Motion.snappy()
    // remember the first value so opening an already-saved recipe doesn't pop.
    var previous by remember { mutableStateOf(isFavorite) }
    LaunchedEffect(isFavorite) {
        if (isFavorite && !previous) {
            scale.animateTo(1.3f, spec)
            scale.animateTo(1f, spec)
        }
        previous = isFavorite
    }
    IconButton(onClick = {
        haptics.performHapticFeedback(if (isFavorite) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
        onToggle()
    }) {
        Icon(
            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = stringResource(if (isFavorite) R.string.detail_unsave else R.string.detail_save),
            tint = if (isFavorite) IngredientoTheme.colors.missing else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            },
        )
    }
}

// ── Preview ───────────────────────────────────────────────────────────────────────

@Preview(name = "Detail · light", showBackground = true, heightDp = 1100)
@Preview(name = "Detail · dark", showBackground = true, heightDp = 1100, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DetailPreview() {
    val ingredients = listOf(
        Ingredient("potato", "Potato", "Vegetables", "🥔"),
        Ingredient("brinjal", "Brinjal", "Vegetables", "🍆"),
        Ingredient("onion", "Onion", "Vegetables", "🧅"),
        Ingredient("tomato", "Tomato", "Vegetables", "🍅"),
        Ingredient("salt", "Salt", "Spices & Masala", "🧂", isStaple = true),
    )
    val recipe = Recipe(
        id = "aloo-baingan", name = "Aloo Baingan",
        description = "Everyday dry sabzi of potato and brinjal cooked with onion and simple masala.",
        cookTimeMinutes = 35, servings = 3,
        ingredients = listOf(
            RecipeIngredient("potato", "2 medium, cubed"),
            RecipeIngredient("brinjal", "2 medium, cubed"),
            RecipeIngredient("onion", "1 large, chopped"),
            RecipeIngredient("tomato", "1, chopped", isOptional = true),
            RecipeIngredient("salt", "to taste"),
        ),
        steps = listOf("Heat oil in a kadai and add cumin seeds.", "Add onion and cook till soft.", "Add potato and brinjal, cover and cook till tender."),
    )
    IngredientoTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            RecipeDetailContent(
                state = RecipeDetailUiState.Ready(buildDetail(recipe, ingredients, listOf("potato", "brinjal"), true)),
                onBack = {}, onEdit = {}, onToggleFavorite = {},
            )
        }
    }
}
