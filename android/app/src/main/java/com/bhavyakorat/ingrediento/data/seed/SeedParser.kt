package com.bhavyakorat.ingrediento.data.seed

import com.bhavyakorat.ingrediento.domain.model.MealType
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json

/*
 * SeedParser: reads recipes.json text, checks it for mistakes, and (for Settings -> Export)
 * writes it back as text in exactly the same layout.
 * Pure Kotlin (no Android), so the SAME code runs inside the app and inside the unit test
 * (RecipesJsonValidationTest). If the test passes, the app can load the file.
 * Import (data/backup/RecipeBackup.kt) uses the same reader and the same checker.
 */
object SeedParser {

    private val json = Json {
        ignoreUnknownKeys = true   // extra fields in the file are harmless
        isLenient = false
    }

    /**
     * The writer: 2-space indents like recipes.json, Hindi/Gujarati letters written as they are
     * (not turned into number codes). Default values are left out except the @EncodeDefault ones in
     * SeedModels.kt; that is the style recipes.json was written in.
     */
    @OptIn(ExperimentalSerializationApi::class)
    private val writer = Json {
        prettyPrint = true
        prettyPrintIndent = "  "
        encodeDefaults = false
    }

    /** Turns JSON text into a [SeedFile]. Throws if the JSON is broken (callers catch it). */
    fun parse(text: String): SeedFile = json.decodeFromString(SeedFile.serializer(), text)

    /** Turns a [SeedFile] into recipes.json-style text (ends with a new line, like the real file). */
    fun toJson(file: SeedFile): String = writer.encodeToString(SeedFile.serializer(), file) + "\n"

    /**
     * Looks for mistakes and returns a list of plain-English problems (empty list = all good).
     * These are the same rules as Vault/09 Recipe Data Format.md.
     *
     * @param ingredientsOnPhone only for Import: ingredients that are already in the app
     *        (id -> is it a staple?). A recipe in the imported file may use them even if the
     *        file itself doesn't list them. recipes.json itself must list every ingredient.
     */
    fun validate(file: SeedFile, ingredientsOnPhone: Map<String, Boolean> = emptyMap()): List<String> {
        val problems = mutableListOf<String>()
        val categories = file.categories.toSet()

        // ---- ingredients ----
        val idPattern = Regex("^[a-z0-9]+(-[a-z0-9]+)*$")
        val ingredientIds = mutableSetOf<String>()
        for (ing in file.ingredients) {
            if (!ingredientIds.add(ing.id)) problems += "Ingredient id '${ing.id}' appears more than once."
            if (!idPattern.matches(ing.id)) problems += "Ingredient id '${ing.id}' must be lowercase letters/numbers with dashes."
            if (ing.name.isBlank()) problems += "Ingredient '${ing.id}' has no name."
            if (ing.category !in categories) problems += "Ingredient '${ing.id}' has category '${ing.category}' which is not in the categories list."
        }
        // The file's own version of an ingredient wins over the phone's (that's what Import writes).
        val stapleIds = file.ingredients.filter { it.isStaple }.map { it.id }.toSet() +
            ingredientsOnPhone.filter { (id, isStaple) -> isStaple && id !in ingredientIds }.keys
        val knownIngredientIds = ingredientIds + ingredientsOnPhone.keys

        // ---- recipes ----
        val recipeIds = mutableSetOf<String>()
        for (r in file.recipes) {
            if (!recipeIds.add(r.id)) problems += "Recipe id '${r.id}' appears more than once."
            if (!idPattern.matches(r.id)) problems += "Recipe id '${r.id}' must be lowercase letters/numbers with dashes."
            if (r.name.isBlank()) problems += "Recipe '${r.id}' has no name."
            if (r.steps.isEmpty()) problems += "Recipe '${r.id}' has no steps."
            if (r.steps.any { it.isBlank() }) problems += "Recipe '${r.id}' has an empty step."
            if (r.cookTimeMinutes != null && r.cookTimeMinutes <= 0) problems += "Recipe '${r.id}' has a cook time that is not positive."
            r.mealTypes.filter { MealType.of(it) == null }.forEach { problems += "Recipe '${r.id}' has meal type '$it'. Use: ${MealType.entries.joinToString { m -> m.id }}." }
            if (r.servings != null && r.servings <= 0) problems += "Recipe '${r.id}' has servings that is not positive."

            val seen = mutableSetOf<String>()
            for (ri in r.ingredients) {
                if (ri.id !in knownIngredientIds) problems += "Recipe '${r.id}' uses ingredient '${ri.id}' which does not exist in the ingredients list."
                if (!seen.add(ri.id)) problems += "Recipe '${r.id}' lists ingredient '${ri.id}' twice."
            }
            val hasRealIngredient = r.ingredients.any { it.id !in stapleIds && !it.optional }
            if (!hasRealIngredient) problems += "Recipe '${r.id}' needs at least one required non-staple ingredient."
        }
        return problems
    }

    /**
     * STRICT translation check for the built-in data (RecipesJsonValidationTest uses it).
     * The app itself does NOT refuse a file for these: a missing translation just shows English.
     * Returns plain-English problems for [languages] (empty list = every text is translated).
     */
    fun translationProblems(file: SeedFile, languages: List<String> = listOf("hi", "gu")): List<String> {
        val problems = mutableListOf<String>()
        for (ing in file.ingredients) {
            ing.translations.keys.filter { it !in languages }.forEach { problems += "Ingredient '${ing.id}' has unknown language '$it'." }
            for (lang in languages) {
                if (ing.translations[lang]?.name.isNullOrBlank()) problems += "Ingredient '${ing.id}' has no $lang name."
            }
        }
        for (r in file.recipes) {
            r.translations.keys.filter { it !in languages }.forEach { problems += "Recipe '${r.id}' has unknown language '$it'." }
            val ids = r.ingredients.map { it.id }.toSet()
            for (lang in languages) {
                val t = r.translations[lang]
                if (t == null) { problems += "Recipe '${r.id}' has no $lang translation."; continue }
                if (t.name.isNullOrBlank()) problems += "Recipe '${r.id}' has no $lang name."
                if (!r.description.isNullOrBlank() && t.description.isNullOrBlank()) problems += "Recipe '${r.id}' has no $lang description."
                if (t.steps.size != r.steps.size) problems += "Recipe '${r.id}' has ${r.steps.size} steps but ${t.steps.size} $lang steps."
                if (t.steps.any { it.isBlank() }) problems += "Recipe '${r.id}' has an empty $lang step."
                r.ingredients.filter { it.quantity.isNotBlank() && t.quantities[it.id].isNullOrBlank() }
                    .forEach { problems += "Recipe '${r.id}' has no $lang quantity for '${it.id}'." }
                t.quantities.keys.filter { it !in ids }.forEach { problems += "Recipe '${r.id}' $lang quantity for '$it', which the recipe doesn't use." }
            }
        }
        return problems
    }
}
