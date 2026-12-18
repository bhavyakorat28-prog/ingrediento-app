package com.bhavyakorat.ingrediento.ui.results

/*
 * ResultsScreen: "Dishes for you". Opens when you tap "Find dishes" in Kitchen.
 *
 * Layout, top to bottom:
 *   ← Dishes for you        big serif title that collapses into a small bar as you scroll
 *   [🥔 Potato ✕] [🍆 …]    your picks as chips. ✕ removes one, and the list updates live
 *   (Veg) (Snack) (Region ▾) filter chips, only when there are many dishes (ResultsFilterRow.kt)
 *   Ready to cook · 2       sage section: dishes you can make right now
 *   Almost there · 5        terracotta section: missing 1–2 things ("+ Tomato")
 *
 * Empty states:
 *   - you removed every chip   -> "Pick a few ingredients" + Back to kitchen
 *   - no dish fits at all      -> "No dishes yet" + ingredient suggestions you can tap to add
 *
 * Motion: on the first open, cards slide up one after another (30 ms apart, max 8).
 * After that, cards just move smoothly when the list changes (animateItem).
 * With the phone's "Remove animations" setting on, everything appears instantly.
 *
 * Quick guide step 3 (first start only): a card at the bottom explains Ready / Almost there.
 * "Got it" or opening any dish ends the guide (ui/guide/QuickGuide.kt).
 *
 * This file only DRAWS. The data comes from KitchenViewModel.resultsState.
 */

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bhavyakorat.ingrediento.R
import com.bhavyakorat.ingrediento.domain.Suggestion
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.ui.components.InfoCard
import com.bhavyakorat.ingrediento.ui.guide.GuideResultsCard
import com.bhavyakorat.ingrediento.ui.kitchen.DataStatus
import com.bhavyakorat.ingrediento.ui.kitchen.IngredientEmoji
import com.bhavyakorat.ingrediento.ui.kitchen.KitchenViewModel
import com.bhavyakorat.ingrediento.ui.theme.IngredientoTheme
import com.bhavyakorat.ingrediento.ui.theme.LocalReduceMotion
import com.bhavyakorat.ingrediento.ui.theme.Motion
import com.bhavyakorat.ingrediento.ui.theme.PillShape
import com.bhavyakorat.ingrediento.ui.theme.Spacing
import kotlinx.coroutines.delay

/** Entry point used by navigation. Gets the SHARED Kitchen ViewModel (see AppNavHost). */
@Composable
fun ResultsScreen(
    viewModel: KitchenViewModel,
    onBack: () -> Unit,
    onOpenRecipe: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.resultsState.collectAsStateWithLifecycle()
    val showGuide by viewModel.showGuide.collectAsStateWithLifecycle()
    Box(modifier.fillMaxSize()) {
        ResultsContent(
            state = state,
            onBack = onBack,
            onRemove = viewModel::toggleIngredient,
            onAdd = viewModel::addIngredient,
            onOpenRecipe = { recipeId ->
                // Opening a dish IS the last step of the guide: done.
                if (showGuide) viewModel.finishGuide()
                onOpenRecipe(recipeId)
            },
            filterActions = FilterActions(
                onDiet = viewModel::toggleDiet,
                onMeal = viewModel::selectMeal,
                onRegion = viewModel::selectRegion,
                onClear = viewModel::clearFilters,
            ),
        )
        // Guide step 3: slides up from the bottom once the dishes are there.
        AnimatedVisibility(
            visible = showGuide && state.status is DataStatus.Ready,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(Motion.gentle()) { it } + fadeIn(Motion.fadeQuick()),
            exit = slideOutVertically(Motion.gentle()) { it } + fadeOut(Motion.fadeQuick()),
        ) {
            GuideResultsCard(
                onDone = viewModel::finishGuide,
                modifier = Modifier
                    .padding(Spacing.m)
                    .widthIn(max = 480.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ResultsContent(
    state: ResultsUiState,
    onBack: () -> Unit,
    onRemove: (String) -> Unit,
    onAdd: (String) -> Unit,
    onOpenRecipe: (String) -> Unit,
    modifier: Modifier = Modifier,
    filterActions: FilterActions = FilterActions(),
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val haptics = LocalHapticFeedback.current

    // The slide-up entrance plays only the first time the screen opens
    // (rememberSaveable: not again after rotation, and not for every list change).
    var playEntrance by rememberSaveable { mutableStateOf(true) }
    val animateEntrance = playEntrance && !LocalReduceMotion.current
    val hasCards = state.ready.isNotEmpty() || state.almost.isNotEmpty()
    LaunchedEffect(hasCards) { if (hasCards) playEntrance = false }

    Column(modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection)) {
        LargeTopAppBar(
            title = {
                Text(
                    stringResource(R.string.results_title),
                    color = IngredientoTheme.colors.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.results_back))
                }
            },
            colors = TopAppBarDefaults.largeTopAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                scrolledContainerColor = MaterialTheme.colorScheme.background,
            ),
            scrollBehavior = scrollBehavior,
        )

        if (state.selected.isNotEmpty()) {
            SelectedChips(state.selected, onRemove = { id ->
                haptics.performHapticFeedback(HapticFeedbackType.ToggleOff)
                onRemove(id)
            })
        }

        state.filterOptions?.let { ResultsFilterRow(it, state.filter, filterActions) }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Spacing.screen,
                end = Spacing.screen,
                top = Spacing.m,
                bottom = Spacing.xxl,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            when {
                state.status is DataStatus.Error -> item(key = "error") {
                    InfoCard("⚠️", stringResource(R.string.data_error_title), state.status.message ?: stringResource(R.string.data_empty_book))
                }
                state.status is DataStatus.Loading -> item(key = "loading") {
                    InfoCard(
                        "📖",
                        stringResource(R.string.data_loading_title),
                        stringResource(R.string.data_loading_message),
                    )
                }
                state.showNoSelection -> item(key = "no-selection") { NoSelection(onBack) }
                state.showAllFilteredOut -> item(key = "filtered-out") { AllFilteredOut(filterActions.onClear) }
                state.showNoDishes -> item(key = "no-dishes") {
                    NoDishes(state.suggestions, onAdd = { id ->
                        haptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
                        onAdd(id)
                    })
                }
            }

            // Cards are numbered 0, 1, 2… across both sections, for the staggered entrance.
            section(
                key = "ready",
                title = { stringResource(R.string.results_ready_header, state.ready.size) },
                hint = { stringResource(R.string.results_ready_hint) },
                accent = { IngredientoTheme.colors.ready },
                cards = state.ready,
                firstIndex = 0,
                animateEntrance = animateEntrance,
                onOpenRecipe = onOpenRecipe,
            )
            section(
                key = "almost",
                title = { stringResource(R.string.results_almost_header, state.almost.size) },
                hint = { stringResource(R.string.results_almost_hint) },
                accent = { IngredientoTheme.colors.missing },
                cards = state.almost,
                firstIndex = state.ready.size + 1,
                animateEntrance = animateEntrance,
                onOpenRecipe = onOpenRecipe,
            )
        }
    }
}

