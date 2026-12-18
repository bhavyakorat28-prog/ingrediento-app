package com.bhavyakorat.ingrediento.ui.navigation

/*
 * AppNavHost: connects each route (Routes.kt) to the screen that draws it,
 * and sets the animation used when switching screens.
 *
 * Tab switch animation = "fade through": the old tab fades out quickly, the new one
 * fades in while growing from 98% to 100%. Subtle, smooth, and it respects the
 * phone's "Remove animations" setting (via the Motion tokens).
 *
 * Going deeper (Kitchen → Results → recipe page) uses a short slide from the right instead,
 * so it feels like moving forward; Back slides it away again.
 *
 * The recipe page is special: it only FADES in, while the tapped card's picture grows into
 * the page's big picture (shared-element transition, ui/components/SharedRecipePicture.kt).
 * The screens with dish cards (Results, Saved) and the recipe page are wrapped in
 * ProvideNavAnimationScope(this) so their pictures can take part.
 *
 * Predictive back (Android 13+): while you swipe back from the edge, the previous screen
 * already peeks in and the picture follows your finger. Lift → go back; drag back → stay.
 * Navigation Compose does this by itself; the manifest switches it on for Android 13–15.
 */

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.toRoute
import com.bhavyakorat.ingrediento.ui.components.ProvideNavAnimationScope
import com.bhavyakorat.ingrediento.ui.detail.RecipeDetailScreen
import com.bhavyakorat.ingrediento.ui.editor.RecipeEditorScreen
import com.bhavyakorat.ingrediento.ui.editor.RecipeEditorViewModel
import com.bhavyakorat.ingrediento.ui.detail.RecipeDetailViewModel
import com.bhavyakorat.ingrediento.ui.ingredients.IngredientEditorScreen
import com.bhavyakorat.ingrediento.ui.ingredients.IngredientEditorViewModel
import com.bhavyakorat.ingrediento.ui.ingredients.IngredientListScreen
import com.bhavyakorat.ingrediento.ui.ingredients.IngredientListViewModel
import com.bhavyakorat.ingrediento.ui.kitchen.KitchenScreen
import com.bhavyakorat.ingrediento.ui.kitchen.KitchenViewModel
import com.bhavyakorat.ingrediento.ui.results.ResultsScreen
import com.bhavyakorat.ingrediento.ui.saved.SavedScreen
import com.bhavyakorat.ingrediento.ui.saved.SavedViewModel
import com.bhavyakorat.ingrediento.ui.settings.DataInfoScreen
import com.bhavyakorat.ingrediento.ui.settings.SettingsScreen
import com.bhavyakorat.ingrediento.ui.settings.SettingsViewModel
import com.bhavyakorat.ingrediento.ui.settings.StaplesScreen
import com.bhavyakorat.ingrediento.ui.settings.StaplesViewModel
import com.bhavyakorat.ingrediento.ui.studio.StudioScreen
import com.bhavyakorat.ingrediento.ui.studio.StudioViewModel
import com.bhavyakorat.ingrediento.ui.theme.Motion

