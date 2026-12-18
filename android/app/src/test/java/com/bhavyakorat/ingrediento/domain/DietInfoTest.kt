package com.bhavyakorat.ingrediento.domain

import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.Recipe
import com.bhavyakorat.ingrediento.domain.model.RecipeIngredient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a dish contains, which diets it fits, its regions, and "has no amounts yet". */
class DietInfoTest {

    private val byId = listOf(
        Ingredient("potato", "Potato", "Vegetables"),
        Ingredient("onion", "Onion", "Vegetables"),
        Ingredient("wheat-flour", "Wheat Flour", "Grains & Flours"),
        Ingredient("ghee", "Ghee", "Dairy"),
        Ingredient("cashews", "Cashews", "Fruits & Nuts"),
        Ingredient("egg", "Egg", "Meat, Fish & Eggs"),
        Ingredient("mystery-mix", "Mystery Mix", "Others", isUserCreated = true),
    ).associateBy { it.id }

    private fun recipe(vararg required: String, optional: List<String> = emptyList(), isVeg: Boolean = true) = Recipe(
        id = "x", name = "X", isVeg = isVeg,
        ingredients = required.map { RecipeIngredient(it) } + optional.map { RecipeIngredient(it, isOptional = true) },
    )

    @Test
    fun contains_lists_required_and_marks_optional() {
        assertEquals(
            listOf(ContainsItem(Contains.MILK, optional = true), ContainsItem(Contains.GLUTEN, optional = false), ContainsItem(Contains.NUTS, optional = true)),
            DietInfo.contains(recipe("wheat-flour", optional = listOf("ghee", "cashews")), byId),
        )
        assertTrue(DietInfo.contains(recipe("potato"), byId).isEmpty())
    }

    @Test
    fun diets_look_at_the_required_ingredients() {
        assertEquals(setOf(Diet.VEG, Diet.VEGAN, Diet.NO_ONION_GARLIC), DietInfo.diets(recipe("potato", optional = listOf("ghee", "onion")), byId))
        assertEquals(setOf(Diet.VEG, Diet.NO_ONION_GARLIC), DietInfo.diets(recipe("potato", "ghee"), byId))
        assertEquals(setOf(Diet.VEG, Diet.VEGAN), DietInfo.diets(recipe("potato", "onion"), byId))
        assertEquals(setOf(Diet.NO_ONION_GARLIC), DietInfo.diets(recipe("egg", isVeg = false), byId))
    }

    @Test
    fun no_promises_about_an_ingredient_we_do_not_know() {
        assertEquals(setOf(Diet.VEG), DietInfo.diets(recipe("potato", "mystery-mix"), byId))
        assertEquals(setOf(Diet.VEG), DietInfo.diets(recipe("potato", "not-in-the-list"), byId))
    }

    @Test
    fun a_state_is_also_found_under_its_big_region() {
        assertEquals(setOf("Kerala", "South India"), Regions.withBigRegions(listOf("Kerala")))
        assertEquals(setOf("My Village"), Regions.withBigRegions(listOf("My Village")))
        assertEquals(listOf("North India", "South India", "Bengal", "Kerala"), Regions.sorted(listOf("Kerala", "South India", "Bengal", "North India")))
    }

    @Test
    fun salt_to_taste_alone_does_not_count_as_amounts() {
        val none = recipe("potato").copy(ingredients = listOf(RecipeIngredient("potato"), RecipeIngredient("salt", "to taste")))
        assertTrue(none.hasNoAmounts())
        assertFalse(none.copy(ingredients = none.ingredients + RecipeIngredient("onion", "1 large")).hasNoAmounts())
    }
}