/**
 * One section: a header ("Ready to cook · 2") and its cards. Nothing at all if empty.
 * key = recipe id, so when you remove a chip and a dish moves from Ready to Almost,
 * the card glides to its new place instead of blinking.
 */
private fun LazyListScope.section(
    key: String,
    title: @Composable () -> String,
    hint: @Composable () -> String,
    accent: @Composable () -> Color,
    cards: List<DishCard>,
    firstIndex: Int,
    animateEntrance: Boolean,
    onOpenRecipe: (String) -> Unit,
) {
    if (cards.isEmpty()) return
    item(key = "header-$key", contentType = "header") {
        StaggeredEntrance(firstIndex, animateEntrance, Modifier.animateItem(Motion.fadeQuick(), Motion.itemMove(), Motion.fadeQuick())) {
            SectionHeader(title(), hint(), accent())
        }
    }
    items(cards.size, key = { cards[it].recipeId }, contentType = { "card" }) { i ->
        val card = cards[i]
        StaggeredEntrance(firstIndex + 1 + i, animateEntrance, Modifier.animateItem(Motion.fadeQuick(), Motion.itemMove(), Motion.fadeQuick())) {
            RecipeCard(card, onClick = { onOpenRecipe(card.recipeId) })
        }
    }
}

/**
 * Plays the "slide up + fade in" entrance for the first few items, one after another.
 * Items further down (or when the entrance is off) are simply shown.
 * The animation runs in graphicsLayer, so it never re-measures the list: smooth.
 */
@Composable
private fun StaggeredEntrance(
    index: Int,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val animate = enabled && index < Motion.STAGGER_MAX_ITEMS
    // remember: decided once per item. Turning `enabled` off later never cuts an animation short.
    val progress = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (progress.value < 1f) {
            delay(index * Motion.STAGGER_DELAY_MS.toLong())
            progress.animateTo(1f, tween(Motion.STAGGER_ITEM_MS, easing = FastOutSlowInEasing))
        }
    }
    Box(
        modifier.graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * 24.dp.toPx()
        },
    ) { content() }
}

/** Your picks as removable chips, scrolling sideways. */
@Composable
private fun SelectedChips(selected: List<Ingredient>, onRemove: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    LazyRow(
        contentPadding = PaddingValues(horizontal = Spacing.screen),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        items(selected, key = { it.id }) { ingredient ->
            val removeLabel = stringResource(R.string.results_remove_ingredient, ingredient.name)
            InputChip(
                selected = true,
                onClick = { onRemove(ingredient.id) },
                label = { Text(ingredient.name) },
                avatar = { IngredientEmoji(ingredient, size = 16) },
                trailingIcon = {
                    Icon(Icons.Rounded.Close, contentDescription = removeLabel, modifier = Modifier.size(18.dp))
                },
                shape = PillShape,
                colors = InputChipDefaults.inputChipColors(
                    selectedContainerColor = colors.secondaryContainer,
                    selectedLabelColor = colors.onSecondaryContainer,
                    selectedTrailingIconColor = colors.onSecondaryContainer,
                ),
                border = null,
                modifier = Modifier.animateItem(Motion.fadeQuick(), Motion.itemMove(), Motion.fadeQuick()),
            )
        }
    }
}

