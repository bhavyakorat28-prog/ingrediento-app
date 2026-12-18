package com.bhavyakorat.ingrediento.domain

import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.Recipe

/*
 * IngredientSuggestions: "You found no dishes. Which ONE ingredient should you add?"
 *
 * Used by the Results screen's empty state ("Try adding onion: 4 dishes").
 * Pure Kotlin, like RecipeMatcher, so it's tested in IngredientSuggestionsTest.
 *
 * How it works (simple "try every option" idea):
 *  1. For every ingredient you have NOT picked yet (staples skipped if you have them anyway):
 *  2.   pretend you picked it too, and run RecipeMatcher again.
 *  3.   count the dishes you'd get (Ready + Almost there).
 *  4. Best suggestions first:
 *       - more dishes that ALSO use what you already picked (so the advice fits your kitchen),
 *       - then more dishes in total,
 *       - then A-Z.
 *  5. Ingredients that unlock nothing are never suggested.
 *
 * Speed: 60 ingredients x 30 recipes is tiny. Even 200 x 500 is fine on a background thread.
 */
data class Suggestion(
    val ingredient: Ingredient,
    /** How many dishes (ready + almost) you'd see after adding it. */
    val dishCount: Int,
)

object IngredientSuggestions {

    fun suggest(
        recipes: List<Recipe>,
        ingredients: List<Ingredient>,
        selectedIds: Set<String>,
        stapleIds: Set<String>,
        assumeStaples: Boolean,
        limit: Int = 3,
    ): List<Suggestion> {
        if (selectedIds.isEmpty()) return emptyList()

        // Step 1: the candidates.
        val candidates = ingredients.filter { ingredient ->
            ingredient.id !in selectedIds && !(assumeStaples && ingredient.id in stapleIds)
        }

        data class Scored(val suggestion: Suggestion, val usesYourPicks: Int)

        val scored = candidates.mapNotNull { candidate ->
            // Step 2: pretend you picked it.
            val outcome = RecipeMatcher.match(recipes, selectedIds + candidate.id, stapleIds, assumeStaples)
            val dishes = outcome.ready + outcome.almost
            if (dishes.isEmpty()) return@mapNotNull null // Step 5
            // Step 3 + the "fits your kitchen" count for step 4.
            val usesYourPicks = dishes.count { result -> result.usedIngredientIds.any { it in selectedIds } }
            Scored(Suggestion(candidate, dishes.size), usesYourPicks)
        }

        // Step 4: best first.
        return scored
            .sortedWith(
                compareByDescending<Scored> { it.usesYourPicks }
                    .thenByDescending { it.suggestion.dishCount }
                    .thenBy { it.suggestion.ingredient.name.lowercase() },
            )
            .take(limit)
            .map { it.suggestion }
    }
}
