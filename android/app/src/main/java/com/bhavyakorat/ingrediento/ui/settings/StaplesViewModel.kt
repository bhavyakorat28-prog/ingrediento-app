package com.bhavyakorat.ingrediento.ui.settings

/*
 * StaplesViewModel: the brain of Settings -> "Always at home".
 * It shows every ingredient with a tick if it is always in your kitchen, and saves your ticks.
 * The rules live in domain/StapleChoices.kt; buildStaples() below is a pure, tested function.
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
import com.bhavyakorat.ingrediento.domain.StapleChoices
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.SPICES_CATEGORY
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class StapleRow(val ingredient: Ingredient, val atHome: Boolean)

/** category = null while searching (best match first, no headings). */
@Immutable
data class StapleGroup(val category: String?, val rows: List<StapleRow>)

@Immutable
data class StaplesUiState(
    val loading: Boolean = true,
    val groups: List<StapleGroup> = emptyList(),
    /** The "I have basic masala & staples" switch, the same one as on Kitchen. */
    val assumeStaples: Boolean = true,
    val atHomeCount: Int = 0,
    /** true = nothing changed, so "Back to the usual list" has nothing to do. */
    val isUsualList: Boolean = true,
)

/** Pure function: what the page draws. Spices come first, because most staples are there. */
fun buildStaples(
    ingredients: List<Ingredient>,
    choices: StapleChoices,
    assumeStaples: Boolean,
    query: String,
): StaplesUiState {
    val found = IngredientSearch.filter(ingredients, query, category = null)
        .map { StapleRow(it, choices.isAtHome(it)) }
    val groups = when {
        found.isEmpty() -> emptyList()
        query.isNotBlank() -> listOf(StapleGroup(null, found))
        else -> found.groupBy { it.ingredient.category }
            .map { (category, rows) -> StapleGroup(category, rows) }
            .sortedBy { it.category != SPICES_CATEGORY }   // false sorts before true; the rest keeps its order
    }
    return StaplesUiState(
        loading = false,
        groups = groups,
        assumeStaples = assumeStaples,
        atHomeCount = ingredients.count(choices::isAtHome),
        isUsualList = choices.isUsualList,
    )
}

class StaplesViewModel(
    ingredients: Flow<List<Ingredient>>,
    choices: Flow<StapleChoices>,
    assumeStaples: Flow<Boolean>,
    private val saveAssumeStaples: suspend (Boolean) -> Unit,
    /** Changes the saved choices in one go, so two fast taps can't overwrite each other. */
    private val updateChoices: suspend ((StapleChoices) -> StapleChoices) -> Unit,
) : ViewModel() {

    private val _query = MutableStateFlow("")

    /** The search text, updated instantly (the box reads this; see StudioViewModel.query). */
    val query: StateFlow<String> = _query

    val uiState: StateFlow<StaplesUiState> =
        combine(ingredients, choices, assumeStaples, _query) { all, c, on, q -> buildStaples(all, c, on, q) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StaplesUiState())

    fun onQueryChange(text: String) { _query.value = text }

    fun setAssumeStaples(on: Boolean) {
        viewModelScope.launch { saveAssumeStaples(on) }
    }

    fun setAtHome(ingredient: Ingredient, atHome: Boolean) {
        viewModelScope.launch { updateChoices { it.with(ingredient, atHome) } }
    }

    fun backToUsualList() {
        viewModelScope.launch { updateChoices { StapleChoices() } }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as IngredientoApp).container
                val settings = container.settingsRepository
                StaplesViewModel(
                    ingredients = container.recipeRepository.observeIngredients(),
                    choices = settings.stapleChoices,
                    assumeStaples = settings.assumeStaples,
                    saveAssumeStaples = settings::setAssumeStaples,
                    updateChoices = settings::updateStapleChoices,
                )
            }
        }
    }
}
