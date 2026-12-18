package com.bhavyakorat.ingrediento.ui.detail

import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.Recipe
import com.bhavyakorat.ingrediento.domain.model.RecipeIngredient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Tests the Recipe Detail page: ✓ have / ○ missing / optional marking, and the ♡ button. */
@OptIn(ExperimentalCoroutinesApi::class)
class RecipeDetailTest {

    private val potato = Ingredient("potato", "Potato", "Vegetables", "🥔")
    private val brinjal = Ingredient("brinjal", "Brinjal", "Vegetables", "🍆")
    private val onion = Ingredient("onion", "Onion", "Vegetables", "🧅")
    private val tomato = Ingredient("tomato", "Tomato", "Vegetables", "🍅")
    private val salt = Ingredient("salt", "Salt", "Spices & Masala", "🧂", isStaple = true)
    private val ingredients = listOf(potato, brinjal, onion, tomato, salt)

    private val alooBaingan = Recipe(
        id = "aloo-baingan", name = "Aloo Baingan", cookTimeMinutes = 35, servings = 3,
        ingredients = listOf(
            RecipeIngredient("potato", "2 medium, cubed"),
            RecipeIngredient("brinjal", "2 medium, cubed"),
            RecipeIngredient("onion", "1 large, chopped"),
            RecipeIngredient("tomato", "1, chopped", isOptional = true),
            RecipeIngredient("salt", "to taste"),
        ),
        steps = listOf("Heat oil.", "Add everything.", "Cook covered."),
    )

    private fun rowsHave(detail: RecipeDetail) = detail.ingredients.associate { it.ingredient.id to it.have }

    @Test
    fun golden_flow_has_everything() {
        val d = buildDetail(alooBaingan, ingredients, listOf("potato", "brinjal", "onion"), assumeStaples = true)
        assertTrue(d.checking)
        assertTrue(d.missing.isEmpty())
        // Salt counts as "have" (staples on). Tomato is optional: not had, but never missing.
        assertEquals(mapOf("potato" to true, "brinjal" to true, "onion" to true, "tomato" to false, "salt" to true), rowsHave(d))
        assertEquals("2 medium, cubed", d.ingredients.first().quantity)
        assertEquals(3, d.steps.size)
    }

    @Test
    fun missing_lists_required_only_and_staples_off_counts_salt() {
        val d = buildDetail(alooBaingan, ingredients, listOf("potato"), assumeStaples = false)
        assertEquals(listOf("brinjal", "onion", "salt"), d.missing.map { it.id })
    }

    @Test
    fun built_in_recipes_are_marked_so_edit_asks_first() {
        assertTrue(buildDetail(alooBaingan, ingredients, emptyList(), true).isBuiltIn)
        assertFalse(buildDetail(alooBaingan.copy(isUserCreated = true), ingredients, emptyList(), true).isBuiltIn)
    }

    @Test
    fun no_picks_means_no_marking() {
        val d = buildDetail(alooBaingan, ingredients, emptyList(), assumeStaples = true)
        assertFalse(d.checking)
        assertTrue(d.ingredients.all { it.have == null })
        assertTrue(d.missing.isEmpty())
        // Picture still shows the dish's main items, not salt.
        assertEquals(listOf("potato", "brinjal", "onion"), d.collage.map { it.id })
    }

    @Test
    fun picks_not_in_the_recipe_dont_go_in_the_picture() {
        val d = buildDetail(alooBaingan, ingredients + Ingredient("milk", "Milk", "Dairy", "🥛"), listOf("milk", "onion"), true)
        assertEquals("onion", d.collage.first().id)
        assertTrue(d.collage.none { it.id == "milk" })
    }

    // ── ViewModel ────────────────────────────────────────────────────────────────────

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun heart_saves_and_page_updates_live() = runTest {
        // A fake "database": one recipe whose favourite flag we can change.
        val favorite = MutableStateFlow(false)
        val recipeFlow = favorite.map { alooBaingan.copy(isFavorite = it) }
        val vm = RecipeDetailViewModel(recipeFlow, flowOf(ingredients), flowOf(true), listOf("potato")) {
            favorite.value = it
        }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        val before = vm.uiState.first { it is RecipeDetailUiState.Ready } as RecipeDetailUiState.Ready
        assertFalse(before.detail.isFavorite)

        vm.toggleFavorite()
        val after = vm.uiState.first { (it as? RecipeDetailUiState.Ready)?.detail?.isFavorite == true }
        assertTrue((after as RecipeDetailUiState.Ready).detail.isFavorite)

        vm.toggleFavorite()
        assertFalse(favorite.value)
    }

    @Test
    fun deleted_recipe_shows_not_found() = runTest {
        val vm = RecipeDetailViewModel(flowOf(null), flowOf(ingredients), flowOf(true), emptyList()) {}
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        assertEquals(RecipeDetailUiState.NotFound, vm.uiState.first { it != RecipeDetailUiState.Loading })
        vm.toggleFavorite() // does nothing, doesn't crash
        assertNull((vm.uiState.value as? RecipeDetailUiState.Ready))
    }
}
