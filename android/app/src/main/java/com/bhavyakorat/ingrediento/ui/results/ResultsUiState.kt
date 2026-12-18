package com.bhavyakorat.ingrediento.ui.results

/*
 * ResultsUiState: EVERYTHING the Results screen ("Dishes for you") needs to draw itself.
 *
 * It's built by KitchenViewModel (Kitchen and Results share one ViewModel, so they share
 * one selection: removing a chip here un-ticks the tile in Kitchen too).
 *
 * buildResults() is a pure function: it turns the matcher's answer into ready-to-draw
 * cards. Pure = same input, same output, no database, so ResultsUiStateTest checks it.
 */

import androidx.compose.runtime.Immutable
import com.bhavyakorat.ingrediento.domain.Diet
import com.bhavyakorat.ingrediento.domain.DietInfo
import com.bhavyakorat.ingrediento.domain.Regions
import com.bhavyakorat.ingrediento.domain.Suggestion
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.MatchOutcome
import com.bhavyakorat.ingrediento.domain.model.MatchResult
import com.bhavyakorat.ingrediento.domain.model.MealType
import com.bhavyakorat.ingrediento.domain.model.Recipe
import com.bhavyakorat.ingrediento.ui.kitchen.DataStatus

/** How many emojis the card's picture ("collage") shows. */
const val COLLAGE_SIZE = 3

/** One recipe card, already turned into the words and pictures the card shows. */
@Immutable
data class DishCard(
    val recipeId: String,
    val name: String,
    /** Up to 3 ingredients for the emoji collage: your picks first, then the recipe's other main items. */
    val collage: List<Ingredient>,
    val cookTimeMinutes: Int?,
    val servings: Int?,
    val isVeg: Boolean,
    /** "Uses Potato, Brinjal, Onion": the ingredients you picked that this dish needs. */
    val usedNames: List<String>,
    /** Empty for "Ready to cook". For "Almost there": what you still need ("+ Tomato"). */
    val missing: List<Ingredient>,
)

/**
 * The filter chips on the Results screen. Empty = show everything.
 * Different chips work together (Vegan + Snack = vegan snacks).
 */
@Immutable
data class ResultsFilter(
    val diets: Set<Diet> = emptySet(),
    val meal: MealType? = null,
    /** "Gujarat", "South India"... A big region also finds its states (see domain/Regions.kt). */
    val region: String? = null,
) {
    val isOn: Boolean get() = diets.isNotEmpty() || meal != null || region != null

    fun accepts(recipe: Recipe, byId: Map<String, Ingredient>): Boolean =
        (diets.isEmpty() || DietInfo.diets(recipe, byId).containsAll(diets)) &&
            (meal == null || meal.id in recipe.mealTypes) &&
            (region == null || region in Regions.withBigRegions(recipe.regions))
}

/** Which chips are worth showing for the dishes you can make right now (no dead-end chips). */
@Immutable
data class FilterOptions(
    val diets: List<Diet> = emptyList(),
    val meals: List<MealType> = emptyList(),
    val regions: List<String> = emptyList(),
)

/** With fewer dishes than this the list is short enough to read: no filter chips. */
const val FILTERS_FROM_DISHES = 8

@Immutable
data class ResultsUiState(
    val status: DataStatus = DataStatus.Loading,
    /** Your picks, in tap order (shown as removable chips at the top). */
    val selected: List<Ingredient> = emptyList(),
    val ready: List<DishCard> = emptyList(),
    val almost: List<DishCard> = emptyList(),
    /** Only filled when there are no dishes: "Try adding onion: 4 dishes". */
    val suggestions: List<Suggestion> = emptyList(),
    val filter: ResultsFilter = ResultsFilter(),
    /** null = don't show the filter chips (nothing to filter). */
    val filterOptions: FilterOptions? = null,
    /** How many dishes the filters hide right now. */
    val hiddenByFilter: Int = 0,
) {
    /** Every chip was removed: nothing to search with. */
    val showNoSelection: Boolean get() = status is DataStatus.Ready && selected.isEmpty()

    /** You picked things, but no dish fits (not even "almost"). */
    val showNoDishes: Boolean
        get() = status is DataStatus.Ready && selected.isNotEmpty() && ready.isEmpty() && almost.isEmpty() && hiddenByFilter == 0

    /** There are dishes, but the filter chips hide all of them. */
    val showAllFilteredOut: Boolean
        get() = status is DataStatus.Ready && selected.isNotEmpty() && ready.isEmpty() && almost.isEmpty() && hiddenByFilter > 0
}

