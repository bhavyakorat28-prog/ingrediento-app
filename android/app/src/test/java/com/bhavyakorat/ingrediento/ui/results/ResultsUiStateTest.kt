package com.bhavyakorat.ingrediento.ui.results

import com.bhavyakorat.ingrediento.domain.Diet
import com.bhavyakorat.ingrediento.domain.RecipeMatcher
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.MatchOutcome
import com.bhavyakorat.ingrediento.domain.model.MealType
import com.bhavyakorat.ingrediento.domain.model.Recipe
import com.bhavyakorat.ingrediento.domain.model.RecipeIngredient
import com.bhavyakorat.ingrediento.ui.kitchen.DataStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests buildResults(): matcher answer -> the cards the Results screen draws. */
class ResultsUiStateTest {

    private val potato = Ingredient("potato", "Potato", "Vegetables", "🥔")
    private val brinjal = Ingredient("brinjal", "Brinjal", "Vegetables", "🍆")
    private val onion = Ingredient("onion", "Onion", "Vegetables", "🧅")
    private val tomato = Ingredient("tomato", "Tomato", "Vegetables", "🍅")
    private val salt = Ingredient("salt", "Salt", "Spices & Masala", "🧂", isStaple = true)
    private val ingredients = listOf(potato, brinjal, onion, tomato, salt)
    private val ready = DataStatus.Ready(5, 2)

    private val alooBaingan = Recipe(
        id = "aloo-baingan", name = "Aloo Baingan", cookTimeMinutes = 35, servings = 3,
        ingredients = listOf("salt", "potato", "brinjal", "onion").map { RecipeIngredient(it) } +
            RecipeIngredient("tomato", isOptional = true),
    )
    private val alooTamatar = Recipe(
        id = "aloo-tamatar", name = "Aloo Tamatar",
        ingredients = listOf("potato", "tomato", "salt").map { RecipeIngredient(it) },
    )

    private fun results(selected: List<String>): ResultsUiState {
        val outcome = RecipeMatcher.match(listOf(alooBaingan, alooTamatar), selected.toSet(), setOf("salt"), true)
        return buildResults(ready, selected, ingredients, outcome, emptyList())
    }

    @Test
    fun golden_flow_card_is_ready_with_your_picks() {
        val state = results(listOf("potato", "brinjal", "onion"))
        val card = state.ready.single()
        assertEquals("Aloo Baingan", card.name)
        assertEquals(listOf("Potato", "Brinjal", "Onion"), card.usedNames)
        assertTrue(card.missing.isEmpty())
        assertEquals(35, card.cookTimeMinutes)
        // The picture shows your picks, never the salt.
        assertEquals(listOf("potato", "brinjal", "onion"), card.collage.map { it.id })
        // Aloo Tamatar only needs tomato: Almost there, "+ Tomato".
        assertEquals(listOf("Tomato"), state.almost.single().missing.map { it.name })
        assertFalse(state.showNoDishes)
    }

    @Test
    fun collage_fills_up_with_the_recipes_other_main_items() {
        val card = results(listOf("potato")).almost.first { it.recipeId == "aloo-baingan" }
        assertEquals(listOf("potato", "brinjal", "onion"), card.collage.map { it.id })
    }

    @Test
    fun collage_skips_staples_and_uses_optional_emoji_items() {
        val oil = Ingredient("oil", "Cooking Oil", "Others", null, isStaple = true)
        val cumin = Ingredient("cumin-seeds", "Cumin Seeds", "Spices & Masala", null, isStaple = true)
        val chilli = Ingredient("green-chilli", "Green Chilli", "Vegetables", "🌶️")
        val jeeraAloo = Recipe(
            id = "jeera-aloo", name = "Jeera Aloo",
            ingredients = listOf(RecipeIngredient("potato"), RecipeIngredient("oil"), RecipeIngredient("cumin-seeds"),
                RecipeIngredient("green-chilli", isOptional = true)),
        )
        val outcome = RecipeMatcher.match(listOf(jeeraAloo), setOf("potato"), setOf("oil", "cumin-seeds"), true)
        val card = buildResults(ready, listOf("potato"), ingredients + listOf(oil, cumin, chilli), outcome, emptyList())
            .ready.single()
        assertEquals(listOf("potato", "green-chilli"), card.collage.map { it.id })
    }

