package com.bhavyakorat.ingrediento.domain

import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.Recipe
import com.bhavyakorat.ingrediento.domain.model.RecipeIngredient
import com.bhavyakorat.ingrediento.ui.detail.buildDetail
import com.bhavyakorat.ingrediento.ui.settings.buildStaples
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests Settings -> "Always at home": your own ticks on top of the usual staples list. */
class StapleChoicesTest {

    private val potato = Ingredient("potato", "Potato", "Vegetables", "🥔", listOf("aloo"))
    private val brinjal = Ingredient("brinjal", "Brinjal", "Vegetables", "🍆")
    private val salt = Ingredient("salt", "Salt", "Spices & Masala", "🧂", isStaple = true)
    private val all = listOf(potato, brinjal, salt)
    private val dish = Recipe(
        id = "dish", name = "Dish",
        ingredients = listOf("potato", "brinjal", "salt").map { RecipeIngredient(it) },
        steps = listOf("Cook."),
    )

    private fun match(choices: StapleChoices) =
        RecipeMatcher.match(listOf(dish), setOf("brinjal"), choices.idsAtHome(all), assumeStaples = true)

    @Test
    fun no_choices_is_the_usual_list() {
        assertEquals(setOf("salt"), StapleChoices().idsAtHome(all))
    }

    @Test
    fun ticking_and_unticking_changes_the_list() {
        val mine = StapleChoices().with(potato, true).with(salt, false)
        assertEquals(setOf("potato"), mine.idsAtHome(all))
        assertFalse(mine.isUsualList)
    }

    @Test
    fun going_back_to_the_usual_answer_remembers_nothing() {
        val back = StapleChoices().with(potato, true).with(salt, false).with(potato, false).with(salt, true)
        assertTrue(back.isUsualList)
    }

    @Test
    fun an_added_staple_makes_a_dish_ready_and_a_removed_one_makes_it_missing() {
        assertEquals(listOf("potato"), match(StapleChoices()).almost.single().missingIngredientIds)
        assertEquals(1, match(StapleChoices().with(potato, true)).ready.size)
        assertEquals(listOf("potato", "salt"), match(StapleChoices().with(salt, false)).almost.single().missingIngredientIds)
    }

    /** The recipe page must say the same as the dish list. */
    @Test
    fun the_recipe_page_follows_your_list() {
        fun missing(c: StapleChoices) = buildDetail(dish, all, listOf("brinjal"), assumeStaples = true, stapleChoices = c).missing.map { it.id }
        assertEquals(listOf("potato"), missing(StapleChoices()))
        assertEquals(emptyList<String>(), missing(StapleChoices().with(potato, true)))
        assertEquals(listOf("potato", "salt"), missing(StapleChoices().with(salt, false)))
    }

    @Test
    fun the_page_shows_spices_first_and_counts_your_ticks() {
        val state = buildStaples(all, StapleChoices().with(potato, true), assumeStaples = true, query = "")
        assertEquals(listOf("Spices & Masala", "Vegetables"), state.groups.map { it.category })
        assertEquals(2, state.atHomeCount)
    }

    @Test
    fun search_finds_indian_names_and_the_count_stays() {
        val state = buildStaples(all, StapleChoices(), assumeStaples = true, query = "aloo")
        assertEquals(listOf("potato"), state.groups.single().rows.map { it.ingredient.id })
        assertEquals(1, state.atHomeCount)
        assertTrue(buildStaples(all, StapleChoices(), true, "pizza").groups.isEmpty())
    }
}
