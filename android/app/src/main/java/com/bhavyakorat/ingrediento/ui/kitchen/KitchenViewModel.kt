package com.bhavyakorat.ingrediento.ui.kitchen

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.bhavyakorat.ingrediento.IngredientoApp
import com.bhavyakorat.ingrediento.data.DataCounts
import com.bhavyakorat.ingrediento.data.seed.SeedResult
import com.bhavyakorat.ingrediento.domain.Diet
import com.bhavyakorat.ingrediento.domain.IngredientSearch
import com.bhavyakorat.ingrediento.domain.IngredientSuggestions
import com.bhavyakorat.ingrediento.domain.RecipeMatcher
import com.bhavyakorat.ingrediento.domain.StapleChoices
import com.bhavyakorat.ingrediento.domain.Suggestion
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.MatchOutcome
import com.bhavyakorat.ingrediento.domain.model.MealType
import com.bhavyakorat.ingrediento.domain.model.Recipe
import com.bhavyakorat.ingrediento.ui.results.ResultsFilter
import com.bhavyakorat.ingrediento.ui.results.ResultsUiState
import com.bhavyakorat.ingrediento.ui.results.buildResults
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Is the recipe book loading, ready, or broken? */
@Immutable
sealed interface DataStatus {
    data object Loading : DataStatus
    data class Ready(val ingredients: Int, val recipes: Int) : DataStatus
    /** message = what went wrong; null = the recipe book is simply empty (screens say so in the app's language). */
    data class Error(val message: String?) : DataStatus
}

/**
 * EVERYTHING the Kitchen screen needs to draw itself, in one object.
 * "Immutable" = never changed in place. When something changes, the ViewModel makes a NEW
 * KitchenUiState and the screen redraws only the parts that differ.
 */
@Immutable
data class KitchenUiState(
    val status: DataStatus = DataStatus.Loading,
    val query: String = "",
    val categories: List<String> = IngredientSearch.CATEGORY_ORDER,
    /** null = "All" chip. */
    val selectedCategory: String? = null,
    /** The tiles to show after search + category filter. */
    val visibleIngredients: List<Ingredient> = emptyList(),
    val selectedIds: Set<String> = emptySet(),
    /** Selected ingredients in the order they were tapped (for the selection bar avatars). */
    val selectedIngredients: List<Ingredient> = emptyList(),
    val assumeStaples: Boolean = true,
    val stapleNames: List<String> = emptyList(),
    /** Live preview from RecipeMatcher: how many dishes are ready / almost there. */
    val readyCount: Int = 0,
    val almostCount: Int = 0,
) {
    /** Search or chip hides every tile (but the recipe book itself has ingredients). */
    val showNoResults: Boolean
        get() = status is DataStatus.Ready && visibleIngredients.isEmpty()
}

/*
 * KitchenViewModel: the "brain" of the Kitchen screen AND the Results screen.
 * Both screens use the same ViewModel object, so they share one selection
 * (see AppNavHost: it is kept on the Kitchen tab's navigation graph).
 *
 * A ViewModel survives screen rotation. Its state is kept in a SavedStateHandle, a small
 * box Android also keeps when it kills the app in the background ("process death"), so
 * your ticked ingredients are still there when you come back.
 *
 * It does NOT talk to Room directly. It is given plain Flows (live data streams), which
 * makes it easy to test with fake data (KitchenViewModelTest).
 */
