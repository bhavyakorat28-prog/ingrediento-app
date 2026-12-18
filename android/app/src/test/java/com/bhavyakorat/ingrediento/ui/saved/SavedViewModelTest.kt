package com.bhavyakorat.ingrediento.ui.saved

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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Tests the Saved tab: ♡ a recipe and it shows up; un-♡ it and it goes away. */
@OptIn(ExperimentalCoroutinesApi::class)
class SavedViewModelTest {

    private val potato = Ingredient("potato", "Potato", "Vegetables", "🥔")
    private val brinjal = Ingredient("brinjal", "Brinjal", "Vegetables", "🍆")
    private val salt = Ingredient("salt", "Salt", "Spices & Masala", "🧂", isStaple = true)
    private val ingredients = listOf(potato, brinjal, salt)

    private val alooBaingan = Recipe(
        id = "aloo-baingan", name = "Aloo Baingan", cookTimeMinutes = 35, servings = 3,
        ingredients = listOf(
            RecipeIngredient("potato", "2"),
            RecipeIngredient("brinjal", "2"),
            RecipeIngredient("salt", "to taste"),
        ),
    )
    private val jeeraAloo = Recipe(
        id = "jeera-aloo", name = "Jeera Aloo",
        ingredients = listOf(RecipeIngredient("potato", "3"), RecipeIngredient("salt", "to taste")),
    )

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun saved_cards_show_the_dish_without_kitchen_marks() {
        val cards = buildSavedCards(listOf(alooBaingan), ingredients)
        val card = cards.single()
        assertEquals("aloo-baingan", card.recipeId)
        assertEquals(35, card.cookTimeMinutes)
        // Picture = main ingredients, never the staple salt.
        assertEquals(listOf("potato", "brinjal"), card.collage.map { it.id })
        // Saved is not compared with your picks: no "Uses …", no "+ Missing".
        assertTrue(card.usedNames.isEmpty())
        assertTrue(card.missing.isEmpty())
    }

    /** The bug Bhavya found: ♡ on the recipe page must make the dish appear in Saved. */
    @Test
    fun hearting_a_recipe_adds_it_and_unhearting_removes_it() = runTest {
        // A pretend database: the recipes table. Favourites = rows with isFavorite = true,
        // exactly like the real "WHERE isFavorite = 1" query.
        val table = MutableStateFlow(listOf(alooBaingan, jeeraAloo))
        val favorites = table.map { all -> all.filter { it.isFavorite } }
        val vm = SavedViewModel(favorites, flowOf(ingredients))
        backgroundScope.launch { vm.uiState.collect {} } // someone is looking at the tab

        fun setHeart(id: String, on: Boolean) {
            table.value = table.value.map { if (it.id == id) it.copy(isFavorite = on) else it }
        }
        suspend fun savedIds() = (vm.uiState.first { it is SavedUiState.Ready } as SavedUiState.Ready)
            .cards.map { it.recipeId }

        assertEquals(emptyList<String>(), savedIds())          // "Nothing saved yet"
        setHeart("jeera-aloo", true)
        assertEquals(listOf("jeera-aloo"), savedIds())
        setHeart("aloo-baingan", true)
        assertEquals(listOf("aloo-baingan", "jeera-aloo"), savedIds())
        setHeart("jeera-aloo", false)
        assertEquals(listOf("aloo-baingan"), savedIds())
    }
}
