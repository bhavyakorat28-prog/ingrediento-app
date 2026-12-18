package com.bhavyakorat.ingrediento.ui.ingredients

/*
 * IngredientListViewModel: the brain of Studio -> Ingredients (every ingredient, searchable).
 *
 * buildIngredientList() is pure Kotlin (tested in IngredientListTest):
 *  - search finds the English name, other names (aloo) AND the Hindi/Gujarati names
 *  - no search text -> grouped by category in Kitchen's order, A-Z inside each group
 *  - each row says whether it's yours ("Mine"), a changed built-in ("Edited"), a staple,
 *    and whether its Hindi/Gujarati name is still missing
 */

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.bhavyakorat.ingrediento.IngredientoApp
import com.bhavyakorat.ingrediento.domain.IngredientSearch
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

@Immutable
data class IngredientRow(
    val ingredient: Ingredient,
    /** "आलू · બટાકા" (empty when neither is there yet). */
    val translatedNames: String,
    /** Hindi or Gujarati name missing: the row shows a small reminder. */
    val missingTranslation: Boolean,
)

/** One group: a category title (null while searching) and its rows. */
@Immutable
data class IngredientGroup(val category: String?, val rows: List<IngredientRow>)

@Immutable
data class IngredientListUiState(
    val loading: Boolean = true,
    val query: String = "",
    val total: Int = 0,
    val groups: List<IngredientGroup> = emptyList(),
) {
    val isEmpty: Boolean get() = groups.all { it.rows.isEmpty() }
}

fun buildIngredientList(all: List<Ingredient>, query: String): IngredientListUiState {
    // Make the Hindi/Gujarati names searchable by adding them as extra "other names".
    val searchable = all.map { ing ->
        ing.copy(aliases = ing.aliases + ing.translations.values.flatMap { listOfNotNull(it.name) + it.aliases })
    }
    val byId = all.associateBy { it.id }
    val found = IngredientSearch.filter(searchable, query, category = null).map { byId.getValue(it.id) }

    fun row(ing: Ingredient): IngredientRow {
        val hi = ing.translations["hi"]?.name?.trim().orEmpty()
        val gu = ing.translations["gu"]?.name?.trim().orEmpty()
        return IngredientRow(ing, listOf(hi, gu).filter { it.isNotEmpty() }.joinToString(" · "), hi.isEmpty() || gu.isEmpty())
    }

    val groups = if (query.isBlank()) {
        // filter() already sorted by category order, then A-Z: just cut it into groups.
        found.groupBy { it.category }.map { (category, list) -> IngredientGroup(category, list.map(::row)) }
    } else {
        listOf(IngredientGroup(null, found.map(::row)))   // best match first, no headings
    }
    return IngredientListUiState(loading = false, query = query, total = all.size, groups = groups)
}

class IngredientListViewModel(ingredients: Flow<List<Ingredient>>) : ViewModel() {

    private val _query = MutableStateFlow("")

    /** The search text, updated instantly (the box reads this; see StudioViewModel.query). */
    val query: StateFlow<String> = _query

    val uiState: StateFlow<IngredientListUiState> =
        combine(ingredients, _query) { all, q -> buildIngredientList(all, q) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), IngredientListUiState())

    fun onQueryChange(text: String) {
        _query.value = text
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val repository = (this[APPLICATION_KEY] as IngredientoApp).container.recipeRepository
                IngredientListViewModel(repository.observeIngredientsForStudio())
            }
        }
    }
}
