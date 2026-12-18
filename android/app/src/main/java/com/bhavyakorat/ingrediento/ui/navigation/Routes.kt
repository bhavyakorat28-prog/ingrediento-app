package com.bhavyakorat.ingrediento.ui.navigation

/*
 * Routes.kt: the list of places (screens) the app can go to.
 *
 * Each route is a small @Serializable object or class. "Type-safe" navigation means
 * the compiler checks routes for us: a typo becomes a build error, not a crash.
 * Later we'll add routes with data, e.g.  @Serializable data class RecipeDetailRoute(val recipeId: String)
 *
 * KitchenGraph is a GROUP of screens (a "nested navigation graph") for the Kitchen tab:
 * Kitchen + Results. Grouping them lets both screens share one KitchenViewModel
 * (one selection), and keeps the Kitchen tab highlighted while Results is open.
 */

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.ui.graphics.vector.ImageVector
import com.bhavyakorat.ingrediento.R
import kotlinx.serialization.Serializable

@Serializable data object KitchenGraph
@Serializable data object KitchenRoute
@Serializable data object ResultsRoute

/**
 * The recipe page. It carries the recipe's id and your Kitchen picks at the moment you
 * opened it (so it can mark ✓ have / ○ missing). From the Saved tab the list is empty.
 * Lives OUTSIDE KitchenGraph because Saved opens it too.
 */
@Serializable data class RecipeDetailRoute(val recipeId: String, val selectedIds: List<String> = emptyList())
@Serializable data object SavedRoute

/** Settings (theme + language), opened from the ⚙ on Kitchen. Full screen like the recipe page. */
@Serializable data object SettingsRoute

/** Settings -> "Always at home": tick your staples. Also opened from the ⓘ on Kitchen. Full screen. */
@Serializable data object StaplesRoute

/** Settings -> "How your data works": a plain-words page. Full screen. */
@Serializable data object DataInfoRoute
@Serializable data object StudioRoute

/** The Studio recipe editor. recipeId = null -> a new recipe. Full screen like Settings. */
@Serializable data class RecipeEditorRoute(val recipeId: String? = null)

/** Studio -> Ingredients: every ingredient, searchable. Full screen. */
@Serializable data object IngredientListRoute

/**
 * The ingredient editor. ingredientId = null -> a new ingredient, optionally pre-filled with
 * [startName] (what you searched for in the recipe editor's picker) and [startCategory].
 */
@Serializable data class IngredientEditorRoute(
    val ingredientId: String? = null,
    val startName: String = "",
    val startCategory: String? = null,
)

/**
 * The ingredient editor leaves the new ingredient's id under this key on the screen below it.
 * The recipe editor picks it up and adds the ingredient to the recipe.
 */
const val NEW_INGREDIENT_ID = "new_ingredient_id"

/** The three tabs in the bottom bar, in order. Filled icon = selected, outline = not selected. */
enum class TopLevelDestination(
    val route: Any,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    KITCHEN(KitchenGraph, R.string.tab_kitchen, Icons.Rounded.Kitchen, Icons.Outlined.Kitchen),
    SAVED(SavedRoute, R.string.tab_saved, Icons.Rounded.Favorite, Icons.Rounded.FavoriteBorder),
    STUDIO(StudioRoute, R.string.tab_studio, Icons.Rounded.EditNote, Icons.Outlined.EditNote),
}
