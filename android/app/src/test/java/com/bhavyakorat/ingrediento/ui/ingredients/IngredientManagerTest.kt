package com.bhavyakorat.ingrediento.ui.ingredients

import com.bhavyakorat.ingrediento.data.IngredientDeleteResult
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.IngredientText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The ingredient manager: form rules, the list, and the editor's brain (with a fake database). */
@OptIn(ExperimentalCoroutinesApi::class)
class IngredientManagerTest {

    private val potato = Ingredient(
        "potato", "Potato", "Vegetables", "🥔", aliases = listOf("aloo", "bataka"),
        translations = mapOf(
            "hi" to IngredientText("आलू", aliases = listOf("आलु")),
            "gu" to IngredientText("બટાકા"),
        ),
    )
    private val salt = Ingredient("salt", "Salt", "Spices & Masala", "🧂", isStaple = true, translations = mapOf("hi" to IngredientText("नमक")))
    private val kokum = Ingredient("kokum", "Kokum", "Others", isUserCreated = true)

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    // ---- IngredientDraft -------------------------------------------------------------

    @Test
    fun editing_keeps_extra_hindi_search_words_and_cleans_aliases() {
        val draft = IngredientDraft.from(potato).copy(aliases = " aloo,  bataka , aloo,", nameGu = "")
        val saved = draft.toIngredient("potato")
        assertEquals(listOf("aloo", "bataka"), saved.aliases)
        assertEquals(IngredientText("आलू", aliases = listOf("आलु")), saved.translations["hi"])   // kept
        assertFalse("gu" in saved.translations)                                                   // emptied
        assertEquals(potato, IngredientDraft.from(potato).toIngredient("potato"))                 // round trip
    }

    @Test
    fun problems_name_missing_or_already_used_and_long_emoji() {
        val all = listOf(potato, salt)
        assertEquals(setOf(IngredientProblem.NO_NAME), IngredientDraft(name = "  ").problems(all))
        assertEquals(setOf(IngredientProblem.NAME_TAKEN), IngredientDraft(name = " potato ").problems(all))
        assertTrue(IngredientDraft.from(potato).problems(all).isEmpty())   // its own name is fine
        assertEquals(setOf(IngredientProblem.EMOJI_TOO_LONG), IngredientDraft(name = "Kokum", emoji = "🥔🥔🥔🥔🥔🥔").problems(all))
        assertTrue(IngredientDraft(name = "Chef", emoji = "👨‍🍳").problems(all).isEmpty())   // one emoji made of 5 parts
    }

    // ---- list ------------------------------------------------------------------------

    @Test
    fun list_groups_by_category_and_search_finds_hindi_and_aliases() {
        val all = listOf(salt, kokum, potato)
        val grouped = buildIngredientList(all, "")
        assertEquals(listOf("Vegetables", "Spices & Masala", "Others"), grouped.groups.map { it.category })
        assertEquals("आलू · બટાકા", grouped.groups.first().rows.single().translatedNames)
        assertFalse(grouped.groups.first().rows.single().missingTranslation)
        assertTrue(grouped.groups[1].rows.single().missingTranslation)   // salt has no Gujarati yet

        assertEquals(listOf("potato"), buildIngredientList(all, "आलू").groups.single().rows.map { it.ingredient.id })
        assertEquals(listOf("potato"), buildIngredientList(all, "bataka").groups.single().rows.map { it.ingredient.id })
        assertTrue(buildIngredientList(all, "xyz").isEmpty)
    }

    // ---- editor ViewModel --------------------------------------------------------------

    private val stored = mutableMapOf("potato" to potato, "salt" to salt, "kokum" to kokum)
    private val live = MutableStateFlow(stored.values.toList())
    private var usedBy = 0

    private fun viewModel(id: String?, startName: String = "", startCategory: String? = null) = IngredientEditorViewModel(
        ingredientId = id,
        startName = startName,
        startCategory = startCategory,
        load = { stored[it] },
        newId = { it.lowercase().replace(" ", "-") },
        save = { stored[it.id] = it; live.value = stored.values.toList() },
        delete = { if (usedBy > 0) IngredientDeleteResult.UsedBy(usedBy) else { stored.remove(it); IngredientDeleteResult.Deleted } },
        allIngredients = live,
    )

    @Test
    fun new_ingredient_from_the_picker_is_prefilled_and_saved_with_an_id() {
        val vm = viewModel(null, startName = "Amchur Powder ", startCategory = "Spices & Masala")
        assertEquals("Amchur Powder", vm.uiState.value.draft.name)
        assertEquals("Spices & Masala", vm.uiState.value.draft.category)

        vm.edit { it.copy(nameHi = "अमचूर", emoji = "🥭") }
        vm.save()

        assertEquals("amchur-powder", vm.uiState.value.savedId)
        assertEquals("अमचूर", stored.getValue("amchur-powder").translations["hi"]?.name)
    }

    @Test
    fun a_name_typed_in_small_letters_in_the_picker_starts_with_capitals() {
        assertEquals("Kokum", viewModel(null, startName = "kokum").uiState.value.draft.name)
        assertEquals("Kasuri Methi", viewModel(null, startName = " kasuri  methi").uiState.value.draft.name)
        assertEquals("कोकम", viewModel(null, startName = "कोकम").uiState.value.draft.name)   // Hindi unchanged
    }

    @Test
    fun save_with_a_taken_name_shows_the_problem_and_saves_nothing() {
        val vm = viewModel(null)
        vm.save()
        assertTrue(vm.uiState.value.showProblems)
        vm.edit { it.copy(name = "SALT") }
        assertEquals(setOf(IngredientProblem.NAME_TAKEN), vm.uiState.value.problems)
        vm.save()
        assertEquals(null, vm.uiState.value.savedId)
        assertEquals(3, stored.size)
    }

    @Test
    fun only_my_unused_ingredients_can_be_deleted() {
        assertFalse(viewModel("potato").uiState.value.isMine)
        viewModel("potato").delete()
        assertTrue("potato" in stored)                       // built-in: nothing happens

        usedBy = 2
        val vm = viewModel("kokum")
        vm.delete()
        assertEquals(2, vm.uiState.value.usedByRecipes)      // "used in 2 recipes"
        assertFalse(vm.uiState.value.deleted)

        usedBy = 0
        vm.delete()
        assertTrue(vm.uiState.value.deleted)
        assertFalse("kokum" in stored)
    }
}
