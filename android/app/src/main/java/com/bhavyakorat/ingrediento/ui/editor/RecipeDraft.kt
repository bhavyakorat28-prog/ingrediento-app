package com.bhavyakorat.ingrediento.ui.editor

/*
 * RecipeDraft: the recipe while you are EDITING it in Recipe Studio (the "form").
 *
 * Why not just edit a Recipe directly?
 *  - Form fields hold TEXT while you type: "3" for servings, or "" while it's empty, or
 *    even "abc" (we then show a friendly error instead of crashing).
 *  - Each step and each ingredient line carries its own Hindi/Gujarati text. So when you
 *    move step 3 up, its translations move WITH it; they can never get out of order.
 *
 * Flow:   Recipe (database)  --from()-->  RecipeDraft  --you edit-->  validate()  --toRecipe()-->  saveRecipe()
 *
 * Every "with…" function returns a NEW draft (the old one is never changed). That makes
 * the form easy to test and lets the screen redraw exactly what changed.
 * Pure Kotlin, no Android: tested in RecipeDraftTest.
 */

import androidx.compose.runtime.Immutable
import com.bhavyakorat.ingrediento.domain.model.Recipe
import com.bhavyakorat.ingrediento.domain.model.RecipeIngredient
import com.bhavyakorat.ingrediento.domain.model.RecipeText

/** The languages a recipe can be translated into ("en" is the main text, always required). */
val TRANSLATION_LANGUAGES = listOf("hi", "gu")
const val ENGLISH = "en"

/** One ingredient line: "Potato · 2 medium, cubed · optional?" (+ the quantity in hi/gu). */
@Immutable
data class DraftIngredient(
    val ingredientId: String,
    val quantity: String = "",
    val isOptional: Boolean = false,
    /** "hi" -> "2 मध्यम", "gu" -> "2 મધ્યમ". */
    val quantityTranslations: Map<String, String> = emptyMap(),
)

/**
 * One step. [key] never changes while the editor is open (even when the step moves),
 * so the screen can animate a moving step instead of redrawing all of them.
 */
@Immutable
data class DraftStep(
    val key: Long,
    val text: String = "",
    val translations: Map<String, String> = emptyMap(),
)

/** What can be wrong with a draft. Each one becomes a friendly message under its field. */
enum class DraftProblem { NAME_MISSING, NO_MAIN_INGREDIENT, NO_STEPS, BAD_COOK_TIME, BAD_SERVINGS }

