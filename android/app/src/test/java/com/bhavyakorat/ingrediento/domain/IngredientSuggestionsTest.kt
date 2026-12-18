package com.bhavyakorat.ingrediento.domain

import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.Recipe
import com.bhavyakorat.ingrediento.domain.model.RecipeIngredient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for IngredientSuggestions ("Try adding onion: 2 dishes"). */
class IngredientSuggestionsTest {

    private fun ing(id: String, staple: Boolean = false) = Ingredient(id, id.replaceFirstChar { it.uppercase() }, "Vegetables", isStaple = staple)
    private fun recipe(id: String, vararg required: String) =
        Recipe(id = id, name = id, ingredients = required.map { RecipeIngredient(it) })

    private val ingredients = listOf("paneer", "peas", "tomato", "onion", "rice", "dal", "garlic", "ginger").map { ing(it) } +
        ing("salt", staple = true)
    private val stapleIds = setOf("salt")

    // Each dish needs 4 things, so picking only "paneer" gives nothing (3 missing > MAX_MISSING).
    private val recipes = listOf(
        recipe("matar-paneer", "paneer", "peas", "tomato", "onion", "salt"),
        recipe("paneer-bhurji", "paneer", "tomato", "onion", "garlic", "salt"),
        recipe("dal-rice", "dal", "rice", "garlic", "ginger", "salt"),
    )

    private fun suggest(selected: Set<String>, staples: Boolean = true) =
        IngredientSuggestions.suggest(recipes, ingredients, selected, stapleIds, staples)

    @Test
    fun suggests_the_ingredient_that_fits_your_picks_first() {
        // paneer alone: no dish. Adding tomato OR onion brings both paneer dishes within 2 missing.
        val result = suggest(setOf("paneer"))
        assertEquals(listOf("Onion", "Tomato"), result.take(2).map { it.ingredient.name })
        assertEquals(2, result[0].dishCount)
    }

    @Test
    fun never_suggests_something_already_picked_or_a_staple_you_have() {
        val ids = suggest(setOf("paneer")).map { it.ingredient.id }
        assertTrue("paneer" !in ids)
        assertTrue("salt" !in ids)
    }

    @Test
    fun at_most_three_and_none_that_unlock_nothing() {
        val result = suggest(setOf("paneer"))
        assertTrue(result.size <= 3)
        assertTrue(result.all { it.dishCount > 0 })
    }

    @Test
    fun nothing_picked_means_no_suggestions() {
        assertTrue(suggest(emptySet()).isEmpty())
    }
}
