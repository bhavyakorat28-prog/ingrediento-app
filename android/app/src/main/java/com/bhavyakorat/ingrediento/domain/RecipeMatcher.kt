package com.bhavyakorat.ingrediento.domain

import com.bhavyakorat.ingrediento.domain.model.MatchOutcome
import com.bhavyakorat.ingrediento.domain.model.MatchResult
import com.bhavyakorat.ingrediento.domain.model.MatchStatus
import com.bhavyakorat.ingrediento.domain.model.Recipe

/*
 * ★ RecipeMatcher: the brain of the app. ★
 *
 * Question it answers: "I have these ingredients. What can I cook?"
 *
 * Pure Kotlin: no Android, no database. You give it data, it gives back an answer.
 * That is why we can test it in milliseconds (RecipeMatcherTest.kt).
 *
 * THE RULES, in plain words (same as Vault/06 Architecture.md section 4):
 *  1. "have" = what the user tapped, plus the staples (salt, oil...) if assumeStaples is on.
 *  2. A recipe's REQUIRED ingredients are the ones NOT marked optional.
 *     Optional ingredients are ignored completely: they can never be "missing".
 *  3. missing = required ingredients that are not in "have".
 *  4. used    = required ingredients that the USER TAPPED (staples don't count as "used").
 *  5. If used is empty, skip the recipe: a dish must use at least one thing you picked.
 *  6. missing is empty        -> READY   ("Ready to cook")
 *     missing has 1..MAX_MISSING -> ALMOST  ("Almost there")
 *     more than that          -> skip.
 */

/** Largest number of missing ingredients that still counts as "Almost there". Change it here. */
const val MAX_MISSING = 2

object RecipeMatcher {

    /**
     * @param recipes every recipe to consider
     * @param selectedIds ids of the ingredients the user tapped
     * @param stapleIds ids of all staple ingredients (salt, oil, turmeric...)
     * @param assumeStaples true = staples are assumed to be at home
     */
    fun match(
        recipes: List<Recipe>,
        selectedIds: Set<String>,
        stapleIds: Set<String>,
        assumeStaples: Boolean,
    ): MatchOutcome {
        // Nothing tapped -> nothing to suggest.
        if (selectedIds.isEmpty()) return MatchOutcome(emptyList(), emptyList())

        // Rule 1: everything the user has at home.
        val have: Set<String> = if (assumeStaples) selectedIds + stapleIds else selectedIds

        val ready = mutableListOf<MatchResult>()
        val almost = mutableListOf<MatchResult>()

        for (recipe in recipes) {
            // Rule 2: only required ingredients matter.
            // distinct() = if a recipe lists the same ingredient twice, count it once.
            val requiredIds = recipe.ingredients.filter { !it.isOptional }.map { it.ingredientId }.distinct()

            val missing = requiredIds.filter { it !in have }   // Rule 3
            val used = requiredIds.filter { it in selectedIds } // Rule 4

            if (used.isEmpty()) continue                        // Rule 5

            when {
                missing.isEmpty() -> ready += MatchResult(recipe, MatchStatus.READY, used, missing)
                missing.size <= MAX_MISSING -> almost += MatchResult(recipe, MatchStatus.ALMOST, used, missing)
                // else: too many missing -> skip (Rule 6)
            }
        }

        // READY: the dish that uses most of your picks first; then the one where a bigger
        // share of the recipe is made of your picks; then A-Z.
        val sortedReady = ready.sortedWith(
            compareByDescending<MatchResult> { it.usedIngredientIds.size }
                .thenByDescending { it.usedIngredientIds.size.toDouble() / requiredCount(it) }
                .thenBy { it.recipe.name.lowercase() },
        )

        // ALMOST: fewest missing first; then most of your picks used; then A-Z.
        val sortedAlmost = almost.sortedWith(
            compareBy<MatchResult> { it.missingIngredientIds.size }
                .thenByDescending { it.usedIngredientIds.size }
                .thenBy { it.recipe.name.lowercase() },
        )

        return MatchOutcome(sortedReady, sortedAlmost)
    }

    /** Number of required (non-optional) ingredients in the recipe (never 0 for a used recipe). */
    private fun requiredCount(result: MatchResult): Int =
        result.recipe.ingredients.filter { !it.isOptional }.map { it.ingredientId }.distinct().size
            .coerceAtLeast(1)
}