@Immutable
data class RecipeDraft(
    /** null = a brand-new recipe (it gets an id when it is saved for the first time). */
    val id: String? = null,
    /** true = a recipe from recipes.json (saving marks it "Edited"). */
    val isBuiltIn: Boolean = false,
    val name: String = "",
    val description: String = "",
    /** Minutes as typed. "" = unknown (allowed: we never invent times). */
    val cookTime: String = "",
    val servings: String = "",
    val isVeg: Boolean = true,
    val verified: Boolean = false,
    val ingredients: List<DraftIngredient> = emptyList(),
    val steps: List<DraftStep> = listOf(DraftStep(key = 0)),
    val nameTranslations: Map<String, String> = emptyMap(),
    val descriptionTranslations: Map<String, String> = emptyMap(),
    /** Kept as they were (Studio doesn't edit these yet; change them in recipes.json). */
    val tags: List<String> = emptyList(),
    val aliases: List<String> = emptyList(),
    val regions: List<String> = emptyList(),
    val mealTypes: List<String> = emptyList(),
    val source: String? = null,
    val otherLanguages: Map<String, RecipeText> = emptyMap(),
    /** The key the next new step will get. */
    val nextStepKey: Long = 1,
) {

    // ---- name / description, in English ("en") or a translation ("hi", "gu") -------------

    fun withName(language: String, text: String) =
        if (language == ENGLISH) copy(name = text) else copy(nameTranslations = nameTranslations + (language to text))

    fun withDescription(language: String, text: String) =
        if (language == ENGLISH) copy(description = text)
        else copy(descriptionTranslations = descriptionTranslations + (language to text))

    // ---- ingredients ------------------------------------------------------------------------

    /** Adds an ingredient at the end. Adding one that is already there does nothing. */
    fun withIngredientAdded(ingredientId: String) =
        if (ingredients.any { it.ingredientId == ingredientId }) this
        else copy(ingredients = ingredients + DraftIngredient(ingredientId))

    fun withIngredientRemoved(ingredientId: String) =
        copy(ingredients = ingredients.filterNot { it.ingredientId == ingredientId })

    fun withQuantity(ingredientId: String, language: String, text: String) = updateIngredient(ingredientId) {
        if (language == ENGLISH) it.copy(quantity = text)
        else it.copy(quantityTranslations = it.quantityTranslations + (language to text))
    }

    /**
     * A quick amount chip ("1 tsp", "to taste"…) was tapped: fills the English amount AND
     * its Hindi/Gujarati words, so the recipe is translated without typing anything.
     */
    fun withQuantityPreset(ingredientId: String, preset: QuantityPreset) = updateIngredient(ingredientId) {
        it.copy(quantity = preset.english, quantityTranslations = it.quantityTranslations + preset.translations)
    }

    fun withOptional(ingredientId: String, optional: Boolean) = updateIngredient(ingredientId) { it.copy(isOptional = optional) }

    /**
     * Main ingredients first, then masala & basics (each group keeps its own order).
     * Used when saving, so the recipe page lists them the same way the editor shows them.
     */
    fun withMasalaLast(isMasala: (ingredientId: String) -> Boolean): RecipeDraft {
        val (masala, main) = ingredients.partition { isMasala(it.ingredientId) }
        return copy(ingredients = main + masala)
    }

    private fun updateIngredient(id: String, change: (DraftIngredient) -> DraftIngredient) =
        copy(ingredients = ingredients.map { if (it.ingredientId == id) change(it) else it })

    // ---- steps ------------------------------------------------------------------------------

    fun withStepAdded() = copy(steps = steps + DraftStep(nextStepKey), nextStepKey = nextStepKey + 1)

    fun withStepText(key: Long, language: String, text: String) = copy(
        steps = steps.map { step ->
            when {
                step.key != key -> step
                language == ENGLISH -> step.copy(text = text)
                else -> step.copy(translations = step.translations + (language to text))
            }
        },
    )

    fun withStepRemoved(key: Long) = copy(steps = steps.filterNot { it.key == key })

    /** Moves a step up (by = -1) or down (by = +1). At the top/bottom it stays where it is. */
    fun withStepMoved(key: Long, by: Int): RecipeDraft {
        val from = steps.indexOfFirst { it.key == key }
        val to = from + by
        if (from < 0 || to !in steps.indices) return this
        val list = steps.toMutableList()
        list.add(to, list.removeAt(from))
        return copy(steps = list)
    }

    // ---- checks -----------------------------------------------------------------------------

    /**
     * Everything that stops the recipe from being saved. Empty set = OK to save.
     * @param stapleIds salt, oil, turmeric…: a dish made ONLY of these could never be matched.
     */
    fun problems(stapleIds: Set<String>): Set<DraftProblem> = buildSet {
        if (name.isBlank()) add(DraftProblem.NAME_MISSING)
        if (ingredients.none { !it.isOptional && it.ingredientId !in stapleIds }) add(DraftProblem.NO_MAIN_INGREDIENT)
        if (steps.none { it.text.isNotBlank() }) add(DraftProblem.NO_STEPS)
        if (!cookTime.isBlankOrNumberIn(1..1440)) add(DraftProblem.BAD_COOK_TIME)   // up to 24 hours
        if (!servings.isBlankOrNumberIn(1..50)) add(DraftProblem.BAD_SERVINGS)
    }

    /** Same recipe text as [other]? (Ignores the invisible step keys.) Used for "discard changes?". */
    fun sameContentAs(other: RecipeDraft): Boolean = comparable() == other.comparable()

    private fun comparable() = copy(steps = steps.map { it.copy(key = 0) }, nextStepKey = 0)

    // ---- draft -> Recipe (for saving) -------------------------------------------------------

    /**
     * The recipe to save, with id [recipeId]. Text is trimmed; blank steps are dropped (and
     * their translations with them). Empty translations are left out, so the recipe shows
     * English there. A half-translated list of steps is kept (your work is not lost), but the
     * app only uses translated steps once ALL of them are filled in (see Translations.kt).
     */
    fun toRecipe(recipeId: String): Recipe {
        val keptSteps = steps.filter { it.text.isNotBlank() }
        val translations = TRANSLATION_LANGUAGES.mapNotNull { lang ->
            val text = RecipeText(
                name = nameTranslations[lang]?.trim()?.ifEmpty { null },
                description = descriptionTranslations[lang]?.trim()?.ifEmpty { null },
                quantities = ingredients.mapNotNull { line ->
                    line.quantityTranslations[lang]?.trim()?.ifEmpty { null }?.let { line.ingredientId to it }
                }.toMap(),
                steps = keptSteps.map { it.translations[lang]?.trim().orEmpty() }.takeIf { list -> list.any { it.isNotEmpty() } }
                    ?: emptyList(),
            )
            if (text == RecipeText()) null else lang to text
        }.toMap()

        return Recipe(
            id = recipeId,
            name = name.trim(),
            description = description.trim().ifEmpty { null },
            cookTimeMinutes = cookTime.trim().toIntOrNull(),
            servings = servings.trim().toIntOrNull(),
            isVeg = isVeg,
            verified = verified,
            tags = tags,
            ingredients = ingredients.map { RecipeIngredient(it.ingredientId, it.quantity.trim(), it.isOptional) },
            steps = keptSteps.map { it.text.trim() },
            translations = otherLanguages + translations,
            aliases = aliases,
            regions = regions,
            mealTypes = mealTypes,
            source = source,
        )
    }

    companion object {
        /** A draft filled from a stored recipe (English + translations, from getRecipeForEditing). */
        fun from(recipe: Recipe): RecipeDraft {
            fun pick(get: (RecipeText) -> String?): Map<String, String> =
                TRANSLATION_LANGUAGES.mapNotNull { lang -> recipe.translations[lang]?.let(get)?.let { lang to it } }.toMap()

            return RecipeDraft(
                id = recipe.id,
                isBuiltIn = !recipe.isUserCreated,
                name = recipe.name,
                description = recipe.description.orEmpty(),
                cookTime = recipe.cookTimeMinutes?.toString().orEmpty(),
                servings = recipe.servings?.toString().orEmpty(),
                isVeg = recipe.isVeg,
                verified = recipe.verified,
                ingredients = recipe.ingredients.map { line ->
                    DraftIngredient(
                        ingredientId = line.ingredientId,
                        quantity = line.quantity,
                        isOptional = line.isOptional,
                        quantityTranslations = pick { it.quantities[line.ingredientId] },
                    )
                },
                steps = recipe.steps.mapIndexed { i, text ->
                    DraftStep(key = i.toLong(), text = text, translations = pick { it.steps.getOrNull(i)?.ifEmpty { null } })
                }.ifEmpty { listOf(DraftStep(key = 0)) },
                nameTranslations = pick { it.name },
                descriptionTranslations = pick { it.description },
                tags = recipe.tags,
                aliases = recipe.aliases,
                regions = recipe.regions,
                mealTypes = recipe.mealTypes,
                source = recipe.source,
                otherLanguages = recipe.translations - TRANSLATION_LANGUAGES.toSet(),
                nextStepKey = recipe.steps.size.toLong().coerceAtLeast(1),
            )
        }
    }
}

