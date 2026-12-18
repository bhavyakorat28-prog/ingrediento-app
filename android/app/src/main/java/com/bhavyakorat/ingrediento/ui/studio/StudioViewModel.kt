package com.bhavyakorat.ingrediento.ui.studio

/*
 * StudioViewModel + StudioUiState: the brain of the Recipe Studio list.
 *
 *   all recipes (English, from the database)
 *        │  + your search text + the chosen filter chip (All / Mine / Edited / No amounts)
 *        ▼
 *   buildStudioList()  ->  rows to draw + how many recipes each chip has
 *
 * Studio always shows the ENGLISH recipe (observeRecipesForStudio), because English is the
 * main text you edit. Search also finds the Hindi/Gujarati name, so "आलू" finds Aloo Baingan.
 * The list is live: edit or add a recipe and it updates by itself.
 */

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.bhavyakorat.ingrediento.IngredientoApp
import com.bhavyakorat.ingrediento.domain.hasNoAmounts
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.Recipe
import com.bhavyakorat.ingrediento.ui.results.collageFor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** The filter chips above the list. */
enum class StudioFilter { ALL, MINE, EDITED, NO_AMOUNTS }

/** Where a recipe came from (shown as a badge). */
enum class RecipeOrigin {
    /** From recipes.json, never changed in Studio. */
    BUILT_IN,
    /** Created by you in Studio. */
    MINE,
    /** From recipes.json, then changed by you (protected from re-seeding). */
    EDITED,
}

fun Recipe.origin(): RecipeOrigin = when {
    isUserCreated -> RecipeOrigin.MINE
    isUserModified -> RecipeOrigin.EDITED
    else -> RecipeOrigin.BUILT_IN
}

/** One line in the Studio list. */
@Immutable
data class StudioRow(
    val recipeId: String,
    val name: String,
    val collage: List<Ingredient>,
    val origin: RecipeOrigin,
    val ingredientCount: Int,
    val stepCount: Int,
)

@Immutable
data class StudioUiState(
    /** true until the database has answered once (a split second). */
    val loading: Boolean = true,
    val query: String = "",
    val filter: StudioFilter = StudioFilter.ALL,
    val rows: List<StudioRow> = emptyList(),
    /** How many recipes each chip would show (ignores the search text). */
    val counts: Map<StudioFilter, Int> = emptyMap(),
)

/** Does [recipe] belong under [filter]? */
fun StudioFilter.accepts(recipe: Recipe): Boolean = when (this) {
    StudioFilter.ALL -> true
    StudioFilter.MINE -> recipe.origin() == RecipeOrigin.MINE
    StudioFilter.EDITED -> recipe.origin() == RecipeOrigin.EDITED
    StudioFilter.NO_AMOUNTS -> recipe.hasNoAmounts()
}

/**
 * Does [recipe] match the search text? Looks in the English name, the other names
 * (aliases), the Hindi/Gujarati names and the id. Upper/lower case doesn't matter. Empty search = everything matches.
 */
fun Recipe.matchesSearch(query: String): Boolean {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return true
    val names = listOf(name, id) + aliases + translations.values.mapNotNull { it.name }
    return names.any { it.lowercase().contains(q) }
}

/** Pure function (unit-tested in StudioListTest): everything the list screen needs. */
fun buildStudioList(
    recipes: List<Recipe>,
    ingredients: List<Ingredient>,
    query: String,
    filter: StudioFilter,
): StudioUiState {
    val byId = ingredients.associateBy { it.id }
    val rows = recipes
        .filter { filter.accepts(it) && it.matchesSearch(query) }
        .map { recipe ->
            StudioRow(
                recipeId = recipe.id,
                name = recipe.name,
                collage = collageFor(recipe, firstIds = emptyList(), byId = byId),
                origin = recipe.origin(),
                ingredientCount = recipe.ingredients.size,
                stepCount = recipe.steps.size,
            )
        }
    return StudioUiState(
        loading = false,
        query = query,
        filter = filter,
        rows = rows,
        counts = StudioFilter.entries.associateWith { f -> recipes.count { f.accepts(it) } },
    )
}

class StudioViewModel(
    recipes: Flow<List<Recipe>>,
    ingredients: Flow<List<Ingredient>>,
) : ViewModel() {

    private val _query = MutableStateFlow("")

    /**
     * What's typed in the search box, updated INSTANTLY. The box reads this, not uiState.query:
     * uiState arrives a moment later, and a box fed from it loses letters when you type fast.
     */
    val query: StateFlow<String> = _query
    private val filter = MutableStateFlow(StudioFilter.ALL)

    // Eagerly: always fresh while the Studio tab exists (see BUG-002 in 12 Fixes Log:
    // "only while watched" can show an old list for a moment when you come back).
    val uiState: StateFlow<StudioUiState> =
        combine(recipes, ingredients, _query, filter) { all, items, q, f -> buildStudioList(all, items, q, f) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, StudioUiState())

    fun onQueryChange(text: String) { _query.value = text }

    /** Tapping the chip that is already on switches back to All. */
    fun onFilterSelect(chosen: StudioFilter) {
        filter.value = if (filter.value == chosen) StudioFilter.ALL else chosen
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val repository = (this[APPLICATION_KEY] as IngredientoApp).container.recipeRepository
                StudioViewModel(
                    recipes = repository.observeRecipesForStudio(),
                    ingredients = repository.observeIngredients(),
                )
            }
        }
    }
}