/** "● Ready to cook · 2" + a short muted line under it. */
@Composable
private fun SectionHeader(title: String, hint: String, accent: Color) {
    Column(Modifier.fillMaxWidth().padding(top = Spacing.m)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).background(accent, CircleShape))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = accent,
                modifier = Modifier.padding(start = Spacing.s).semantics { heading() },
            )
        }
        Text(
            text = hint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 10.dp + Spacing.s),
        )
    }
}

/** Every chip was removed. */
@Composable
private fun NoSelection(onBack: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        InfoCard(
            emoji = "🧺",
            title = stringResource(R.string.results_no_selection_title),
            message = stringResource(R.string.results_no_selection_message),
        )
        OutlinedButton(onClick = onBack, shape = PillShape) {
            Text(stringResource(R.string.results_back))
        }
    }
}

/** There are dishes, but not with these filter chips. */
@Composable
private fun AllFilteredOut(onClear: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        InfoCard(
            emoji = "🔍",
            title = stringResource(R.string.results_filter_none_title),
            message = stringResource(R.string.results_filter_none_message),
        )
        OutlinedButton(onClick = onClear, shape = PillShape) {
            Text(stringResource(R.string.results_filter_clear))
        }
    }
}

/** Nothing fits: suggest ingredients to add (tap one = add it, the list updates). */
@Composable
private fun NoDishes(suggestions: List<Suggestion>, onAdd: (String) -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        InfoCard(
            emoji = "🍳",
            title = stringResource(R.string.results_no_dishes_title),
            message = stringResource(
                if (suggestions.isEmpty()) R.string.results_no_dishes_message_plain
                else R.string.results_no_dishes_message,
            ),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            suggestions.forEach { suggestion ->
                AssistChip(
                    onClick = { onAdd(suggestion.ingredient.id) },
                    label = {
                        Text(
                            pluralStringResource(
                                R.plurals.results_suggestion,
                                suggestion.dishCount,
                                suggestion.ingredient.name,
                                suggestion.dishCount,
                            ),
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    shape = PillShape,
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        leadingIconContentColor = MaterialTheme.colorScheme.primary,
                    ),
                    border = null,
                )
            }
        }
    }
}

// ── Previews ──────────────────────────────────────────────────────────────────────

private val pPotato = Ingredient("potato", "Potato", "Vegetables", "🥔")
private val pBrinjal = Ingredient("brinjal", "Brinjal", "Vegetables", "🍆")
private val pOnion = Ingredient("onion", "Onion", "Vegetables", "🧅")
private val pTomato = Ingredient("tomato", "Tomato", "Vegetables", "🍅")
private val pOkra = Ingredient("okra", "Okra", "Vegetables", null)

@Preview(name = "Results · light", showBackground = true, heightDp = 900)
@Preview(name = "Results · dark", showBackground = true, heightDp = 900, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ResultsPreview() {
    IngredientoTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            ResultsContent(
                state = ResultsUiState(
                    status = DataStatus.Ready(61, 32),
                    selected = listOf(pPotato, pBrinjal, pOnion),
                    ready = listOf(
                        DishCard("aloo-baingan", "Aloo Baingan", listOf(pPotato, pBrinjal, pOnion), 35, 3, true,
                            listOf("Potato", "Brinjal", "Onion"), emptyList()),
                        DishCard("aloo-jeera", "Jeera Aloo", listOf(pPotato), null, null, true,
                            listOf("Potato"), emptyList()),
                    ),
                    almost = listOf(
                        DishCard("aloo-tamatar", "Aloo Tamatar", listOf(pPotato, pTomato), null, null, true,
                            listOf("Potato"), listOf(pTomato)),
                        DishCard("bhindi-pyaz", "Bhindi Do Pyaza", listOf(pOnion, pOkra), null, null, true,
                            listOf("Onion"), listOf(pOkra, pTomato)),
                    ),
                ),
                onBack = {}, onRemove = {}, onAdd = {}, onOpenRecipe = {},
            )
        }
    }
}

@Preview(name = "Results · no dishes", showBackground = true, heightDp = 500)
@Composable
private fun NoDishesPreview() {
    IngredientoTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            ResultsContent(
                state = ResultsUiState(
                    status = DataStatus.Ready(61, 32),
                    selected = listOf(pTomato),
                    suggestions = listOf(Suggestion(pOnion, 4), Suggestion(pPotato, 3)),
                ),
                onBack = {}, onRemove = {}, onAdd = {}, onOpenRecipe = {},
            )
        }
    }
}