class KitchenViewModel(
    ingredients: Flow<List<Ingredient>>,
    recipes: Flow<List<Recipe>>,
    counts: Flow<DataCounts>,
    seedResult: Flow<SeedResult?>,
    assumeStaples: Flow<Boolean>,
    private val saveAssumeStaples: suspend (Boolean) -> Unit,
    private val savedState: SavedStateHandle,
    /** Your changes to the staples list (Settings -> Always at home). */
    stapleChoices: Flow<StapleChoices> = flowOf(StapleChoices()),
    /** The background thread pool for matching. Tests pass a test dispatcher here. */
    computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    /** true once the quick guide was finished or skipped (DataStore). Tests: guide off. */
    guideDone: Flow<Boolean> = flowOf(true),
    private val saveGuideDone: suspend (Boolean) -> Unit = {},
) : ViewModel() {

    // The three things the user controls, stored in SavedStateHandle.
    private val selectedIdsFlow = savedState.getStateFlow(KEY_SELECTED, arrayListOf<String>())
    private val queryFlow = savedState.getStateFlow(KEY_QUERY, "")
    private val categoryFlow = savedState.getStateFlow<String?>(KEY_CATEGORY, null)

    // The filter chips on the Results screen (Veg, Breakfast, Gujarat...), also kept in SavedStateHandle.
    private val filterFlow: Flow<ResultsFilter> = combine(
        savedState.getStateFlow(KEY_DIETS, arrayListOf<String>()),
        savedState.getStateFlow<String?>(KEY_MEAL, null),
        savedState.getStateFlow<String?>(KEY_REGION, null),
    ) { diets, meal, region ->
        ResultsFilter(Diet.entries.filter { it.name in diets }.toSet(), meal?.let(MealType::of), region)
    }

    private val statusFlow: Flow<DataStatus> = combine(seedResult, counts) { seed, c -> toStatus(seed, c) }

    // THE MATCHING, done once for both screens (Kitchen's live counts + the Results screen).
    // It runs on Dispatchers.Default (a background thread), so the screen never stutters,
    // even with hundreds of recipes.
    //
    // It is SHARED (stateIn) so it runs once, not once per screen, and EAGERLY kept up to date
    // while the Kitchen tab exists. Why (BUG-002): with "WhileSubscribed", a screen that came
    // back after more than 5 seconds first got the OLD answer, then the new one a moment later.
    // On Results that hid "Ready to cook" above the top of the list. Matching is cheap and only
    // re-runs when your picks or the recipes change, so keeping it ready costs nothing noticeable.
    private val matchData: StateFlow<MatchData?> =
        combine(recipes, ingredients, selectedIdsFlow, assumeStaples, stapleChoices) { allRecipes, allIngredients, selected, staplesOn, choices ->
            val stapleIds = choices.idsAtHome(allIngredients)
            val selectedSet = selected.toSet()
            val outcome = RecipeMatcher.match(allRecipes, selectedSet, stapleIds, staplesOn)
            // Suggestions are only needed for the "no dishes yet" state.
            val suggestions =
                if (outcome.ready.isEmpty() && outcome.almost.isEmpty()) {
                    IngredientSuggestions.suggest(allRecipes, allIngredients, selectedSet, stapleIds, staplesOn)
                } else {
                    emptyList()
                }
            MatchData(selected, outcome, suggestions)
        }.flowOn(computeDispatcher)
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val uiState: StateFlow<KitchenUiState> =
        combine(
            combine(ingredients, queryFlow, categoryFlow, selectedIdsFlow, stapleChoices, ::SelectionInputs),
            statusFlow,
            assumeStaples,
            matchData.filterNotNull(),
        ) { inputs, status, staplesOn, match ->
            buildState(inputs, status, staplesOn, match.outcome.ready.size, match.outcome.almost.size)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, KitchenUiState())

    /** What the Results screen draws (see ui/results/ResultsUiState.kt). */
    val resultsState: StateFlow<ResultsUiState> =
        // The selection comes from matchData (not selectedIdsFlow), so the chips and the cards
        // always belong together: never "new chips + old dishes" for a split second.
        combine(statusFlow, ingredients, matchData.filterNotNull(), filterFlow) { status, allIngredients, match, filter ->
            buildResults(status, match.selectedIds, allIngredients, match.outcome, match.suggestions, filter)
        }.flowOn(computeDispatcher).stateIn(viewModelScope, SharingStarted.Eagerly, ResultsUiState())

    /**
     * Show the 3-step quick guide? (ui/guide/QuickGuide.kt). Both Kitchen and Results read it.
     * Starts as false, so a guide that is already done never flashes up for a moment.
     */
    val showGuide: StateFlow<Boolean> =
        guideDone.map { done -> !done }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    init {
        // "Show the quick guide again" in Settings: start from a clean Kitchen, so step 1
        // ("tap Potato") really is the first thing (no old ticks, search text or category).
        viewModelScope.launch {
            var wasDone: Boolean? = null
            guideDone.collect { done ->
                if (wasDone == true && !done) {
                    clearSelection()
                    savedState[KEY_QUERY] = ""
                    savedState[KEY_CATEGORY] = null
                }
                wasDone = done
            }
        }
    }

    /** Guide step 1 → 2: "Next" was pressed (kept in SavedStateHandle; reset when nothing is ticked). */
    val guidePressedNext: StateFlow<Boolean> = savedState.getStateFlow(KEY_GUIDE_NEXT, false)

    fun guideNext() {
        if (selectedIdsFlow.value.isNotEmpty()) savedState[KEY_GUIDE_NEXT] = true
    }

    /** "Skip guide", "Got it", or opening a dish during step 3: the guide never shows again. */
    fun finishGuide() {
        viewModelScope.launch { saveGuideDone(true) }
    }

    // ── Things the screen can ask for ───────────────────────────────────────────

    /** Tap a tile: add it if not selected, remove it if selected. */
    fun toggleIngredient(id: String) {
        val current = selectedIdsFlow.value
        val new = if (id in current) ArrayList(current - id) else ArrayList(current + id)
        savedState[KEY_SELECTED] = new
        if (new.isEmpty()) savedState[KEY_GUIDE_NEXT] = false // guide: back to step 1
    }

    /** "Try adding onion" on the Results screen: adds it (never removes). */
    fun addIngredient(id: String) {
        val current = selectedIdsFlow.value
        if (id !in current) savedState[KEY_SELECTED] = ArrayList(current + id)
    }

    fun clearSelection() {
        savedState[KEY_SELECTED] = arrayListOf<String>()
        savedState[KEY_GUIDE_NEXT] = false // guide: back to step 1
        clearFilters()
    }

    // ── The filter chips on the Results screen ──────────────────────────────────

    fun toggleDiet(diet: Diet) {
        val current = savedState.get<ArrayList<String>>(KEY_DIETS).orEmpty()
        savedState[KEY_DIETS] = if (diet.name in current) ArrayList(current - diet.name) else ArrayList(current + diet.name)
    }

    /** Tapping the meal chip that is already on switches it off. */
    fun selectMeal(meal: MealType) {
        savedState[KEY_MEAL] = if (savedState.get<String?>(KEY_MEAL) == meal.id) null else meal.id
    }

    /** null = any region. */
    fun selectRegion(region: String?) {
        savedState[KEY_REGION] = region
    }

    fun clearFilters() {
        savedState[KEY_DIETS] = arrayListOf<String>()
        savedState[KEY_MEAL] = null
        savedState[KEY_REGION] = null
    }

    fun onQueryChange(text: String) {
        savedState[KEY_QUERY] = text
    }

    /** null = "All". Tapping the chip that is already selected goes back to "All". */
    fun selectCategory(category: String?) {
        savedState[KEY_CATEGORY] = if (category == categoryFlow.value) null else category
    }

    fun setAssumeStaples(value: Boolean) {
        viewModelScope.launch { saveAssumeStaples(value) }
    }

    /** The matcher's answer plus suggestions, computed together on a background thread,
     *  remembering which selection (in tap order) they were computed for. */
    data class MatchData(
        val selectedIds: List<String>,
        val outcome: MatchOutcome,
        val suggestions: List<Suggestion>,
    )

    /** Small bundle so the big combine() above stays readable. */
    data class SelectionInputs(
        val ingredients: List<Ingredient>,
        val query: String,
        val category: String?,
        val selectedIds: List<String>,
        val stapleChoices: StapleChoices = StapleChoices(),
    )

    companion object {
        private const val KEY_SELECTED = "selected_ids"
        private const val KEY_QUERY = "query"
        private const val KEY_CATEGORY = "category"
        private const val KEY_DIETS = "filter_diets"
        private const val KEY_MEAL = "filter_meal"
        private const val KEY_REGION = "filter_region"
        private const val KEY_GUIDE_NEXT = "guide_pressed_next"

        // Day 4 language step moves this into strings.xml.
        /** Tells Android how to build this ViewModel using the shared AppContainer. */
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as IngredientoApp).container
                val repository = container.recipeRepository
                val settings = container.settingsRepository
                KitchenViewModel(
                    ingredients = repository.observeIngredients(),
                    recipes = repository.observeRecipes(),
                    counts = repository.observeCounts(),
                    seedResult = container.seedResult,
                    assumeStaples = settings.assumeStaples,
                    saveAssumeStaples = settings::setAssumeStaples,
                    savedState = createSavedStateHandle(),
                    stapleChoices = settings.stapleChoices,
                    guideDone = settings.guideDone,
                    saveGuideDone = settings::setGuideDone,
                )
            }
        }

        /** Pure function (easy to test): turns raw inputs into what the screen draws. */
        fun buildState(
            inputs: SelectionInputs,
            status: DataStatus,
            assumeStaples: Boolean,
            readyCount: Int,
            almostCount: Int,
        ): KitchenUiState {
            val byId = inputs.ingredients.associateBy { it.id }
            return KitchenUiState(
                status = status,
                query = inputs.query,
                selectedCategory = inputs.category,
                visibleIngredients = IngredientSearch.filter(inputs.ingredients, inputs.query, inputs.category),
                // An id that no longer exists (e.g. deleted in Studio) is quietly dropped.
                selectedIds = inputs.selectedIds.filter { it in byId }.toSet(),
                selectedIngredients = inputs.selectedIds.mapNotNull { byId[it] },
                assumeStaples = assumeStaples,
                stapleNames = inputs.ingredients.filter(inputs.stapleChoices::isAtHome).map { it.name }.sorted(),
                readyCount = readyCount,
                almostCount = almostCount,
            )
        }

        /** Pure function (easy to test): seed result + counts -> loading / ready / error. */
        fun toStatus(seed: SeedResult?, counts: DataCounts): DataStatus = when {
            // Loading failed, but older data may still be there: show the error anyway.
            seed is SeedResult.Failed -> DataStatus.Error(seed.message)
            seed == null -> DataStatus.Loading
            counts.recipes == 0 -> DataStatus.Error(null)
            else -> DataStatus.Ready(counts.ingredients, counts.recipes)
        }
    }
}
