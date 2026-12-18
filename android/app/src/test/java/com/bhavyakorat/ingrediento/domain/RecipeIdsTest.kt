package com.bhavyakorat.ingrediento.domain

import org.junit.Assert.assertEquals
import org.junit.Test

/** New-recipe ids: small letters, digits and "-", never one that already exists. */
class RecipeIdsTest {

    @Test
    fun name_becomes_a_clean_id() {
        assertEquals("masala-khichdi", RecipeIds.newId("Masala Khichdi", emptySet()))
        assertEquals("methi-thepla-gujarati", RecipeIds.newId("  Methi Thepla (Gujarati)! ", emptySet()))
        assertEquals("dal-2-0", RecipeIds.newId("Dal 2.0", emptySet()))
    }

    @Test
    fun taken_id_gets_a_number() {
        assertEquals("aloo-baingan-2", RecipeIds.newId("Aloo Baingan", setOf("aloo-baingan")))
        assertEquals("aloo-baingan-3", RecipeIds.newId("Aloo Baingan", setOf("aloo-baingan", "aloo-baingan-2")))
    }

    @Test
    fun name_without_english_letters_uses_fallback() {
        assertEquals("my-recipe", RecipeIds.newId("आलू बैंगन", emptySet()))
        assertEquals("my-recipe-2", RecipeIds.newId("", setOf("my-recipe")))
    }
}
