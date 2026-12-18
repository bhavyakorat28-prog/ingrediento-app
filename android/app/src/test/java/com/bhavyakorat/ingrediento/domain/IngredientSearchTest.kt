package com.bhavyakorat.ingrediento.domain

import com.bhavyakorat.ingrediento.domain.model.Ingredient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks the Kitchen search box and category chips (IngredientSearch.kt). */
class IngredientSearchTest {

    private val potato = Ingredient("potato", "Potato", "Vegetables", "🥔", listOf("aloo", "bataka", "batata"))
    private val brinjal = Ingredient("brinjal", "Brinjal", "Vegetables", "🍆", listOf("baingan", "ringan"))
    private val onion = Ingredient("onion", "Onion", "Vegetables", "🧅", listOf("pyaz", "kanda", "dungri"))
    private val cabbage = Ingredient("cabbage", "Cabbage", "Vegetables", "🥬", listOf("patta gobi", "kobi"))
    private val cauliflower = Ingredient("cauliflower", "Cauliflower", "Vegetables", null, listOf("gobi", "gobhi"))
    private val toorDal = Ingredient("toor-dal", "Toor Dal", "Dals & Pulses", null, listOf("arhar"))
    private val milk = Ingredient("milk", "Milk", "Dairy", "🥛", listOf("doodh", "dudh"))
    private val salt = Ingredient("salt", "Salt", "Spices & Masala", "🧂", listOf("namak", "mithu"), isStaple = true)

    private val all = listOf(salt, milk, toorDal, onion, cauliflower, cabbage, brinjal, potato)

    private fun search(query: String, category: String? = null) =
        IngredientSearch.filter(all, query, category).map { it.id }

    @Test
    fun hindi_alias_finds_potato() = assertEquals(listOf("potato"), search("aloo"))

    @Test
    fun gujarati_alias_finds_potato() = assertEquals(listOf("potato"), search("bataka"))

    @Test
    fun baingan_finds_brinjal() = assertEquals(listOf("brinjal"), search("baingan"))

    @Test
    fun spelling_with_double_letters_still_works() {
        assertEquals(listOf("onion"), search("pyaaz"))   // alias is "pyaz"
        assertEquals(listOf("potato"), search("aaloo"))
        assertEquals(listOf("milk"), search("doodh"))
    }

    @Test
    fun case_and_spaces_do_not_matter() = assertEquals(listOf("potato"), search("  ALOO "))

    @Test
    fun english_name_prefix_works() = assertEquals(listOf("potato"), search("pot"))

    @Test
    fun name_match_comes_before_alias_match() {
        // "gobi": Cauliflower has alias "gobi" (starts with), Cabbage has "patta gobi" (contains).
        assertEquals(listOf("cauliflower", "cabbage"), search("gobi"))
    }

    @Test
    fun unknown_word_finds_nothing() = assertTrue(search("pizza").isEmpty())

    @Test
    fun empty_query_shows_everything_grouped_by_category() {
        assertEquals(
            listOf("brinjal", "cabbage", "cauliflower", "onion", "potato", "toor-dal", "milk", "salt"),
            search(""),
        )
    }

    @Test
    fun category_chip_filters() {
        assertEquals(listOf("milk"), search("", category = "Dairy"))
        assertEquals(listOf("toor-dal"), search("dal", category = "Dals & Pulses"))
        assertTrue(search("aloo", category = "Dairy").isEmpty())
    }

    @Test
    fun normalize_examples() {
        assertEquals("pyaz", IngredientSearch.normalize("Pyaaz"))
        assertEquals("patagobi", IngredientSearch.normalize("Patta Gobi"))
    }
}
