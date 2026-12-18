package com.bhavyakorat.ingrediento.ui.studio

import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.Recipe
import com.bhavyakorat.ingrediento.domain.model.RecipeIngredient
import com.bhavyakorat.ingrediento.domain.model.RecipeText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The Studio list: badges, filter chips, search (also in Hindi), live updates. */
@OptIn(ExperimentalCoroutinesApi::class)
class StudioListTest {

    private val potato = Ingredient("potato", "Potato", "Vegetables", "🥔")
    private val brinjal = Ingredient("brinjal", "Brinjal", "Vegetables", "🍆")
    private val salt = Ingredient("salt", "Salt", "Spices & Masala", "🧂", isStaple = true)
    private val ingredients = listOf(potato, brinjal, salt)

    private val builtIn = Recipe(
        id = "aloo-baingan", name = "Aloo Baingan",
        ingredients = listOf(RecipeIngredient("potato"), RecipeIngredient("brinjal"), RecipeIngredient("salt")),
        steps = listOf("Cut.", "Cook."),
        translations = mapOf("hi" to RecipeText(name = "आलू बैंगन")),
        aliases = listOf("Bataka Ringan"),
    )
    private val edited = Recipe(
        id = "jeera-aloo", name = "Jeera Aloo", verified = true, isUserModified = true,
        ingredients = listOf(RecipeIngredient("potato", "3 medium")), steps = listOf("Fry."),
    )
    private val mine = Recipe(
        id = "mummy-dal", name = "Mummy's Dal", isUserCreated = true,
        ingredients = listOf(RecipeIngredient("salt")), steps = listOf("Boil."),
    )
    private val all = listOf(builtIn, edited, mine)

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun rows_have_the_right_badges_and_counts() {
        val state = buildStudioList(all, ingredients, query = "", filter = StudioFilter.ALL)
        assertEquals(listOf("aloo-baingan", "jeera-aloo", "mummy-dal"), state.rows.map { it.recipeId })
        assertEquals(
            listOf(RecipeOrigin.BUILT_IN, RecipeOrigin.EDITED, RecipeOrigin.MINE),
            state.rows.map { it.origin },
        )
        val aloo = state.rows.first()
        assertEquals(3, aloo.ingredientCount)
        assertEquals(2, aloo.stepCount)
        assertEquals(listOf("potato", "brinjal"), aloo.collage.map { it.id })   // no staple in the picture
        assertEquals(
            mapOf(StudioFilter.ALL to 3, StudioFilter.MINE to 1, StudioFilter.EDITED to 1, StudioFilter.NO_AMOUNTS to 2),
            state.counts,
        )
    }

    @Test
    fun filter_chips_pick_the_right_recipes() {
        fun ids(f: StudioFilter) = buildStudioList(all, ingredients, "", f).rows.map { it.recipeId }
        assertEquals(listOf("mummy-dal"), ids(StudioFilter.MINE))
        assertEquals(listOf("jeera-aloo"), ids(StudioFilter.EDITED))
        assertEquals(listOf("aloo-baingan", "mummy-dal"), ids(StudioFilter.NO_AMOUNTS))
    }

    @Test
    fun search_finds_english_hindi_and_id_and_ignores_case() {
        fun ids(q: String) = buildStudioList(all, ingredients, q, StudioFilter.ALL).rows.map { it.recipeId }
        assertEquals(listOf("aloo-baingan", "jeera-aloo"), ids("ALOO"))
        assertEquals(listOf("aloo-baingan"), ids("आलू"))
        assertEquals("another name of the dish", listOf("aloo-baingan"), ids("ringan"))
        assertEquals(listOf("mummy-dal"), ids(" mummy-dal "))
        assertTrue(ids("pizza").isEmpty())
        // Search and filter together.
        assertEquals(listOf("jeera-aloo"), buildStudioList(all, ingredients, "aloo", StudioFilter.EDITED).rows.map { it.recipeId })
    }

    @Test
    fun viewModel_is_live_and_tapping_a_chip_twice_goes_back_to_all() = runTest {
        val recipes = MutableStateFlow(listOf(builtIn))
        val vm = StudioViewModel(recipes, flowOf(ingredients))
        assertEquals(1, vm.uiState.first { !it.loading }.rows.size)

        recipes.value = all                       // e.g. you saved a new recipe
        assertEquals(3, vm.uiState.value.rows.size)

        vm.onFilterSelect(StudioFilter.MINE)
        assertEquals(StudioFilter.MINE, vm.uiState.value.filter)
        vm.onFilterSelect(StudioFilter.MINE)      // same chip again
        assertEquals(StudioFilter.ALL, vm.uiState.value.filter)

        vm.onQueryChange("dal")
        assertEquals(listOf("mummy-dal"), vm.uiState.value.rows.map { it.recipeId })
    }
}
