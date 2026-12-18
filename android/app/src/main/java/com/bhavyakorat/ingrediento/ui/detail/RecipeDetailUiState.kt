package com.bhavyakorat.ingrediento.ui.detail

/*
 * RecipeDetailUiState: everything the Recipe Detail page draws.
 *
 * The page is opened with a recipe id and (when you came from Results) the ingredients you
 * picked in Kitchen. buildDetail() then marks every ingredient line:
 *   ✓ have      you picked it, or it's a staple and "I have basic masala & staples" is on
 *   ○ missing   a required ingredient you don't have
 *   optional    nice to have; never counts as missing (same rule as RecipeMatcher)
 * With no picks (e.g. opened from the Saved tab later) nothing is marked: just the list.
 *
 * Pure function = easy to test (RecipeDetailUiStateTest).
 */

import androidx.compose.runtime.Immutable
import com.bhavyakorat.ingrediento.domain.ContainsItem
import com.bhavyakorat.ingrediento.domain.DietInfo
import com.bhavyakorat.ingrediento.domain.StapleChoices
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.MealType
import com.bhavyakorat.ingrediento.domain.model.Recipe
import com.bhavyakorat.ingrediento.ui.results.collageFor

/** One line of the ingredient list. */
@Immutable
data class IngredientRow(
    val ingredient: Ingredient,
    /** "2 medium, cubed" (may be empty). */
    val quantity: String,
    val isOptional: Boolean,
    /** true = you have it, false = you don't, null = we're not checking (no picks). */
    val have: Boolean?,
)

@Immutable
data class RecipeDetail(
    val id: String,
    val name: String,
    val description: String?,
    val cookTimeMinutes: Int?,
    val servings: Int?,
    val isVeg: Boolean,
    val isFavorite: Boolean,
    /** true = came with the app (recipes.json), not made by you. ✏️ asks "are you sure?" first. */
    val isBuiltIn: Boolean,
    val collage: List<Ingredient>,
    val ingredients: List<IngredientRow>,
    val steps: List<String>,
    /** true = the list is marked ✓/○ against your Kitchen picks. */
    val checking: Boolean,
    /** Required ingredients you still need (empty = you can cook it now). */
    val missing: List<Ingredient>,
    /** "Also called: Dudhi nu Shaak, Bottle Gourd Curry" */
    val aliases: List<String> = emptyList(),
    val meals: List<MealType> = emptyList(),
    val regions: List<String> = emptyList(),
    /** Milk, gluten, nuts... worked out from the ingredients (domain/DietInfo.kt). */
    val contains: List<ContainsItem> = emptyList(),
    /** Where the amounts come from, or null. */
    val source: String? = null,
)

@Immutable
sealed interface RecipeDetailUiState {
    data object Loading : RecipeDetailUiState
    /** The id doesn't exist (e.g. the recipe was deleted in Studio). */
    data object NotFound : RecipeDetailUiState
    data class Ready(val detail: RecipeDetail) : RecipeDetailUiState
}

/**
 * Pure function: recipe + your picks -> what the page draws.
 * @param selectedIds your Kitchen picks (empty = don't mark have/missing).
 */
fun buildDetail(
    recipe: Recipe,
    ingredients: List<Ingredient>,
    selectedIds: List<String>,
    assumeStaples: Boolean,
    stapleChoices: StapleChoices = StapleChoices(),
): RecipeDetail {
    val byId = ingredients.associateBy { it.id }
    val checking = selectedIds.isNotEmpty()
    val selected = selectedIds.toSet()

    val rows = recipe.ingredients.map { line ->
        // An id without an ingredient row (shouldn't happen) still shows, named by its id.
        val ingredient = byId[line.ingredientId] ?: Ingredient(line.ingredientId, line.ingredientId, "Others")
        val have = line.ingredientId in selected || (assumeStaples && stapleChoices.isAtHome(ingredient))
        IngredientRow(
            ingredient = ingredient,
            quantity = line.quantity,
            isOptional = line.isOptional,
            have = if (checking) have else null,
        )
    }

    return RecipeDetail(
        id = recipe.id,
        name = recipe.name,
        description = recipe.description,
        cookTimeMinutes = recipe.cookTimeMinutes,
        servings = recipe.servings,
        isVeg = recipe.isVeg,
        isFavorite = recipe.isFavorite,
        isBuiltIn = !recipe.isUserCreated,
        collage = collageFor(recipe, selectedIds.filter { id -> recipe.ingredients.any { it.ingredientId == id } }, byId),
        ingredients = rows,
        steps = recipe.steps,
        checking = checking,
        // Same rule as RecipeMatcher: only required lines can be missing; count each ingredient once.
        missing = rows.filter { it.have == false && !it.isOptional }.map { it.ingredient }.distinctBy { it.id },
        aliases = recipe.aliases,
        meals = recipe.mealTypes.mapNotNull(MealType::of),
        regions = recipe.regions,
        contains = DietInfo.contains(recipe, byId),
        source = recipe.source,
    )
}
