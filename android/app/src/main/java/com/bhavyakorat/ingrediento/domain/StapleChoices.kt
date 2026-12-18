package com.bhavyakorat.ingrediento.domain

/*
 * StapleChoices: YOUR list of things that are always in your kitchen (Settings -> Always at home).
 *
 * Every ingredient already says if it is a usual staple (isStaple in recipes.json: salt, oil,
 * haldi…). Here we only remember where YOUR kitchen is different:
 *    added   = "I always have potatoes"          (not a usual staple, but yours)
 *    removed = "I never have hing at home"       (a usual staple, but not yours)
 *
 * Why not change the ingredient itself? Then Salt would be marked "Edited" (app updates would
 * skip it), and a recipe's own data would depend on what happens to be in your kitchen.
 * Kept apart, recipes, backups and updates are never touched. Pure Kotlin, no Android.
 */

import com.bhavyakorat.ingrediento.domain.model.Ingredient

data class StapleChoices(
    val added: Set<String> = emptySet(),
    val removed: Set<String> = emptySet(),
) {
    /** true = you changed nothing: it's simply the usual list. */
    val isUsualList: Boolean get() = added.isEmpty() && removed.isEmpty()

    /** Is this always in your kitchen? Your choice wins; otherwise the usual list decides. */
    fun isAtHome(ingredient: Ingredient): Boolean = when (ingredient.id) {
        in added -> true
        in removed -> false
        else -> ingredient.isStaple
    }

    /** The ids the matcher may count as "already there". */
    fun idsAtHome(ingredients: List<Ingredient>): Set<String> =
        ingredients.filter(::isAtHome).map { it.id }.toSet()

    /** Your choice for one ingredient. The same as the usual list = nothing to remember. */
    fun with(ingredient: Ingredient, atHome: Boolean): StapleChoices {
        val others = without(ingredient.id)
        return when {
            atHome == ingredient.isStaple -> others
            atHome -> others.copy(added = others.added + ingredient.id)
            else -> others.copy(removed = others.removed + ingredient.id)
        }
    }

    /** Forget your choice for one ingredient. */
    fun without(id: String) = StapleChoices(added - id, removed - id)
}
