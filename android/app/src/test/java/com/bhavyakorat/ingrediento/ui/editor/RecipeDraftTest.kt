package com.bhavyakorat.ingrediento.ui.editor

import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.Recipe
import com.bhavyakorat.ingrediento.domain.model.RecipeIngredient
import com.bhavyakorat.ingrediento.domain.model.RecipeText
import com.bhavyakorat.ingrediento.domain.model.isMasalaOrBasic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Studio editor's form: load, edit, check, save, without losing translations. */
class RecipeDraftTest {

    private val staples = setOf("salt", "oil")

    private val alooBaingan = Recipe(
        id = "aloo-baingan",
        name = "Aloo Baingan",
        description = "Dry sabzi.",
        cookTimeMinutes = 35,
        servings = 3,
        tags = listOf("sabzi"),
        ingredients = listOf(
            RecipeIngredient("potato", "2 medium"),
            RecipeIngredient("brinjal", "2 medium"),
            RecipeIngredient("salt", "to taste"),
            RecipeIngredient("tomato", "1", isOptional = true),
        ),
        steps = listOf("Cut.", "Fry.", "Serve."),
        translations = mapOf(
            "hi" to RecipeText(
                name = "आलू बैंगन",
                quantities = mapOf("potato" to "2 मध्यम"),
                steps = listOf("काटें।", "तलें।", "परोसें।"),
            ),
            "gu" to RecipeText(name = "બટાકા રીંગણ"),
            "mr" to RecipeText(name = "बटाटा वांगी"),      // a language Studio doesn't edit: must survive
        ),
    )

    @Test
    fun open_and_save_without_changes_gives_back_the_same_recipe() {
        val draft = RecipeDraft.from(alooBaingan)
        assertTrue(draft.isBuiltIn)
        assertEquals(alooBaingan, draft.toRecipe("aloo-baingan"))
    }

    @Test
    fun moving_a_step_moves_its_translation_too() {
        val draft = RecipeDraft.from(alooBaingan)
        val fry = draft.steps[1].key
        val saved = draft.withStepMoved(fry, by = -1).toRecipe("aloo-baingan")

        assertEquals(listOf("Fry.", "Cut.", "Serve."), saved.steps)
        assertEquals(listOf("तलें।", "काटें।", "परोसें।"), saved.translations["hi"]!!.steps)
        // Moving the top step further up does nothing.
        assertEquals(draft, draft.withStepMoved(draft.steps.first().key, by = -1))
    }

    @Test
    fun blank_steps_are_dropped_with_their_translations_and_half_translations_are_kept() {
        val draft = RecipeDraft.from(alooBaingan.copy(translations = emptyMap()))
            .withStepAdded()                                   // an empty 4th step
        val newKey = draft.steps.last().key
        val edited = draft
            .withStepText(draft.steps[0].key, "gu", "કાપો.")    // only step 1 in Gujarati
            .withStepText(newKey, "gu", "ignored")             // English text empty -> dropped

        val saved = edited.toRecipe("aloo-baingan")
        assertEquals(3, saved.steps.size)
        assertEquals(listOf("કાપો.", "", ""), saved.translations["gu"]!!.steps)
    }

    @Test
    fun empty_translations_are_left_out() {
        val saved = RecipeDraft()
            .withName(ENGLISH, "  Masala Khichdi ")
            .withName("hi", "   ")
            .withIngredientAdded("rice")
            .withStepText(0, ENGLISH, "Cook.")
            .toRecipe("masala-khichdi")
        assertEquals("Masala Khichdi", saved.name)
        assertTrue(saved.translations.isEmpty())
        assertEquals(null, saved.cookTimeMinutes)                // never invented
    }

    @Test
    fun ingredients_add_once_edit_and_remove() {
        val draft = RecipeDraft()
            .withIngredientAdded("potato")
            .withIngredientAdded("potato")                       // twice = once
            .withQuantity("potato", ENGLISH, "2")
            .withQuantity("potato", "hi", "2 आलू")
            .withOptional("potato", true)
        assertEquals(listOf(DraftIngredient("potato", "2", true, mapOf("hi" to "2 आलू"))), draft.ingredients)
        assertTrue(draft.withIngredientRemoved("potato").ingredients.isEmpty())
    }