@Composable
fun AppNavHost(navController: NavHostController, modifier: Modifier = Modifier) {
    // Read the motion tokens here (they need a Composable), then reuse them below.
    val enter = fadeIn(Motion.fadeThrough()) + scaleIn(Motion.fadeThrough(), initialScale = 0.98f)
    val exit = fadeOut(Motion.fadeQuick())
    val pushIn = slideInHorizontally(Motion.gentle()) { width -> width / 5 } + fadeIn(Motion.fadeThrough())
    val pushOut = slideOutHorizontally(Motion.gentle()) { width -> width / 5 } + fadeOut(Motion.fadeQuick())
    // Recipe page: fade only, so the flying picture is the star.
    val pageIn = fadeIn(Motion.fadeThrough())
    val pageOut = fadeOut(Motion.fadeThrough())

    NavHost(
        navController = navController,
        startDestination = KitchenGraph,
        modifier = modifier,
        enterTransition = { enter },
        exitTransition = { exit },
        popEnterTransition = { enter },
        popExitTransition = { exit },
    ) {
        // The Kitchen tab: Kitchen + Results, sharing one KitchenViewModel.
        navigation<KitchenGraph>(startDestination = KitchenRoute) {
            composable<KitchenRoute> { entry ->
                KitchenScreen(
                    viewModel = sharedKitchenViewModel(navController, entry),
                    onFindDishes = {
                        // Only if Kitchen is the screen on top: a fast double-tap must not open Results twice.
                        if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                            navController.navigate(ResultsRoute)
                        }
                    },
                    onEditStaples = {
                        if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                            navController.navigate(StaplesRoute)
                        }
                    },
                    onOpenSettings = {
                        if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                            navController.navigate(SettingsRoute)
                        }
                    },
                )
            }
            composable<ResultsRoute>(
                enterTransition = { pushIn },
                // Coming BACK from a recipe page: just fade in (without this line Navigation
                // reuses enterTransition and the list slides in from the right).
                popEnterTransition = { pageIn },
                popExitTransition = { pushOut },
            ) { entry ->
                val kitchen = sharedKitchenViewModel(navController, entry)
                ProvideNavAnimationScope(this) {
                    ResultsScreen(
                        viewModel = kitchen,
                        onBack = { navController.popBackStack() },
                        onOpenRecipe = { recipeId ->
                            // Same double-tap guard as "Find dishes".
                            if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                                navController.navigate(RecipeDetailRoute(recipeId, kitchen.resultsState.value.selected.map { it.id }))
                            }
                        },
                    )
                }
            }
        }
        // The recipe page (full screen, no bottom bar: see IngredientoAppRoot).
        composable<RecipeDetailRoute>(
            enterTransition = { pageIn },
            popExitTransition = { pageOut },
        ) { entry ->
            val route = entry.toRoute<RecipeDetailRoute>()
            ProvideNavAnimationScope(this) {
                RecipeDetailScreen(
                    viewModel = viewModel(factory = RecipeDetailViewModel.factory(route.recipeId, route.selectedIds)),
                    onBack = { navController.popBackStack() },
                    // ✏️ opens the editor; after Save it comes back here and the page shows the change.
                    onEdit = {
                        if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                            navController.navigate(RecipeEditorRoute(route.recipeId))
                        }
                    },
                )
            }
        }
        // The Saved tab: your ♡ recipes. A tap opens the recipe page with no Kitchen picks,
        // so it just shows the full ingredient list (no ✓ / ○ marks).
        composable<SavedRoute> { entry ->
            ProvideNavAnimationScope(this) {
                SavedScreen(
                    viewModel = viewModel(factory = SavedViewModel.Factory),
                    onOpenRecipe = { recipeId ->
                        if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                            navController.navigate(RecipeDetailRoute(recipeId))
                        }
                    },
                )
            }
        }
        // Recipe Studio: the list of every recipe (English) with search, filters and badges.
        // A tap opens the normal recipe page (it has a ✏️ Edit button); ＋ opens an empty editor.
        composable<StudioRoute> { entry ->
            val ifOnTop = { go: () -> Unit ->
                if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) go()
            }
            StudioScreen(
                viewModel = viewModel(factory = StudioViewModel.Factory),
                onOpenRecipe = { recipeId -> ifOnTop { navController.navigate(RecipeDetailRoute(recipeId)) } },
                onNewRecipe = { ifOnTop { navController.navigate(RecipeEditorRoute(null)) } },
                onOpenIngredients = { ifOnTop { navController.navigate(IngredientListRoute) } },
            )
        }
        // Studio -> Ingredients: the list. Tap = edit, ＋ = new.
        composable<IngredientListRoute>(
            enterTransition = { pushIn },
            popExitTransition = { pushOut },
        ) { entry ->
            val ifOnTop = { go: () -> Unit ->
                if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) go()
            }
            IngredientListScreen(
                viewModel = viewModel(factory = IngredientListViewModel.Factory),
                onBack = { if (navController.currentBackStackEntry?.id == entry.id) navController.popBackStack() },
                onOpenIngredient = { id -> ifOnTop { navController.navigate(IngredientEditorRoute(id)) } },
                onNewIngredient = { ifOnTop { navController.navigate(IngredientEditorRoute(null)) } },
            )
        }
        // The ingredient editor (from the list, or from the recipe editor's picker).
        composable<IngredientEditorRoute>(
            enterTransition = { pushIn },
            popExitTransition = { pushOut },
        ) { entry ->
            val route = entry.toRoute<IngredientEditorRoute>()
            val close = { if (navController.currentBackStackEntry?.id == entry.id) navController.popBackStack() }
            IngredientEditorScreen(
                viewModel = viewModel(factory = IngredientEditorViewModel.factory(route.ingredientId, route.startName, route.startCategory)),
                onSaved = { id ->
                    // Tell the screen below (the recipe editor uses it; the list ignores it).
                    navController.previousBackStackEntry?.savedStateHandle?.set(NEW_INGREDIENT_ID, id)
                    close()
                },
                onClose = { close() },
            )
        }
        // The recipe editor: full screen (no bottom bar), slides in like Settings.
        composable<RecipeEditorRoute>(
            enterTransition = { pushIn },
            popExitTransition = { pushOut },
        ) { entry ->
            val route = entry.toRoute<RecipeEditorRoute>()
            val editor: RecipeEditorViewModel = viewModel(factory = RecipeEditorViewModel.factory(route.recipeId))
            // Came back from "＋ New ingredient": add the new ingredient to this recipe.
            val newIngredientId by entry.savedStateHandle.getStateFlow<String?>(NEW_INGREDIENT_ID, null).collectAsStateWithLifecycle()
            LaunchedEffect(newIngredientId) {
                val id = newIngredientId ?: return@LaunchedEffect
                editor.edit { d -> if (d.ingredients.any { it.ingredientId == id }) d else d.withIngredientAdded(id) }
                entry.savedStateHandle[NEW_INGREDIENT_ID] = null
            }
            RecipeEditorScreen(
                viewModel = editor,
                onNewIngredient = { name, category ->
                    if (navController.currentBackStackEntry?.id == entry.id) {
                        navController.navigate(IngredientEditorRoute(null, startName = name, startCategory = category))
                    }
                },
                onClose = {
                    // Only if the editor is still on top (a double tap must not close Studio too).
                    if (navController.currentBackStackEntry?.id == entry.id) navController.popBackStack()
                },
                onDeleted = {
                    // Close the editor AND the (now empty) recipe page under it, so you land
                    // back where you opened the recipe from (Studio, Saved or the dish list).
                    if (navController.currentBackStackEntry?.id == entry.id) {
                        navController.popBackStack()
                        if (navController.currentBackStackEntry?.destination?.hasRoute(RecipeDetailRoute::class) == true) {
                            navController.popBackStack()
                        }
                    }
                },
            )
        }
        // Settings: full screen (no bottom bar), slides in like the recipe page.
        composable<SettingsRoute>(
            enterTransition = { pushIn },
            // Coming back from "How your data works": fade in (don't slide in from the right again).
            popEnterTransition = { pageIn },
            popExitTransition = { pushOut },
        ) { entry ->
            SettingsScreen(
                viewModel = viewModel(factory = SettingsViewModel.Factory),
                onBack = { if (navController.currentBackStackEntry?.id == entry.id) navController.popBackStack() },
                onOpenStaples = {
                    if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navController.navigate(StaplesRoute)
                    }
                },
                onOpenDataInfo = {
                    if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navController.navigate(DataInfoRoute)
                    }
                },
            )
        }
        // Settings -> Always at home (the staples list).
        composable<StaplesRoute>(
            enterTransition = { pushIn },
            popExitTransition = { pushOut },
        ) { entry ->
            StaplesScreen(
                viewModel = viewModel(factory = StaplesViewModel.Factory),
                onBack = { if (navController.currentBackStackEntry?.id == entry.id) navController.popBackStack() },
            )
        }
        // Settings -> How your data works (plain text, full screen).
        composable<DataInfoRoute>(
            enterTransition = { pushIn },
            popExitTransition = { pushOut },
        ) { entry ->
            DataInfoScreen(
                onBack = { if (navController.currentBackStackEntry?.id == entry.id) navController.popBackStack() },
            )
        }
    }
}

/**
 * The ONE KitchenViewModel for the whole Kitchen tab.
 * A ViewModel lives as long as its "owner". Here the owner is the KitchenGraph (the group),
 * not a single screen, so Kitchen and Results get the very same object, and with it the
 * same selection.
 */
@Composable
private fun sharedKitchenViewModel(navController: NavHostController, entry: NavBackStackEntry): KitchenViewModel {
    val graphEntry = remember(entry) { navController.getBackStackEntry<KitchenGraph>() }
    return viewModel(viewModelStoreOwner = graphEntry, factory = KitchenViewModel.Factory)
}

/**
 * Go to a tab the standard Android way:
 *  - saveState/restoreState: each tab remembers its scroll position (and open sub-screen).
 *  - launchSingleTop: tapping the current tab again doesn't stack a copy.
 *  - popUpTo(start): Back from any tab returns to Kitchen, then exits the app.
 */
fun NavHostController.navigateToTopLevel(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
