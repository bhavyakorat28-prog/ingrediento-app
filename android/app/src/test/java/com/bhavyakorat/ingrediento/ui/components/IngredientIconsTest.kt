package com.bhavyakorat.ingrediento.ui.components

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Every ingredient in recipes.json has an icon, and every icon file belongs to an ingredient. */
class IngredientIconsTest {

    private val assets = File("src/main/assets")
    private val icons = File(assets, IngredientIcons.FOLDER).listFiles().orEmpty()

    private val ingredientIds = Json.parseToJsonElement(File(assets, "recipes.json").readText())
        .jsonObject.getValue("ingredients").jsonArray
        .map { it.jsonObject.getValue("id").jsonPrimitive.content }

    /** Added an ingredient to recipes.json? This is only a reminder to draw its icon too. */
    @Test
    fun every_built_in_ingredient_has_an_icon() {
        assertEquals("no icon yet", emptyList<String>(), ingredientIds - icons.map { it.nameWithoutExtension }.toSet())
    }

    /** A typo in a file name ("ocra.webp") would silently show no icon. */
    @Test
    fun every_icon_belongs_to_an_ingredient() {
        assertEquals("wrong file name", emptyList<String>(), icons.map { it.nameWithoutExtension } - ingredientIds.toSet())
    }

    @Test
    fun icons_are_small_files() {
        val tooBig = icons.filter { it.length() > 60_000 }.map { it.name }
        assertEquals("bigger than 60 KB", emptyList<String>(), tooBig)
    }

    /** The MIT licence asks us to ship its text together with the pictures. */
    @Test
    fun the_fluent_emoji_licence_is_included() {
        assertTrue(File(assets, "pictures/LICENSE-fluent-emoji.txt").readText().contains("MIT License"))
    }
}