    @Test
    fun problems_explain_what_is_missing() {
        val empty = RecipeDraft()
        assertEquals(
            setOf(DraftProblem.NAME_MISSING, DraftProblem.NO_MAIN_INGREDIENT, DraftProblem.NO_STEPS),
            empty.problems(staples),
        )
        // Only staples, or only optional items, can't be matched -> still a problem.
        val onlySalt = empty.withIngredientAdded("salt").withIngredientAdded("tomato").withOptional("tomato", true)
        assertTrue(DraftProblem.NO_MAIN_INGREDIENT in onlySalt.problems(staples))

        val good = onlySalt.withName(ENGLISH, "Dal").withIngredientAdded("toor-dal").withStepText(0, ENGLISH, "Boil.")
        assertTrue(good.problems(staples).isEmpty())

        assertEquals(setOf(DraftProblem.BAD_COOK_TIME), good.copy(cookTime = "abc").problems(staples))
        assertEquals(setOf(DraftProblem.BAD_SERVINGS), good.copy(servings = "0").problems(staples))
        assertTrue(good.copy(cookTime = " 40 ", servings = "4").problems(staples).isEmpty())
    }

    @Test
    fun unsaved_changes_are_noticed_but_invisible_keys_are_not() {
        val original = RecipeDraft.from(alooBaingan)
        assertTrue(original.sameContentAs(original.withStepAdded().withStepRemoved(original.nextStepKey)))
        assertFalse(original.sameContentAs(original.withName(ENGLISH, "Aloo Baingan 2")))
        assertFalse(original.sameContentAs(original.copy(verified = true)))
    }

    @Test
    fun amount_chip_fills_english_hindi_and_gujarati() {
        val oneTsp = MASALA_QUANTITIES.first { it.english == "1 tsp" }
        val draft = RecipeDraft().withIngredientAdded("turmeric").withQuantityPreset("turmeric", oneTsp)
        val saved = draft.copy(name = "Test").toRecipe("test")

        assertEquals("1 tsp", saved.ingredients.single().quantity)
        assertEquals("1 छोटा चम्मच", saved.translations.getValue("hi").quantities["turmeric"])
        assertEquals("1 નાની ચમચી", saved.translations.getValue("gu").quantities["turmeric"])
    }

    @Test
    fun every_amount_chip_has_hindi_and_gujarati() {
        MASALA_QUANTITIES.forEach { preset ->
            assertEquals(preset.english, TRANSLATION_LANGUAGES.toSet(), preset.translations.keys)
            assertTrue(preset.english, preset.translations.values.all { it.isNotBlank() })
        }
    }

    @Test
    fun masala_moves_below_main_ingredients_keeping_each_order() {
        val draft = RecipeDraft()
            .withIngredientAdded("salt").withIngredientAdded("potato")
            .withIngredientAdded("oil").withIngredientAdded("onion")
        val ordered = draft.withMasalaLast { it in staples }
        assertEquals(listOf("potato", "onion", "salt", "oil"), ordered.ingredients.map { it.ingredientId })
    }

    @Test
    fun masala_or_basic_means_spice_or_staple() {
        assertTrue(Ingredient("salt", "Salt", "Spices & Masala", isStaple = true).isMasalaOrBasic)
        assertTrue(Ingredient("oil", "Oil", "Others", isStaple = true).isMasalaOrBasic)
        assertTrue(Ingredient("ajwain", "Ajwain", "Spices & Masala").isMasalaOrBasic)   // a spice, not a staple
        assertFalse(Ingredient("potato", "Potato", "Vegetables").isMasalaOrBasic)
        assertFalse(Ingredient("ghee", "Ghee", "Dairy").isMasalaOrBasic)
    }
}
