package com.bhavyakorat.ingrediento.domain.model

/*
 * Translations: the Hindi ("hi") and Gujarati ("gu") versions of an ingredient or a recipe.
 *
 * English is always the MAIN text (Ingredient.name, Recipe.steps, ...). A translation is an
 * optional extra, stored per language code:
 *
 *   "translations": {
 *     "hi": { "name": "आलू बैंगन", "description": "...", "quantities": { "potato": "2 मध्यम" }, "steps": [ ... ] },
 *     "gu": { ... }
 *   }
 *
 * Every field may be left out. Whatever is missing simply shows in English, so a recipe can be
 * added in English only and translated later. See Vault/09 Recipe Data Format.md.
 */

import kotlinx.serialization.Serializable

/** One language's text for an ingredient. */
@Serializable
data class IngredientText(
    val name: String? = null,
    /** Extra search words in that language (the translated name is searchable anyway). */
    val aliases: List<String> = emptyList(),
)

/** One language's text for a recipe. */
@Serializable
data class RecipeText(
    val name: String? = null,
    val description: String? = null,
    /** ingredient id -> quantity text, e.g. "potato" -> "2 मध्यम, टुकड़ों में". */
    val quantities: Map<String, String> = emptyMap(),
    /**
     * All the steps, in the same order as English. Used only if it has exactly as many steps
     * as the English recipe: if Bhavya adds a step in English and forgets the translation,
     * the recipe shows all-English steps instead of a mixed-up list.
     */
    val steps: List<String> = emptyList(),
)

/**
 * The same ingredient, with its name in [language] ("hi", "gu", "en").
 * The English name and aliases stay searchable, so "Potato" and "aloo" still find आलू.
 */
fun Ingredient.inLanguage(language: String): Ingredient {
    val text = translations[language] ?: return this
    val translatedName = text.name?.trim()?.takeIf { it.isNotEmpty() } ?: return this
    return copy(
        name = translatedName,
        aliases = (aliases + name + text.aliases).map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
    )
}

/** The same recipe, with its name, description, quantities and steps in [language]. */
fun Recipe.inLanguage(language: String): Recipe {
    val text = translations[language] ?: return this
    val translatedSteps = text.steps.map { it.trim() }
    return copy(
        name = text.name?.trim()?.takeIf { it.isNotEmpty() } ?: name,
        description = text.description?.trim()?.takeIf { it.isNotEmpty() } ?: description,
        ingredients = ingredients.map { line ->
            val quantity = text.quantities[line.ingredientId]?.trim()?.takeIf { it.isNotEmpty() }
            if (quantity == null) line else line.copy(quantity = quantity)
        },
        steps = if (translatedSteps.size == steps.size && translatedSteps.all { it.isNotEmpty() }) translatedSteps else steps,
    )
}
