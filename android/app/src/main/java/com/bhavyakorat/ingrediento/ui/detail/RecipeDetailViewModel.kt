package com.bhavyakorat.ingrediento.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.bhavyakorat.ingrediento.IngredientoApp
import com.bhavyakorat.ingrediento.domain.StapleChoices
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.Recipe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/*
 * RecipeDetailViewModel: the Recipe Detail page's brain.
 *
 * Like KitchenViewModel, it is given plain Flows (live data) instead of the database,
 * so RecipeDetailViewModelTest can feed it fake data.
 *
 * The recipe is "live": tap ♡ and the database changes, the Flow sends the updated recipe,
 * and the heart fills in. Nothing to refresh by hand.
 */
class RecipeDetailViewModel(
    recipe: Flow<Recipe?>,
    ingredients: Flow<List<Ingredient>>,
    assumeStaples: Flow<Boolean>,
    /** Your Kitchen picks when the page was opened (see RecipeDetailRoute). */
    private val selectedIds: List<String>,
    /** Your changes to the staples list (Settings -> Always at home). */
    stapleChoices: Flow<StapleChoices> = flowOf(StapleChoices()),
    private val saveFavorite: suspend (Boolean) -> Unit,
) : ViewModel() {

    val uiState: StateFlow<RecipeDetailUiState> =
        combine(recipe, ingredients, assumeStaples, stapleChoices) { r, allIngredients, staplesOn, choices ->
            if (r == null) RecipeDetailUiState.NotFound
            else RecipeDetailUiState.Ready(buildDetail(r, allIngredients, selectedIds, staplesOn, choices))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecipeDetailUiState.Loading)

    /** ♡ tapped: save or un-save. */
    fun toggleFavorite() {
        val current = (uiState.value as? RecipeDetailUiState.Ready)?.detail ?: return
        viewModelScope.launch { saveFavorite(!current.isFavorite) }
    }

    companion object {
        /** Builds the ViewModel for one recipe, using the shared AppContainer. */
        fun factory(recipeId: String, selectedIds: List<String>): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as IngredientoApp).container
                val repository = container.recipeRepository
                RecipeDetailViewModel(
                    recipe = repository.observeRecipe(recipeId),
                    ingredients = repository.observeIngredients(),
                    assumeStaples = container.settingsRepository.assumeStaples,
                    selectedIds = selectedIds,
                    stapleChoices = container.settingsRepository.stapleChoices,
                    saveFavorite = { favorite -> repository.setFavorite(recipeId, favorite) },
                )
            }
        }
    }
}
