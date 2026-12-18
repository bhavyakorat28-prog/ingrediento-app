package com.bhavyakorat.ingrediento.domain

import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.IngredientText
import com.bhavyakorat.ingrediento.domain.model.Recipe
import com.bhavyakorat.ingrediento.domain.model.RecipeIngredient
import com.bhavyakorat.ingrediento.domain.model.RecipeText
import com.bhavyakorat.ingrediento.domain.model.inLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** Picking the Hindi / Gujarati text, with English as the safety net. */
class TranslationsTest {

    private val potato = Ingredient(
        "potato", "Potato", "Vegetables", "🥔", aliases = listOf("aloo"),
        translations = mapOf("hi" to IngredientText("आलू"), "gu" to IngredientText("બટાકા", listOf("બટેટા"))),
    )

    private val recipe = Recipe(
        id = "jeera-aloo", name = "Jeera Aloo", description = "Quick potato fry.",
        ingredients = listOf(RecipeIngredient("potato", "3 medium"), RecipeIngredient("salt", "to taste")),
        steps = listOf("Heat oil.", "Add potato."),
        translations = mapOf(
            "hi" to RecipeText(
                name = "जीरा आलू", description = "झटपट आलू।",
                quantities = mapOf("potato" to "3 मध्यम"), // salt left out on purpose
                steps = listOf("तेल गरम करें।", "आलू डालें।"),
            ),
            "gu" to RecipeText(name = "જીરા આલુ", steps = listOf("તેલ ગરમ કરો.")), // only 1 of 2 steps
        ),
    )

    @Test
    fun ingredient_name_changes_and_old_names_stay_searchable() {
        val hi = potato.inLanguage("hi")
        assertEquals("आलू", hi.name)
        assertEquals(listOf("aloo", "Potato"), hi.aliases) // typing "potato" or "aloo" still finds it
        assertEquals(listOf("aloo", "Potato", "બટેટા"), potato.inLanguage("gu").aliases)
        assertEquals("potato", hi.id) // ids never change: matching and favourites are safe
    }

    @Test
    fun english_or_unknown_language_changes_nothing() {
        assertSame(potato, potato.inLanguage("en"))
        assertSame(recipe, recipe.inLanguage("fr"))
    }

    @Test
    fun recipe_text_changes_and_missing_pieces_stay_english() {
        val hi = recipe.inLanguage("hi")
        assertEquals("जीरा आलू", hi.name)
        assertEquals("झटपट आलू।", hi.description)
        assertEquals(listOf("3 मध्यम", "to taste"), hi.ingredients.map { it.quantity })
        assertEquals(listOf("तेल गरम करें।", "आलू डालें।"), hi.steps)
    }

    @Test
    fun half_translated_steps_are_not_mixed_in() {
        val gu = recipe.inLanguage("gu")
        assertEquals("જીરા આલુ", gu.name)
        assertEquals("Quick potato fry.", gu.description) // no Gujarati description -> English
        assertEquals(recipe.steps, gu.steps) // 1 step for a 2-step recipe -> all English, never a mix
    }

    @Test
    fun hindi_search_keeps_vowel_signs() {
        assertEquals("आलू", IngredientSearch.normalize("आलू"))
        assertEquals("બટાકા", IngredientSearch.normalize("બટાકા "))
        val hindiList = listOf(potato.inLanguage("hi"), Ingredient("onion", "प्याज़", "Vegetables"))
        assertEquals(listOf("potato"), IngredientSearch.filter(hindiList, "आलू", null).map { it.id })
        assertEquals(listOf("potato"), IngredientSearch.filter(hindiList, "potato", null).map { it.id })
    }
}
