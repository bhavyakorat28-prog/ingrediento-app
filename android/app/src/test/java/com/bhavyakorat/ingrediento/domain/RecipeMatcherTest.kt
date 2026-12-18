package com.bhavyakorat.ingrediento.domain

import com.bhavyakorat.ingrediento.domain.model.Recipe
import com.bhavyakorat.ingrediento.domain.model.RecipeIngredient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/*
 * Tests for RecipeMatcher. Each test builds tiny fake recipes and checks the answer.
 * Run: gradlew.bat testDebugUnitTest
 */
class RecipeMatcherTest {

    // ---- helpers to build fake data quickly -------------------------------------------
    private fun req(id: String) = RecipeIngredient(id)
    private fun opt(id: String) = RecipeIngredient(id, isOptional = true)
    private fun recipe(id: String, name: String, vararg items: RecipeIngredient) =
        Recipe(id = id, name = name, ingredients = items.toList())

    private val staples = setOf("salt", "oil", "turmeric", "cumin-seeds")

    /** The golden recipe, exactly as in recipes.json (required vs optional). */
    private val alooBaingan = recipe(
        "aloo-baingan", "Aloo Baingan",
        req("potato"), req("brinjal"), req("onion"),
        opt("tomato"), opt("green-chilli"),
        req("oil"), req("cumin-seeds"), req("turmeric"), req("salt"),
        opt("coriander-leaves"),
    )

    private fun match(
        recipes: List<Recipe>,
        selected: Set<String>,
        assumeStaples: Boolean = true,
    ) = RecipeMatcher.match(recipes, selected, staples, assumeStaples)

    // ---- the golden test --------------------------------------------------------------
    @Test
    fun golden_potato_brinjal_onion_makes_aloo_baingan_ready() {
        val result = match(listOf(alooBaingan), setOf("potato", "brinjal", "onion"))
        assertEquals(listOf("aloo-baingan"), result.ready.map { it.recipe.id })
        assertTrue(result.almost.isEmpty())
        // Staples are assumed, never shown as "used".
        assertEquals(listOf("potato", "brinjal", "onion"), result.ready[0].usedIngredientIds)
        assertTrue(result.ready[0].missingIngredientIds.isEmpty())
    }

    // ---- simple edge cases ------------------------------------------------------------
    @Test
    fun nothing_selected_gives_nothing() {
        val result = match(listOf(alooBaingan), emptySet())
        assertTrue(result.ready.isEmpty())
        assertTrue(result.almost.isEmpty())
    }

    @Test
    fun unrelated_ingredients_give_no_match() {
        val result = match(listOf(alooBaingan), setOf("paneer", "spinach"))
        assertTrue(result.ready.isEmpty())
        assertTrue(result.almost.isEmpty())
    }

    @Test
    fun tapping_a_staple_yourself_counts_as_used() {
        // Staples are never "used" automatically, but if the user taps one it counts.
        val saltOnly = recipe("salty", "Salty", req("salt"))
        val result = match(listOf(saltOnly), setOf("salt"))
        assertEquals(1, result.ready.size)
    }

    @Test
    fun assumed_staples_alone_never_make_a_dish() {
        // Staples are assumed, but one unrelated tap must not pull in every recipe that has salt.
        val result = match(listOf(alooBaingan), setOf("paneer"))
        assertTrue(result.ready.isEmpty() && result.almost.isEmpty())
    }

    // ---- missing ingredients ----------------------------------------------------------
    @Test
    fun one_missing_required_is_almost() {
        val result = match(listOf(alooBaingan), setOf("potato", "brinjal"))
        assertTrue(result.ready.isEmpty())
        assertEquals(1, result.almost.size)
        assertEquals(listOf("onion"), result.almost[0].missingIngredientIds)
    }

    @Test
    fun two_missing_is_still_almost() {
        val result = match(listOf(alooBaingan), setOf("potato"))
        assertEquals(1, result.almost.size)
        assertEquals(listOf("brinjal", "onion"), result.almost[0].missingIngredientIds)
    }