/**
 * Pure function: matcher answer + ingredient list -> what the Results screen draws.
 * @param selectedIds your picks in tap order.
 */
fun buildResults(
    status: DataStatus,
    selectedIds: List<String>,
    ingredients: List<Ingredient>,
    outcome: MatchOutcome,
    suggestions: List<Suggestion>,
    filter: ResultsFilter = ResultsFilter(),
): ResultsUiState {
    val byId = ingredients.associateBy { it.id }
    val all = outcome.ready + outcome.almost
    val ready = outcome.ready.filter { filter.accepts(it.recipe, byId) }
    val almost = outcome.almost.filter { filter.accepts(it.recipe, byId) }
    return ResultsUiState(
        status = status,
        selected = selectedIds.mapNotNull { byId[it] },
        ready = ready.map { it.toCard(byId) },
        almost = almost.map { it.toCard(byId) },
        suggestions = suggestions,
        filter = filter,
        filterOptions = if (filter.isOn || all.size >= FILTERS_FROM_DISHES) filterOptions(all.map { it.recipe }, byId, filter) else null,
        hiddenByFilter = all.size - ready.size - almost.size,
    )
}

/**
 * The chips to show: only ones that would really change the list (not "Veg" when every dish is
 * veg). A chip that is ON always stays, so you can always switch it off again.
 */
private fun filterOptions(recipes: List<Recipe>, byId: Map<String, Ingredient>, filter: ResultsFilter): FilterOptions {
    fun useful(count: Int) = count in 1 until recipes.size
    val diets = recipes.map { DietInfo.diets(it, byId) }
    val meals = recipes.map { it.mealTypes.toSet() }
    val regions = recipes.map { Regions.withBigRegions(it.regions) }
    return FilterOptions(
        diets = Diet.entries.filter { d -> d in filter.diets || useful(diets.count { d in it }) },
        meals = MealType.entries.filter { m -> m == filter.meal || useful(meals.count { m.id in it }) },
        regions = Regions.sorted(regions.flatten() + listOfNotNull(filter.region)),
    )
}

/**
 * The dish's "picture" (emoji collage), used by the Results card and the Recipe Detail page.
 * Order:
 *  1. [firstIds]: what you picked (shown first so you recognise "your" dish),
 *  2. the recipe's other required items that aren't staples,
 *  3. optional items that have an emoji (🌶️ 🍋 🌿 look nice and are part of the dish).
 * Staples are left out: a picture of "Cooking Oil + Cumin Seeds" says nothing about the dish.
 * Only if nothing is left (a dish made only of staples) do we fall back to its required items.
 */
fun collageFor(
    recipe: Recipe,
    firstIds: List<String>,
    byId: Map<String, Ingredient>,
    size: Int = COLLAGE_SIZE,
): List<Ingredient> {
    val all = recipe.ingredients.mapNotNull { line -> byId[line.ingredientId]?.let { line to it } }
    val requiredMain = all.filter { (line, ing) -> !line.isOptional && !ing.isStaple }.map { it.second }
    val optionalWithEmoji = all.filter { (line, ing) -> line.isOptional && !ing.isStaple && !ing.emoji.isNullOrBlank() }
        .map { it.second }
    val main = (firstIds.mapNotNull { byId[it] } + requiredMain + optionalWithEmoji).distinctBy { it.id }
    return main.ifEmpty { all.filter { !it.first.isOptional }.map { it.second } }.take(size)
}

/** Turns one matcher result into one card. */
private fun MatchResult.toCard(byId: Map<String, Ingredient>): DishCard {
    return DishCard(
        recipeId = recipe.id,
        name = recipe.name,
        collage = collageFor(recipe, usedIngredientIds, byId),
        cookTimeMinutes = recipe.cookTimeMinutes,
        servings = recipe.servings,
        isVeg = recipe.isVeg,
        usedNames = usedIngredientIds.mapNotNull { byId[it]?.name },
        // An id with no ingredient row (shouldn't happen) still shows, using the id as its name.
        missing = missingIngredientIds.map { id -> byId[id] ?: Ingredient(id, id, "Others") },
    )
}
