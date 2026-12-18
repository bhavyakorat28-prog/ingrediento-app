package com.bhavyakorat.ingrediento.domain

import com.bhavyakorat.ingrediento.domain.model.Ingredient

/*
 * IngredientSearch: decides which ingredient tiles the Kitchen screen shows.
 *
 * Pure Kotlin (no Android), just like RecipeMatcher, so IngredientSearchTest can check it
 * in milliseconds.
 *
 * HOW SEARCH WORKS, in plain words:
 *  1. Both the typed text and every name/alias are "normalised" first:
 *       - lower-case               "Aloo"   -> "aloo"
 *       - only letters and digits  "patta gobi" -> "pattagobi"
 *       - double letters squeezed  "pyaaz" -> "pyaz", "aaloo" -> "alo", "aloo" -> "alo"
 *     The last trick means people can spell Hindi words their own way and still find them.
 *  2. An ingredient matches if its English name OR any alias (Hindi/Gujarati name)
 *     CONTAINS the typed text.
 *  3. Best matches first: name starts with it  >  alias starts with it  >  contains it.
 *
 * Category filter: null means "All". Otherwise only ingredients of that category.
 */
object IngredientSearch {

    /** The order of category chips (same as "categories" in recipes.json). */
    val CATEGORY_ORDER = listOf(
        "Vegetables",
        "Dals & Pulses",
        "Grains & Flours",
        "Dairy",
        "Fruits & Nuts",
        "Meat, Fish & Eggs",
        "Spices & Masala",
        "Others",
    )

    fun filter(all: List<Ingredient>, query: String, category: String?): List<Ingredient> {
        val inCategory = if (category == null) all else all.filter { it.category == category }
        val q = normalize(query)

        // No search text: group by category (chip order), then A-Z.
        if (q.isEmpty()) {
            return inCategory.sortedWith(
                compareBy<Ingredient> { categoryRank(it.category) }.thenBy { it.name.lowercase() },
            )
        }

        // With search text: keep only matches, best match first.
        return inCategory
            .mapNotNull { ingredient -> score(ingredient, q)?.let { ingredient to it } }
            .sortedWith(compareBy<Pair<Ingredient, Int>> { it.second }.thenBy { it.first.name.lowercase() })
            .map { it.first }
    }

    /** Lower score = better match. null = no match at all. */
    private fun score(ingredient: Ingredient, q: String): Int? {
        val name = normalize(ingredient.name)
        val aliases = ingredient.aliases.map { normalize(it) }
        return when {
            name.startsWith(q) -> 0
            aliases.any { it.startsWith(q) } -> 1
            name.contains(q) -> 2
            aliases.any { it.contains(q) } -> 3
            else -> null
        }
    }

    /** Unknown categories go to the end instead of crashing. */
    private fun categoryRank(category: String): Int =
        CATEGORY_ORDER.indexOf(category).let { if (it == -1) CATEGORY_ORDER.size else it }

    /**
     * "Pyaaz  " -> "pyaz". See rule 1 at the top of this file.
     * Hindi/Gujarati vowel signs (ा ि ू, ા િ ુ) are "marks", not letters, so we keep them
     * explicitly: otherwise "आलू" would turn into "आल".
     */
    fun normalize(text: String): String {
        val letters = text.lowercase().filter { it.isLetterOrDigit() || it.isVowelSign() }
        val squeezed = StringBuilder()
        for (ch in letters) {
            if (squeezed.isEmpty() || squeezed.last() != ch) squeezed.append(ch)
        }
        return squeezed.toString()
    }

    private fun Char.isVowelSign(): Boolean {
        val type = Character.getType(this)
        return type == Character.NON_SPACING_MARK.toInt() || type == Character.COMBINING_SPACING_MARK.toInt()
    }
}
