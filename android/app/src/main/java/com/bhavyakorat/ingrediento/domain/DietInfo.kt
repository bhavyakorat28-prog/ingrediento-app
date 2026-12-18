package com.bhavyakorat.ingrediento.domain

/*
 * DietInfo: what a dish CONTAINS (milk, gluten, nuts...) and which diets it fits.
 *
 * Nobody types this in. It is worked out from the recipe's ingredient list, so it can never
 * disagree with it: add paneer to a recipe and it contains milk from that moment on.
 *
 * THE RULES, in plain words:
 *  - "Contains" looks at ALL ingredients. Something that is only in an optional line is marked
 *    optional ("nuts (optional)"), because you can leave it out.
 *  - A diet ("Vegan", "No onion or garlic") looks at the REQUIRED ingredients only: leave the
 *    optional ghee out and the dish really is vegan.
 *  - We never promise what we can't know. If a recipe uses an ingredient YOU made in the app, we
 *    don't know what is in it, so the dish gets no "Vegan" / "No onion or garlic" label.
 *  - There is deliberately NO "gluten-free" label: shop-bought hing often contains wheat flour.
 *
 * Added a new ingredient with wheat or nuts in it to recipes.json? Put its id in the right list
 * below. Dairy needs no list: everything in the "Dairy" category counts as milk.
 *
 * Pure Kotlin (no Android), tested in DietInfoTest.
 */

import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.Recipe

/** Things people often need to avoid. */
enum class Contains { MILK, GLUTEN, PEANUTS, NUTS, SESAME, EGG, FISH, PRAWNS }

/** Diets you can filter the Results screen by. */
enum class Diet { VEG, VEGAN, NO_ONION_GARLIC }

/** One "Contains" entry. [optional] = only in an optional ingredient. */
data class ContainsItem(val what: Contains, val optional: Boolean)

object DietInfo {

    private val GLUTEN = setOf(
        "wheat-flour", "maida", "rava", "dalia", "vermicelli", "noodles", "bread", "pav", "papdi", "oats",
    )
    private val NUTS = setOf("cashews", "almonds")
    private val ONION_GARLIC = setOf("onion", "garlic", "ginger-garlic-paste")
    private const val DAIRY_CATEGORY = "Dairy"

    /** What is in this one ingredient. */
    fun of(ingredient: Ingredient): Set<Contains> = buildSet {
        if (ingredient.category == DAIRY_CATEGORY) add(Contains.MILK)
        if (ingredient.id in GLUTEN) add(Contains.GLUTEN)
        if (ingredient.id in NUTS) add(Contains.NUTS)
        when (ingredient.id) {
            "peanuts" -> add(Contains.PEANUTS)
            "sesame-seeds" -> add(Contains.SESAME)
            "egg" -> add(Contains.EGG)
            "fish" -> add(Contains.FISH)
            "prawns" -> add(Contains.PRAWNS)
        }
    }

    /** Everything the dish contains, in the order of the [Contains] list. */
    fun contains(recipe: Recipe, byId: Map<String, Ingredient>): List<ContainsItem> {
        fun inLines(optional: Boolean): Set<Contains> = recipe.ingredients
            .filter { it.isOptional == optional }
            .mapNotNull { byId[it.ingredientId] }
            .flatMap { of(it) }.toSet()

        val always = inLines(optional = false)
        val sometimes = inLines(optional = true) - always
        return Contains.entries.mapNotNull { what ->
            when (what) {
                in always -> ContainsItem(what, optional = false)
                in sometimes -> ContainsItem(what, optional = true)
                else -> null
            }
        }
    }

    /** The diets this dish fits (when you leave the optional things out). */
    fun diets(recipe: Recipe, byId: Map<String, Ingredient>): Set<Diet> = buildSet {
        if (recipe.isVeg) add(Diet.VEG)
        val required = recipe.ingredients.filter { !it.isOptional }
        // An ingredient we know nothing about: make no promises.
        if (required.any { byId[it.ingredientId]?.isUserCreated != false }) return@buildSet
        if (recipe.isVeg && required.none { Contains.MILK in of(byId.getValue(it.ingredientId)) }) add(Diet.VEGAN)
        if (required.none { it.ingredientId in ONION_GARLIC }) add(Diet.NO_ONION_GARLIC)
    }
}
