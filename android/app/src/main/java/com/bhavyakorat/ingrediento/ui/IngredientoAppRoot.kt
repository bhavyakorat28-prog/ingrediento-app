package com.bhavyakorat.ingrediento.ui

/*
 * IngredientoAppRoot: the top of the screen tree.
 * A Scaffold is Material's page frame: here it holds the bottom bar, the
 * NavHost (the area where the current tab's screen is drawn) and the snackbar
 * (the little message bar at the bottom, e.g. "Aloo Baingan deleted · Undo").
 */

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bhavyakorat.ingrediento.IngredientoApp
import com.bhavyakorat.ingrediento.R
import kotlinx.coroutines.launch
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.bhavyakorat.ingrediento.ui.components.LocalSharedTransitionScope
import com.bhavyakorat.ingrediento.ui.components.LocalSnackbarHeight
import com.bhavyakorat.ingrediento.ui.navigation.AppNavHost
import com.bhavyakorat.ingrediento.ui.navigation.DataInfoRoute
import com.bhavyakorat.ingrediento.ui.navigation.IngredientEditorRoute
import com.bhavyakorat.ingrediento.ui.navigation.IngredientListRoute
import com.bhavyakorat.ingrediento.ui.navigation.IngredientoBottomBar
import com.bhavyakorat.ingrediento.ui.navigation.RecipeDetailRoute
import com.bhavyakorat.ingrediento.ui.navigation.RecipeEditorRoute
import com.bhavyakorat.ingrediento.ui.navigation.SettingsRoute
import com.bhavyakorat.ingrediento.ui.navigation.StaplesRoute
import com.bhavyakorat.ingrediento.ui.navigation.navigateToTopLevel
import com.bhavyakorat.ingrediento.ui.theme.Motion

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun IngredientoAppRoot() {
    // The NavController remembers which screen is open and the back stack.
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()

    // ---- "Aloo Baingan deleted · Undo" ----
    // The repository keeps the last deleted recipe for a moment (recentlyDeleted). While it's
    // there we show the snackbar on WHATEVER screen you landed on. Undo -> it comes back exactly
    // as it was; the bar times out or is swiped away -> the deletion is final.
    val repository = (LocalContext.current.applicationContext as IngredientoApp).container.recipeRepository
    val recentlyDeleted by repository.recentlyDeleted.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val undoScope = rememberCoroutineScope()
    val undoLabel = stringResource(R.string.undo)
    val deletedMessage = recentlyDeleted?.let { stringResource(R.string.recipe_deleted, it.displayName) }
    LaunchedEffect(recentlyDeleted) {
        if (recentlyDeleted == null || deletedMessage == null) return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(deletedMessage, actionLabel = undoLabel, duration = SnackbarDuration.Long)
        when (result) {
            // undoScope, not this effect: Undo changes recentlyDeleted, which restarts this effect
            // and would cancel the database write halfway.
            SnackbarResult.ActionPerformed -> undoScope.launch { repository.undoDelete() }
            SnackbarResult.Dismissed -> repository.forgetRecentlyDeleted()
        }
    }

    // How tall the snackbar is right now (0 dp when none is showing). Screens read it through
    // LocalSnackbarHeight so their floating buttons can step up above it (BUG-003, SnackbarLift.kt).
    var snackbarHeight by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(
                snackbarHostState,
                Modifier.onSizeChanged { snackbarHeight = with(density) { it.height.toDp() } },
            )
        },
        bottomBar = {
            // The recipe page and Settings are full screen: the bar slides away while they're open.
            val destination = backStackEntry?.destination
            val fullScreen = destination?.hasRoute(RecipeDetailRoute::class) == true ||
                destination?.hasRoute(SettingsRoute::class) == true ||
                destination?.hasRoute(DataInfoRoute::class) == true ||
                destination?.hasRoute(StaplesRoute::class) == true ||
                destination?.hasRoute(RecipeEditorRoute::class) == true ||
                destination?.hasRoute(IngredientListRoute::class) == true ||
                destination?.hasRoute(IngredientEditorRoute::class) == true
            AnimatedVisibility(
                visible = !fullScreen,
                enter = slideInVertically(Motion.gentle()) { it } + fadeIn(Motion.fadeQuick()),
                exit = slideOutVertically(Motion.gentle()) { it } + fadeOut(Motion.fadeQuick()),
            ) {
                IngredientoBottomBar(
                    currentDestination = backStackEntry?.destination,
                    onNavigate = { destination -> navController.navigateToTopLevel(destination) },
                )
            }
        },
    ) { innerPadding ->
        // Only keep clear of the bottom bar. Each screen handles the status bar itself,
        // so headers can later draw nicely behind it.
        // consumeWindowInsets = "this bottom space is already taken care of". Without it a screen
        // that moves up for the keyboard (imePadding) would ALSO add the bottom bar's height again
        // and float too high (BUG-001), and navigationBarsPadding() would leave an empty strip.
        val bottomSpace = PaddingValues(bottom = innerPadding.calculateBottomPadding())
        // SharedTransitionLayout = the "stage" for pictures that fly from one screen to the
        // next (dish card → recipe page). See ui/components/SharedRecipePicture.kt.
        SharedTransitionLayout {
            CompositionLocalProvider(
                LocalSharedTransitionScope provides this,
                LocalSnackbarHeight provides snackbarHeight,
            ) {
                AppNavHost(
                    navController = navController,
                    modifier = Modifier.padding(bottomSpace).consumeWindowInsets(bottomSpace),
                )
            }
        }
    }
}