    // ---- filter chips -------------------------------------------------------------------------

    /** Ten potato dishes: d1 Gujarati breakfast with onion, d2 Keralan snack with paneer, the rest plain. */
    private val paneer = Ingredient("paneer", "Paneer", "Dairy")
    private val many = (1..10).map { i ->
        Recipe(
            id = "d$i", name = "Dish $i",
            ingredients = listOfNotNull("potato", "onion".takeIf { i == 1 }, "paneer".takeIf { i == 2 }).map { RecipeIngredient(it) },
            regions = listOf(if (i == 1) "Gujarat" else if (i == 2) "Kerala" else "Pan-India"),
            mealTypes = listOf(if (i == 1) "breakfast" else if (i == 2) "snack" else "main"),
        )
    }

    private fun filtered(filter: ResultsFilter, recipes: List<Recipe> = many): ResultsUiState {
        val outcome = RecipeMatcher.match(recipes, setOf("potato"), emptySet(), true)
        return buildResults(ready, listOf("potato"), ingredients + paneer, outcome, emptyList(), filter)
    }

    @Test
    fun filters_pick_the_right_dishes_and_work_together() {
        fun ids(f: ResultsFilter) = filtered(f).let { s -> (s.ready + s.almost).map { it.recipeId } }
        assertEquals(10, ids(ResultsFilter()).size)
        assertEquals(listOf("d1"), ids(ResultsFilter(meal = MealType.BREAKFAST)))
        assertEquals(listOf("d1"), ids(ResultsFilter(region = "West India")))          // Gujarat is in West India
        assertFalse("d2" in ids(ResultsFilter(diets = setOf(Diet.VEGAN))))               // paneer
        assertFalse("d1" in ids(ResultsFilter(diets = setOf(Diet.NO_ONION_GARLIC))))     // onion
        assertTrue(ids(ResultsFilter(diets = setOf(Diet.NO_ONION_GARLIC), meal = MealType.BREAKFAST)).isEmpty())
    }

    @Test
    fun only_useful_chips_are_shown() {
        assertNull("a short list needs no filters", filtered(ResultsFilter(), many.take(3)).filterOptions)
        val options = filtered(ResultsFilter()).filterOptions!!
        assertEquals(listOf(Diet.VEGAN, Diet.NO_ONION_GARLIC), options.diets)            // all are veg: no Veg chip
        assertEquals(listOf(MealType.BREAKFAST, MealType.MAIN, MealType.SNACK), options.meals)
        assertEquals(listOf("Pan-India", "West India", "South India", "Gujarat", "Kerala"), options.regions)
    }

    @Test
    fun everything_filtered_out_is_not_the_same_as_no_dishes() {
        val state = filtered(ResultsFilter(region = "Assam"))
        assertTrue(state.showAllFilteredOut)
        assertFalse(state.showNoDishes)
        assertEquals(10, state.hiddenByFilter)
        assertTrue("the chip stays, so you can switch it off", "Assam" in state.filterOptions!!.regions)
    }

    @Test
    fun chips_keep_tap_order() {
        val state = results(listOf("onion", "potato"))
        assertEquals(listOf("onion", "potato"), state.selected.map { it.id })
    }

    @Test
    fun empty_states() {
        val none = buildResults(ready, emptyList(), ingredients, MatchOutcome(emptyList(), emptyList()), emptyList())
        assertTrue(none.showNoSelection)
        assertFalse(none.showNoDishes)

        val noDishes = buildResults(ready, listOf("tomato"), ingredients, MatchOutcome(emptyList(), emptyList()), emptyList())
        assertTrue(noDishes.showNoDishes)
        assertFalse(noDishes.showNoSelection)

        // While loading, neither empty state flashes on screen.
        val loading = buildResults(DataStatus.Loading, emptyList(), ingredients, MatchOutcome(emptyList(), emptyList()), emptyList())
        assertFalse(loading.showNoSelection)
    }
}
