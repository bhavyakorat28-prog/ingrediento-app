package com.bhavyakorat.ingrediento.ui.studio

/*
 * StudioScreen: Recipe Studio, YOUR recipe manager. This file is the LIST part:
 *
 *   Recipe Studio
 *   [🔍 Search your recipes        ]
 *   (All · 32) (Mine · 0) (Edited · 0) (No amounts · 5)
 *   ┌────┐ Aloo Baingan
 *   │🥔🍆│ 14 ingredients · 8 steps
 *   └────┘ [Built-in]
 *
 * Badges (always words, never colour only):
 *   Built-in = from recipes.json · Mine = you created it · Edited = built-in, changed by you
 *
 * Names are the ENGLISH ones (the main text you edit); search also finds Hindi/Gujarati names.
 * Tapping a row opens it in the recipe editor; the ＋ New recipe button opens an empty one.
 * This file only DRAWS; StudioViewModel decides what to show.
 */

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bhavyakorat.ingrediento.R
import com.bhavyakorat.ingrediento.ui.components.AddFab
import com.bhavyakorat.ingrediento.ui.components.InfoCard
import com.bhavyakorat.ingrediento.ui.components.decorative
import com.bhavyakorat.ingrediento.ui.components.maxLinesFor
import com.bhavyakorat.ingrediento.ui.components.PillSearchField
import com.bhavyakorat.ingrediento.ui.components.ScreenHeader
import com.bhavyakorat.ingrediento.ui.components.rememberSnackbarLift
import com.bhavyakorat.ingrediento.ui.results.CollageShape
import com.bhavyakorat.ingrediento.ui.results.EmojiCollage
import com.bhavyakorat.ingrediento.ui.theme.IngredientoTheme
import com.bhavyakorat.ingrediento.ui.theme.PillShape
import com.bhavyakorat.ingrediento.ui.theme.Spacing
import com.bhavyakorat.ingrediento.ui.theme.Motion

/** The real screen: reads the live state from the ViewModel. */
@Composable
fun StudioScreen(
    viewModel: StudioViewModel,
    onOpenRecipe: (String) -> Unit,
    onNewRecipe: () -> Unit,
    onOpenIngredients: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // The search box shows the instant text (see StudioViewModel.query): fast typing never loses letters.
    val query by viewModel.query.collectAsStateWithLifecycle()
    // While "Aloo Gobi deleted · Undo" shows, the ＋ button steps up above it (SnackbarLift.kt).
    val lift = rememberSnackbarLift()
    Box(modifier.fillMaxSize()) {
        StudioContent(
            state = state.copy(query = query),
            onQueryChange = viewModel::onQueryChange,
            onFilterSelect = viewModel::onFilterSelect,
            onOpenRecipe = onOpenRecipe,
            onOpenIngredients = onOpenIngredients,
        )
        AddFab(
            label = stringResource(R.string.editor_title_new),
            onClick = onNewRecipe,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(Spacing.screen)
                .offset { IntOffset(0, -lift.value.roundToPx()) },
        )
    }
}

/** Draws a given state (used by the real screen and by the previews). */
@Composable
fun StudioContent(
    state: StudioUiState,
    onQueryChange: (String) -> Unit,
    onFilterSelect: (StudioFilter) -> Unit,
    onOpenRecipe: (String) -> Unit,
    onOpenIngredients: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        // Bottom space so the ＋ button never hides the last recipe.
        contentPadding = PaddingValues(top = Spacing.xl, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        item(key = "header", contentType = "header") {
            ScreenHeader(
                title = stringResource(R.string.studio_title),
                subtitle = stringResource(R.string.studio_subtitle),
                modifier = Modifier.padding(horizontal = Spacing.screen),
            )
        }
        item(key = "ingredients", contentType = "ingredients") {
            IngredientsCard(onOpenIngredients, Modifier.padding(start = Spacing.screen, end = Spacing.screen, top = Spacing.m))
        }
        item(key = "search", contentType = "search") {
            PillSearchField(
                query = state.query,
                onQueryChange = onQueryChange,
                placeholder = stringResource(R.string.studio_search_hint),
                modifier = Modifier.padding(start = Spacing.screen, end = Spacing.screen, top = Spacing.m),
            )
        }
        item(key = "filters", contentType = "filters") {
            FilterChips(state, onFilterSelect)
        }

        // Loading takes a split second; show nothing rather than flash an empty card.
        if (!state.loading) {
            if (state.rows.isEmpty()) {
                item(key = "empty", contentType = "empty") {
                    EmptyCard(state, Modifier.animateItem(Motion.fadeQuick(), Motion.itemMove(), Motion.fadeQuick()).padding(horizontal = Spacing.screen))
                }
            } else {
                // key = recipe id: when a recipe is added or the filter changes, rows slide smoothly.
                items(state.rows, key = { it.recipeId }, contentType = { "row" }) { row ->
                    StudioRecipeRow(
                        row = row,
                        onClick = { onOpenRecipe(row.recipeId) },
                        modifier = Modifier.animateItem(Motion.fadeQuick(), Motion.itemMove(), Motion.fadeQuick()).padding(horizontal = Spacing.screen),
                    )
                }
            }
        }
    }
}

