package com.bhavyakorat.ingrediento.domain.model

/*
 * Domain models = the "plain" versions of our data that the rest of the app (and the matcher)
 * uses. They know nothing about Room or Android, which keeps the matching logic easy to test.
 * The repository converts database rows (entities) into these.
 */

data class Ingredient(
    val id: String,
    val name: String,
    val category: String,
    val emoji: String? = null,
    val aliases: List<String> = emptyList(),
    val isStaple: Boolean = false,
    /** Hindi / Gujarati text, by language code ("hi", "gu"). See Translations.kt. */
    val translations: Map<String, IngredientText> = emptyMap(),
    /** Made in the ingredient manager ("Mine"). Set by the repository, not by screens. */
    val isUserCreated: Boolean = false,
    /** A built-in ingredient you changed ("Edited"): app updates won't overwrite it. */
    val isUserModified: Boolean = false,
)

/** The name of the spices category in recipes.json. */
const val SPICES_CATEGORY = "Spices & Masala"

/**
 * "Masala & basics": every spice, plus the staples every kitchen has (salt, oil, water, sugar).
 * The editor and the recipe page show these under their own heading, below the main ingredients.
 */
val Ingredient.isMasalaOrBasic: Boolean
    get() = isStaple || category == SPICES_CATEGORY

/** One line of a recipe's ingredient list. */
data class RecipeIngredient(
    val ingredientId: String,
    val quantity: String = "",
    /** true = nice to have; never counts as missing. */
    val isOptional: Boolean = false,
)

data class Recipe(
    val id: String,
    val name: String,
    val description: String? = null,
    val cookTimeMinutes: Int? = null,
    val servings: Int? = null,
    val isVeg: Boolean = true,
    val verified: Boolean = false,
    val tags: List<String> = emptyList(),
    val ingredients: List<RecipeIngredient> = emptyList(),
    val steps: List<String> = emptyList(),
    val isUserCreated: Boolean = false,
    val isUserModified: Boolean = false,
    val isFavorite: Boolean = false,
    /** Hindi / Gujarati text, by language code ("hi", "gu"). See Translations.kt. */
    val translations: Map<String, RecipeText> = emptyMap(),
    /** Other names people use for the dish ("Mutter Paneer", "Dudhi nu Shaak"). Studio's search finds them. */
    val aliases: List<String> = emptyList(),
    /** Where the dish is at home: "Gujarat", "South India", "Pan-India"... (English; see RecipeLabels.kt). */
    val regions: List<String> = emptyList(),
    /** When you eat it: any of the [MealType] ids ("breakfast", "main", "snack", "sweet", "side"). */
    val mealTypes: List<String> = emptyList(),
    /** Where the amounts come from (a book, a web page). null = your own, or no amounts yet. */
    val source: String? = null,
)

/** The meal types recipes.json may use. [id] is the word in the file. */
enum class MealType(val id: String) {
    BREAKFAST("breakfast"), MAIN("main"), SNACK("snack"), SWEET("sweet"), SIDE("side");

    companion object {
        fun of(id: String): MealType? = entries.firstOrNull { it.id == id }
    }
}

/** Can you cook it now (READY), or are you only 1-2 ingredients away (ALMOST)? */
enum class MatchStatus { READY, ALMOST }

/**
 * The matcher's answer for ONE recipe.
 * @property usedIngredientIds the required ingredients the user actually tapped (staples excluded).
 * @property missingIngredientIds required ingredients the user doesn't have (empty when READY).
 */
data class MatchResult(
    val recipe: Recipe,
    val status: MatchStatus,
    val usedIngredientIds: List<String>,
    val missingIngredientIds: List<String>,
)

/** The matcher's full answer: two ready-sorted lists for the Results screen. */
data class MatchOutcome(
    val ready: List<MatchResult>,
    val almost: List<MatchResult>,
)