/** A ready-made amount for masala: the English words + the same amount in Hindi/Gujarati. */
@Immutable
data class QuantityPreset(val english: String, val translations: Map<String, String>)

/**
 * The amount chips under every masala line. The Hindi/Gujarati words are the same ones the
 * built-in recipes in recipes.json already use, so everything reads the same.
 */
val MASALA_QUANTITIES = listOf(
    QuantityPreset("a pinch", mapOf("hi" to "एक चुटकी", "gu" to "એક ચપટી")),
    QuantityPreset("1/4 tsp", mapOf("hi" to "1/4 छोटा चम्मच", "gu" to "1/4 નાની ચમચી")),
    QuantityPreset("1/2 tsp", mapOf("hi" to "1/2 छोटा चम्मच", "gu" to "1/2 નાની ચમચી")),
    QuantityPreset("1 tsp", mapOf("hi" to "1 छोटा चम्मच", "gu" to "1 નાની ચમચી")),
    QuantityPreset("1 tbsp", mapOf("hi" to "1 बड़ा चम्मच", "gu" to "1 મોટી ચમચી")),
    QuantityPreset("2 tbsp", mapOf("hi" to "2 बड़े चम्मच", "gu" to "2 મોટી ચમચી")),
    QuantityPreset("to taste", mapOf("hi" to "स्वादानुसार", "gu" to "સ્વાદ મુજબ")),
)

/** "" is fine (unknown); otherwise it must be a whole number inside [range]. */
private fun String.isBlankOrNumberIn(range: IntRange): Boolean =
    isBlank() || trim().toIntOrNull()?.let { it in range } == true