    @Test
    fun three_missing_is_skipped() {
        val r = recipe("r", "R", req("a"), req("b"), req("c"), req("d"))
        val result = match(listOf(r), setOf("a"))
        assertTrue(result.ready.isEmpty() && result.almost.isEmpty())
    }

    // ---- staples on / off -------------------------------------------------------------
    @Test
    fun staples_off_makes_staples_required() {
        val result = match(
            listOf(alooBaingan), setOf("potato", "brinjal", "onion"), assumeStaples = false,
        )
        assertTrue(result.ready.isEmpty())
        // oil, cumin-seeds, turmeric, salt = 4 missing > MAX_MISSING -> not even "almost"
        assertTrue(result.almost.isEmpty())
    }

    @Test
    fun staples_off_with_two_missing_staples_is_almost() {
        val r = recipe("r", "R", req("potato"), req("salt"), req("oil"))
        val result = match(listOf(r), setOf("potato"), assumeStaples = false)
        assertEquals(listOf("salt", "oil"), result.almost[0].missingIngredientIds)
    }

    // ---- optional ingredients ---------------------------------------------------------
    @Test
    fun optional_ingredients_are_never_required() {
        val r = recipe("r", "R", req("potato"), opt("tomato"), opt("cream"), opt("saffron"), opt("kewra"))
        val result = match(listOf(r), setOf("potato"))
        assertEquals(1, result.ready.size)
        assertTrue(result.ready[0].missingIngredientIds.isEmpty())
    }

    @Test
    fun selecting_only_an_optional_ingredient_does_not_count_as_used() {
        val r = recipe("r", "R", req("potato"), opt("tomato"))
        val result = match(listOf(r), setOf("tomato"))
        assertTrue(result.ready.isEmpty() && result.almost.isEmpty())
    }

    // ---- sorting ----------------------------------------------------------------------
    @Test
    fun ready_sorted_by_most_used_then_focus_then_name() {
        val two = recipe("two", "Zeta", req("a"), req("b"))
        val oneFocused = recipe("one-focused", "Beta", req("a"))
        val oneBroad = recipe("one-broad", "Alpha", req("a"), req("salt"))   // salt is a staple
        val oneBroad2 = recipe("one-broad2", "Gamma", req("a"), req("oil"))
        val result = match(listOf(oneBroad2, oneBroad, oneFocused, two), setOf("a", "b"))
        // "Zeta" uses 2 of the user's picks -> first.
        // Then the 1-pick recipes: focused (1 of 1 required) before broad (1 of 2); broad ones A-Z.
        assertEquals(
            listOf("two", "one-focused", "one-broad", "one-broad2"),
            result.ready.map { it.recipe.id },
        )
    }

    @Test
    fun almost_sorted_by_fewest_missing_then_most_used_then_name() {
        val missing2 = recipe("m2", "A", req("a"), req("x"), req("y"))
        val missing1b = recipe("m1b", "B", req("a"), req("x"))
        val missing1a = recipe("m1a", "C", req("a"), req("b"), req("x"))   // uses 2 picks
        val result = match(listOf(missing2, missing1b, missing1a), setOf("a", "b"))
        assertEquals(listOf("m1a", "m1b", "m2"), result.almost.map { it.recipe.id })
    }

    @Test
    fun duplicate_ingredient_in_a_recipe_counts_once() {
        val r = recipe("r", "R", req("potato"), req("potato"), req("onion"))
        val result = match(listOf(r), setOf("potato"))
        assertEquals(listOf("potato"), result.almost[0].usedIngredientIds)
        assertEquals(listOf("onion"), result.almost[0].missingIngredientIds)
    }

    @Test
    fun max_missing_is_two() {
        // If you change MAX_MISSING on purpose, update this test too.
        assertEquals(2, MAX_MISSING)
    }

    @Test
    fun ready_and_almost_are_split_correctly() {
        val ready = recipe("ready", "Ready", req("a"))
        val almost = recipe("almost", "Almost", req("a"), req("b"))
        val result = match(listOf(ready, almost), setOf("a"))
        assertEquals(listOf("ready"), result.ready.map { it.recipe.id })
        assertEquals(listOf("almost"), result.almost.map { it.recipe.id })
    }
}
