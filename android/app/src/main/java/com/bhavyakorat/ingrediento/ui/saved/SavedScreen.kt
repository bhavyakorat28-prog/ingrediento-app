package com.bhavyakorat.ingrediento.ui.saved

/*
 * SavedScreen: your favourite recipes (the ♡ ones).
 *
 * - Shows one RecipeCard per saved dish (the same card as the Results screen), A-Z.
 * - Tap a card -> its recipe page. Tap ♡ there again to un-save; back here it's gone.
 * - Nothing saved yet -> the friendly "Tap ♡ on any recipe to keep it here." card.
 * The list is live (see SavedViewModel), so it is always up to date.
 */

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bhavyakorat.ingrediento.R
import com.bhavyakorat.ingrediento.ui.components.InfoCard
import com.bhavyakorat.ingrediento.ui.components.ScreenHeader
import com.bhavyakorat.ingrediento.ui.results.DishCard
import com.bhavyakorat.ingrediento.ui.results.RecipeCard
import com.bhavyakorat.ingrediento.ui.theme.IngredientoTheme
import com.bhavyakorat.ingrediento.ui.theme.Spacing
import com.bhavyakorat.ingrediento.ui.theme.Motion

/** The real screen: reads the live state from the ViewModel. */
@Composable
fun SavedScreen(
    viewModel: SavedViewModel,
    onOpenRecipe: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SavedContent(state, onOpenRecipe, modifier)
}

/** Draws a given state (used by the real screen and by the previews). */
@Composable
fun SavedContent(
    state: SavedUiState,
    onOpenRecipe: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(
            start = Spacing.screen,
            end = Spacing.screen,
            top = Spacing.xl,
            bottom = Spacing.xxl,
        ),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        item(key = "header") {
            ScreenHeader(
                title = stringResource(R.string.saved_title),
                subtitle = stringResource(R.string.saved_subtitle),
                modifier = Modifier.padding(bottom = Spacing.l),
            )
        }
        when (state) {
            // Loading takes a split second; show nothing rather than flash the empty card.
            SavedUiState.Loading -> Unit
            is SavedUiState.Ready -> if (state.cards.isEmpty()) {
                item(key = "empty") {
                    InfoCard(
                        emoji = "🤍",
                        title = stringResource(R.string.saved_empty_title),
                        message = stringResource(R.string.saved_empty_message),
                        modifier = Modifier.animateItem(Motion.fadeQuick(), Motion.itemMove(), Motion.fadeQuick()),
                    )
                }
            } else {
                // key = recipe id, so un-saving one card makes the others slide up smoothly.
                items(state.cards, key = { it.recipeId }, contentType = { "card" }) { card ->
                    RecipeCard(
                        card = card,
                        onClick = { onOpenRecipe(card.recipeId) },
                        modifier = Modifier.animateItem(Motion.fadeQuick(), Motion.itemMove(), Motion.fadeQuick()),
                    )
                }
            }
        }
    }
}

@Preview(name = "Saved · empty · light", showBackground = true)
@Preview(name = "Saved · empty · dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SavedEmptyPreview() {
    IngredientoTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            SavedContent(SavedUiState.Ready(emptyList()), onOpenRecipe = {})
        }
    }
}

@Preview(name = "Saved · one dish", showBackground = true)
@Composable
private fun SavedOnePreview() {
    val card = DishCard(
        recipeId = "aloo-baingan", name = "Aloo Baingan", collage = emptyList(),
        cookTimeMinutes = 35, servings = 3, isVeg = true, usedNames = emptyList(), missing = emptyList(),
    )
    IngredientoTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            SavedContent(SavedUiState.Ready(listOf(card)), onOpenRecipe = {})
        }
    }
}
