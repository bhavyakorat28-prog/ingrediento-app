package com.bhavyakorat.ingrediento.ui.kitchen

import androidx.lifecycle.SavedStateHandle
import com.bhavyakorat.ingrediento.data.DataCounts
import com.bhavyakorat.ingrediento.data.seed.SeedResult
import com.bhavyakorat.ingrediento.domain.StapleChoices
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.Recipe
import com.bhavyakorat.ingrediento.domain.model.RecipeIngredient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Tests the Kitchen screen's brain with FAKE data (no database, no phone).
 * Covers: tapping tiles, search, chips, the staples switch, the live dish count
 * (golden flow), and that the selection survives process death.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class KitchenViewModelTest {

    private val potato = Ingredient("potato", "Potato", "Vegetables", "🥔", listOf("aloo"))
    private val brinjal = Ingredient("brinjal", "Brinjal", "Vegetables", "🍆", listOf("baingan"))
    private val onion = Ingredient("onion", "Onion", "Vegetables", "🧅", listOf("pyaz"))
    private val milk = Ingredient("milk", "Milk", "Dairy", "🥛")
    private val salt = Ingredient("salt", "Salt", "Spices & Masala", "🧂", isStaple = true)
    private val ingredients = listOf(potato, brinjal, onion, milk, salt)

    private val alooBaingan = Recipe(
        id = "aloo-baingan",
        name = "Aloo Baingan",
        ingredients = listOf("potato", "brinjal", "onion", "salt").map { RecipeIngredient(it) },
        steps = listOf("Cook."),
    )

    private val staplesSaved = MutableStateFlow(true)
    private val stapleChoices = MutableStateFlow(StapleChoices())

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(saved: SavedStateHandle = SavedStateHandle()) = KitchenViewModel(
        ingredients = flowOf(ingredients),
        recipes = flowOf(listOf(alooBaingan)),
        counts = flowOf(DataCounts(ingredients.size, 1)),
        seedResult = flowOf(SeedResult.UpToDate),
        assumeStaples = staplesSaved,
        saveAssumeStaples = { staplesSaved.value = it },
        savedState = saved,
        stapleChoices = stapleChoices,
        computeDispatcher = Dispatchers.Main, // the test dispatcher (see setUp)
    )

    /** Keeps the state flow "watched" (like the screen does) while the test runs. */
    private fun kotlinx.coroutines.test.TestScope.watch(vm: KitchenViewModel) =
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

    @Test
    fun golden_flow_shows_one_ready_dish() = runTest {
        val vm = viewModel()
        watch(vm)
        listOf("potato", "brinjal", "onion").forEach(vm::toggleIngredient)

        val state = vm.uiState.first { it.readyCount == 1 }
        assertEquals(setOf("potato", "brinjal", "onion"), state.selectedIds)
        assertEquals(0, state.almostCount)
        // Bar avatars keep tap order.
        assertEquals(listOf("potato", "brinjal", "onion"), state.selectedIngredients.map { it.id })
    }

    /**
     * BUG-002: Find dishes -> Back -> pick more -> wait a few seconds -> Find dishes.
     * The Results screen must open with the NEW answer at once. Before the fix it first showed
     * the old dishes ("Almost there" only), and the list then hid "Ready to cook" above the top.
     */
    @Test
    fun results_are_fresh_when_reopened_after_a_break() = runTest {
        val vm = viewModel()
        watch(vm) // the Kitchen screen is open
        vm.toggleIngredient("brinjal")

        // Results opens (someone watches resultsState), shows Brinjal, then you press Back.
        val results = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.resultsState.collect {} }
        vm.resultsState.first { s -> s.selected.map { it.id } == listOf("brinjal") }
        results.cancel()

        advanceTimeBy(10_000) // 10 seconds on Kitchen
        vm.toggleIngredient("potato")
        vm.toggleIngredient("onion")
        runCurrent()

        // Results opens again: what it can draw RIGHT NOW must already be the new answer.
        val now = vm.resultsState.value
        assertEquals(listOf("brinjal", "potato", "onion"), now.selected.map { it.id })
        assertEquals(listOf("aloo-baingan"), now.ready.map { it.recipeId })
    }

    @Test
    fun staples_off_moves_dish_to_almost() = runTest {
        val vm = viewModel()
        watch(vm)
        listOf("potato", "brinjal", "onion").forEach(vm::toggleIngredient)
        vm.setAssumeStaples(false)

        val state = vm.uiState.first { !it.assumeStaples }
        assertEquals(0, state.readyCount)
        assertEquals(1, state.almostCount) // only salt missing
    }

    @Test
    fun tapping_twice_unselects_and_clear_empties() = runTest {
        val vm = viewModel()
        watch(vm)
        vm.toggleIngredient("potato")
        vm.toggleIngredient("onion")
        vm.toggleIngredient("potato")
        // first { } = wait for the new state (matching runs on a background thread).
        assertEquals(setOf("onion"), vm.uiState.first { it.selectedIds.size == 1 }.selectedIds)

        vm.clearSelection()
        assertTrue(vm.uiState.first { it.selectedIds.isEmpty() }.selectedIds.isEmpty())
    }

    @Test
    fun search_and_category_filter_tiles() = runTest {
        val vm = viewModel()
        watch(vm)
        vm.onQueryChange("baingan")
        assertEquals(listOf("brinjal"), vm.uiState.value.visibleIngredients.map { it.id })

        vm.onQueryChange("")
        vm.selectCategory("Dairy")
        assertEquals(listOf("milk"), vm.uiState.value.visibleIngredients.map { it.id })

        vm.selectCategory("Dairy") // same chip again -> back to All
        assertEquals(null, vm.uiState.value.selectedCategory)
        assertEquals(ingredients.size, vm.uiState.value.visibleIngredients.size)
    }

    @Test
    fun search_with_no_match_shows_empty_state() = runTest {
        val vm = viewModel()
        watch(vm)
        vm.onQueryChange("pizza")
        assertTrue(vm.uiState.value.showNoResults)
    }

    @Test
    fun selection_survives_process_death() = runTest {
        // Android keeps the SavedStateHandle's contents when it kills the app in the background.
        val saved = SavedStateHandle()
        val first = viewModel(saved)
        watch(first)
        first.toggleIngredient("potato")
        first.onQueryChange("al")

        // A brand-new ViewModel built from the same saved box = the app coming back.
        val restored = viewModel(saved)
        watch(restored)
        val state = restored.uiState.first { it.status is DataStatus.Ready }
        assertEquals(setOf("potato"), state.selectedIds)
        assertEquals("al", state.query)
    }

    @Test
    fun results_screen_shares_the_kitchen_selection() = runTest {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.resultsState.collect {} }
        listOf("potato", "brinjal", "onion").forEach(vm::toggleIngredient)

        val results = vm.resultsState.first { it.ready.isNotEmpty() }
        assertEquals("Aloo Baingan", results.ready.single().name)

        // Removing a chip on Results = un-ticking the tile in Kitchen.
        vm.toggleIngredient("onion")
        val after = vm.resultsState.first { it.selected.size == 2 }
        assertTrue(after.ready.isEmpty())
        assertEquals(listOf("Onion"), after.almost.single().missing.map { it.name })
    }

    @Test
    fun no_dishes_offers_suggestions_and_adding_one_works() = runTest {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.resultsState.collect {} }
        vm.toggleIngredient("milk") // no recipe uses milk

        val state = vm.resultsState.first { it.selected.isNotEmpty() && it.status is DataStatus.Ready }
        assertTrue(state.showNoDishes)
        // Adding any one of these brings Aloo Baingan to "almost" (2 missing). Ties go A-Z.
        assertEquals(listOf("brinjal", "onion", "potato"), state.suggestions.map { it.ingredient.id })

        vm.addIngredient("potato")
        vm.addIngredient("potato") // adding twice never removes it
        assertEquals(listOf("milk", "potato"), vm.resultsState.first { it.selected.size == 2 }.selected.map { it.id })
    }

    @Test
    fun deleted_ingredient_is_dropped_from_selection() {
        val state = KitchenViewModel.buildState(
            KitchenViewModel.SelectionInputs(ingredients, "", null, listOf("potato", "gone")),
            DataStatus.Ready(5, 1),
            assumeStaples = true,
            readyCount = 0,
            almostCount = 0,
        )
        assertEquals(setOf("potato"), state.selectedIds)
        assertEquals(listOf("Salt"), state.stapleNames)
        assertFalse(state.showNoResults)
    }

    /** Settings -> Always at home: the dish count and the ⓘ list follow your ticks at once. */
    @Test
    fun your_own_staples_list_changes_the_dishes() = runTest {
        val vm = viewModel()
        watch(vm)
        listOf("potato", "brinjal").forEach(vm::toggleIngredient)
        vm.uiState.first { it.readyCount == 0 && it.almostCount == 1 }

        stapleChoices.value = StapleChoices().with(onion, true)
        assertEquals(listOf("Onion", "Salt"), vm.uiState.first { it.readyCount == 1 }.stapleNames)
    }
}
