package com.bhavyakorat.ingrediento.ui.editor

import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.Recipe
import com.bhavyakorat.ingrediento.domain.model.RecipeIngredient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The editor screen's brain, with a fake database (a map). */
@OptIn(ExperimentalCoroutinesApi::class)
class RecipeEditorViewModelTest {

    private val ingredients = listOf(
        Ingredient("potato", "Potato", "Vegetables", "🥔"),
        Ingredient("salt", "Salt", "Spices & Masala", "🧂", isStaple = true),
    )
    private val stored = mutableMapOf(
        "jeera-aloo" to Recipe(
            id = "jeera-aloo", name = "Jeera Aloo",
            ingredients = listOf(RecipeIngredient("potato", "3")), steps = listOf("Fry."),
        ),
    )
    private var failSaving = false

    private fun viewModel(id: String?) = RecipeEditorViewModel(
        recipeId = id,
        load = { stored[it] },
        newId = { name -> name.lowercase().replace(" ", "-") },
        save = { recipe -> if (failSaving) error("disk full") else stored[recipe.id] = recipe },
        delete = { id -> stored.remove(id) != null },
        ingredients = flowOf(ingredients),
    )

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun editing_an_existing_recipe_saves_it_under_the_same_id() {
        val vm = viewModel("jeera-aloo")
        assertFalse(vm.uiState.value.loading)
        assertFalse(vm.uiState.value.isNew)
        assertFalse(vm.uiState.value.hasChanges)

        vm.edit { it.withDescription(ENGLISH, "Quick and easy.") }
        assertTrue(vm.uiState.value.hasChanges)
        vm.save()

        assertTrue(vm.uiState.value.saved)
        assertEquals("Quick and easy.", stored.getValue("jeera-aloo").description)
        assertEquals(1, stored.size)
    }

    @Test
    fun a_new_recipe_shows_problems_only_after_save_then_gets_an_id() {
        val vm = viewModel(null)
        assertTrue(vm.uiState.value.isNew)
        assertFalse(vm.uiState.value.showProblems)        // not shouting at an empty form

        vm.setLanguage("hi")
        vm.save()
        assertTrue(vm.uiState.value.showProblems)
        assertEquals(ENGLISH, vm.uiState.value.language)   // jumps back to the English fields
        assertFalse(vm.uiState.value.saved)

        vm.edit { it.withName(ENGLISH, "Masala Aloo").withIngredientAdded("potato").withStepText(0, ENGLISH, "Cook.") }
        assertTrue(vm.uiState.value.problems.isEmpty())
        vm.save()

        assertTrue(vm.uiState.value.saved)
        assertEquals("Masala Aloo", stored.getValue("masala-aloo").name)
    }

    @Test
    fun only_salt_is_not_enough_because_staples_dont_count() {
        val vm = viewModel(null)
        vm.edit { it.withName(ENGLISH, "Salt water").withIngredientAdded("salt").withStepText(0, ENGLISH, "Mix.") }
        assertEquals(setOf(DraftProblem.NO_MAIN_INGREDIENT), vm.uiState.value.problems)
    }

    @Test
    fun a_failed_save_keeps_the_form_and_says_so() {
        failSaving = true
        val vm = viewModel("jeera-aloo")
        vm.edit { it.withName(ENGLISH, "Jeera Aloo 2") }
        vm.save()
        assertTrue(vm.uiState.value.saveFailed)
        assertFalse(vm.uiState.value.saved)
        assertEquals("Jeera Aloo 2", vm.uiState.value.draft.name)   // nothing typed is lost
    }

    @Test
    fun delete_removes_the_recipe_and_closes_even_with_unsaved_typing() {
        val vm = viewModel("jeera-aloo")
        assertTrue(vm.uiState.value.isBuiltIn)        // the dialog says "came with the app"
        vm.edit { it.withName(ENGLISH, "half typed") }

        vm.delete()

        assertTrue(vm.uiState.value.deleted)
        assertFalse("jeera-aloo" in stored)
        vm.save()                                      // too late: nothing is saved back
        assertFalse("jeera-aloo" in stored)
    }

    @Test
    fun a_new_recipe_has_nothing_to_delete() {
        val vm = viewModel(null)
        vm.delete()
        assertFalse(vm.uiState.value.deleted)
        assertEquals(1, stored.size)
    }

    @Test
    fun a_failed_delete_says_so_and_keeps_the_form() {
        stored.remove("jeera-aloo")
        val vm = RecipeEditorViewModel(
            recipeId = "jeera-aloo",
            load = { Recipe(id = it, name = "Jeera Aloo", isUserCreated = true, ingredients = listOf(RecipeIngredient("potato")), steps = listOf("Fry.")) },
            newId = { it },
            save = {},
            delete = { error("database locked") },
            ingredients = flowOf(ingredients),
        )
        assertFalse(vm.uiState.value.isBuiltIn)        // my own recipe
        vm.delete()
        assertTrue(vm.uiState.value.deleteFailed)
        assertFalse(vm.uiState.value.deleted)
    }

    @Test
    fun a_missing_recipe_shows_not_found() {
        assertTrue(viewModel("deleted-dish").uiState.value.notFound)
    }
}
