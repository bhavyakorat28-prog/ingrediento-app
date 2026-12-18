package com.bhavyakorat.ingrediento.ui.saved

/*
 * SavedViewModel + SavedUiState: the brain of the Saved tab.
 *
 * How ♡ reaches this tab:
 *   1. On a recipe page you tap ♡  ->  the database row gets isFavorite = 1.
 *   2. Room notices the table changed and re-sends observeFavorites() (a live Flow).
 *   3. This ViewModel turns those recipes into cards  ->  the Saved tab redraws.
 * No "refresh" code anywhere: un-save a recipe and it disappears from the list by itself.
 */

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.bhavyakorat.ingrediento.IngredientoApp
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.Recipe
import com.bhavyakorat.ingrediento.ui.results.DishCard
import com.bhavyakorat.ingrediento.ui.results.collageFor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** What the Saved tab draws. */
sealed interface SavedUiState {
    /** The database hasn't answered yet (a split second on app start). */
    data object Loading : SavedUiState

    /** The saved dishes, A-Z. Empty list = show "Nothing saved yet". */
    @Immutable
    data class Ready(val cards: List<DishCard>) : SavedUiState
}

/**
 * Pure function (easy to unit-test): saved recipes -> cards.
 * Saved cards show no "Uses …" line and no "+ Missing" chips, because here we don't
 * compare against your Kitchen picks: it's just your list of favourite dishes.
 */
fun buildSavedCards(saved: List<Recipe>, ingredients: List<Ingredient>): List<DishCard> {
    val byId = ingredients.associateBy { it.id }
    return saved.map { recipe ->
        DishCard(
            recipeId = recipe.id,
            name = recipe.name,
            collage = collageFor(recipe, firstIds = emptyList(), byId = byId),
            cookTimeMinutes = recipe.cookTimeMinutes,
            servings = recipe.servings,
            isVeg = recipe.isVeg,
            usedNames = emptyList(),
            missing = emptyList(),
        )
    }
}

class SavedViewModel(
    favorites: Flow<List<Recipe>>,
    ingredients: Flow<List<Ingredient>>,
) : ViewModel() {

    val uiState: StateFlow<SavedUiState> =
        combine(favorites, ingredients) { saved, all -> SavedUiState.Ready(buildSavedCards(saved, all)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SavedUiState.Loading)

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val repository = (this[APPLICATION_KEY] as IngredientoApp).container.recipeRepository
                SavedViewModel(
                    favorites = repository.observeFavorites(),
                    ingredients = repository.observeIngredients(),
                )
            }
        }
    }
}