/** The doorway to the ingredient manager: 🧺 Ingredients · "Add new ones…" › */
@Composable
private fun IngredientsCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m),
            horizontalArrangement = Arrangement.spacedBy(Spacing.l),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("🧺", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.decorative())
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.studio_ingredients_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.studio_ingredients_subtitle), style = MaterialTheme.typography.bodyMedium)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
        }
    }
}

/** (All · 32) (Mine · 0) (Edited · 0) (No amounts · 5), scrollable sideways on small phones. */
@Composable
private fun FilterChips(state: StudioUiState, onFilterSelect: (StudioFilter) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val chipColors = FilterChipDefaults.filterChipColors(
        containerColor = colors.surfaceContainerLowest,
        selectedContainerColor = colors.secondaryContainer,
        selectedLabelColor = colors.onSecondaryContainer,
    )
    LazyRow(
        contentPadding = PaddingValues(horizontal = Spacing.screen),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        items(StudioFilter.entries, key = { it.name }) { filter ->
            val count = state.counts[filter] ?: 0
            FilterChip(
                selected = state.filter == filter,
                onClick = { onFilterSelect(filter) },
                label = { Text("${filterLabel(filter)} · $count") },
                colors = chipColors,
                border = null,
            )
        }
    }
}

@Composable
private fun filterLabel(filter: StudioFilter): String = stringResource(
    when (filter) {
        StudioFilter.ALL -> R.string.studio_filter_all
        StudioFilter.MINE -> R.string.studio_badge_mine
        StudioFilter.EDITED -> R.string.studio_badge_edited
        StudioFilter.NO_AMOUNTS -> R.string.studio_filter_no_amounts
    },
)

/** One recipe: small picture, English name, counts, badges. */
@Composable
private fun StudioRecipeRow(row: StudioRow, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(Spacing.m),
            horizontalArrangement = Arrangement.spacedBy(Spacing.l),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EmojiCollage(row.collage, Modifier.size(64.dp), emojiSize = 20)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    text = row.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = maxLinesFor(2),
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = pluralStringResource(R.plurals.studio_ingredients, row.ingredientCount, row.ingredientCount) +
                        " · " + pluralStringResource(R.plurals.studio_steps, row.stepCount, row.stepCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    OriginBadge(row.origin)
                }
            }
        }
    }
}

@Composable
private fun OriginBadge(origin: RecipeOrigin) {
    val colors = MaterialTheme.colorScheme
    when (origin) {
        RecipeOrigin.BUILT_IN -> Badge(stringResource(R.string.studio_badge_built_in), colors.surfaceContainerHigh, colors.onSurfaceVariant)
        RecipeOrigin.MINE -> Badge(stringResource(R.string.studio_badge_mine), colors.primaryContainer, colors.onPrimaryContainer)
        RecipeOrigin.EDITED -> Badge(stringResource(R.string.studio_badge_edited), colors.secondaryContainer, colors.onSecondaryContainer)
    }
}

/** A small rounded label with words in it. */
@Composable
private fun Badge(text: String, container: Color, content: Color) {
    Surface(shape = PillShape, color = container, contentColor = content) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = Spacing.s + 2.dp, vertical = 2.dp),
        )
    }
}

/** Nothing to show: either the search found nothing, or a chip (Mine/Edited) has no recipes yet. */
@Composable
private fun EmptyCard(state: StudioUiState, modifier: Modifier = Modifier) {
    val searching = state.query.isNotBlank()
    InfoCard(
        emoji = if (searching) "🔍" else "✍️",
        title = stringResource(
            when {
                searching -> R.string.studio_empty_search_title
                state.filter == StudioFilter.MINE -> R.string.studio_empty_mine_title
                else -> R.string.studio_empty_filter_title
            },
        ),
        message = stringResource(
            when {
                searching -> R.string.studio_empty_search_message
                state.filter == StudioFilter.MINE -> R.string.studio_empty_mine_message
                else -> R.string.studio_empty_filter_message
            },
        ),
        modifier = modifier,
    )
}

// ---- Previews (Android Studio's Design tab) ----------------------------------------------

private val previewRows = listOf(
    StudioRow("aloo-baingan", "Aloo Baingan", emptyList(), RecipeOrigin.BUILT_IN, 14, 8),
    StudioRow("jeera-aloo", "Jeera Aloo", emptyList(), RecipeOrigin.EDITED, 7, 5),
    StudioRow("mummy-dal", "Mummy's Dal Tadka with a very long name", emptyList(), RecipeOrigin.MINE, 1, 1),
)
private val previewState = StudioUiState(
    loading = false,
    rows = previewRows,
    counts = mapOf(StudioFilter.ALL to 3, StudioFilter.MINE to 1, StudioFilter.EDITED to 1),
)

@Preview(name = "Studio · light", showBackground = true)
@Preview(name = "Studio · dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun StudioListPreview() {
    IngredientoTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            StudioContent(previewState, {}, {}, {}, {})
        }
    }
}

@Preview(name = "Studio · no results", showBackground = true)
@Composable
private fun StudioEmptyPreview() {
    IngredientoTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            StudioContent(previewState.copy(query = "pizza", rows = emptyList()), {}, {}, {}, {})
        }
    }
}
