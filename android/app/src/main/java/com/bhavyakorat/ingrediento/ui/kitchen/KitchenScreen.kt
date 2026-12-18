package com.bhavyakorat.ingrediento.ui.kitchen

/*
 * KitchenScreen: the home tab, "What's in your kitchen?".
 *
 * Layout, top to bottom:
 *   CollapsingHeader  greeting + big serif title (slides away on scroll)
 *                     search field + category chips (always stay visible)
 *   Grid              "I have basic masala & staples" switch, then the ingredient tiles
 *                     in a Pinterest-style "staggered" (masonry) grid: see the note at the grid
 *   SelectionBar      floats at the bottom once you pick something
 *   GuideSpotlight    first start only: the 3-step quick guide (ui/guide/QuickGuide.kt)
 *
 * This file only DRAWS. All decisions (what to show, what is selected) are made by
 * KitchenViewModel and arrive here as one KitchenUiState object.
 */

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bhavyakorat.ingrediento.R
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.ui.components.categoryLabel
import com.bhavyakorat.ingrediento.ui.components.PillSearchField
import com.bhavyakorat.ingrediento.ui.components.isLargeText
import com.bhavyakorat.ingrediento.ui.components.CollapsingHeader
import com.bhavyakorat.ingrediento.ui.components.InfoCard
import com.bhavyakorat.ingrediento.ui.components.rememberSnackbarLift
import com.bhavyakorat.ingrediento.ui.guide.GuideSpotlight
import com.bhavyakorat.ingrediento.ui.guide.GuideStep
import com.bhavyakorat.ingrediento.ui.theme.IngredientoTheme
import com.bhavyakorat.ingrediento.ui.theme.Motion
import com.bhavyakorat.ingrediento.ui.theme.PillShape
import com.bhavyakorat.ingrediento.ui.theme.Spacing
import java.time.LocalTime

/** Entry point used by navigation: connects the (shared) ViewModel to the screen. */
@Composable
fun KitchenScreen(
    viewModel: KitchenViewModel,
    onFindDishes: () -> Unit,
    onOpenSettings: () -> Unit,
    onEditStaples: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // collectAsStateWithLifecycle = read the live value, pause while the app is in background.
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val showGuide by viewModel.showGuide.collectAsStateWithLifecycle()
    val guidePressedNext by viewModel.guidePressedNext.collectAsStateWithLifecycle()

    KitchenContent(
        state = state,
        showGuide = showGuide,
        guidePressedNext = guidePressedNext,
        onGuideNext = viewModel::guideNext,
        onSkipGuide = viewModel::finishGuide,
        onToggle = viewModel::toggleIngredient,
        onClear = viewModel::clearSelection,
        onQueryChange = viewModel::onQueryChange,
        onCategory = viewModel::selectCategory,
        onAssumeStaples = viewModel::setAssumeStaples,
        onFindDishes = onFindDishes,
        onOpenSettings = onOpenSettings,
        onEditStaples = onEditStaples,
        modifier = modifier,
    )
}

/** The screen itself. Only draws what it's given (easy to preview). */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun KitchenContent(
    state: KitchenUiState,
    showGuide: Boolean,
    guidePressedNext: Boolean,
    onGuideNext: () -> Unit,
    onSkipGuide: () -> Unit,
    onToggle: (String) -> Unit,
    onClear: () -> Unit,
    onQueryChange: (String) -> Unit,
    onCategory: (String?) -> Unit,
    onAssumeStaples: (Boolean) -> Unit,
    onFindDishes: () -> Unit,
    onOpenSettings: () -> Unit,
    onEditStaples: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val greeting = stringResource(greetingFor(remember { LocalTime.now().hour }))
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val haptics = LocalHapticFeedback.current
    val hasSelection = state.selectedIds.isNotEmpty()
    val snackbarLift = rememberSnackbarLift()
    val largeText = isLargeText()
    // A phone turned sideways (or a very short window): no room for the big title.
    // (containerSize = the app window's size in pixels; also right in split-screen mode.)
    val shortScreen = with(LocalDensity.current) {
        LocalWindowInfo.current.containerSize.height.toDp() < SHORT_SCREEN_DP.dp
    }
    // Fold the big title away while you type in the search box, so the matching tiles get the
    // room above the keyboard (on a small phone they were hidden otherwise: BUG-004).
    // "Keyboard open AND search box focused" also catches a second tap on the box after you
    // closed the keyboard (the box keeps its focus then). Scroll the grid back to the top to unfold.
    var searchFocused by remember { mutableStateOf(false) }
    val typingInSearch = searchFocused && WindowInsets.isImeVisible
    val foldSpec = Motion.gentle<Float>()
    LaunchedEffect(typingInSearch) {
        if (typingInSearch) {
            val header = scrollBehavior.state
            animate(header.heightOffset, header.heightOffsetLimit, animationSpec = foldSpec) { value, _ ->
                header.heightOffset = value
            }
        }
    }

    // Quick guide (first start only): which step, and where its two targets are on screen.
    val guideStep = GuideStep.forKitchen(showGuide, state.status is DataStatus.Ready, hasSelection, guidePressedNext)
    var gridBounds by remember { mutableStateOf<Rect?>(null) }
    var barBounds by remember { mutableStateOf<Rect?>(null) }

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            CollapsingHeader(
                title = stringResource(R.string.kitchen_title),
                eyebrow = greeting,
                // With big text the subtitle would push the tiles off the screen.
                subtitle = if (largeText) null else stringResource(R.string.kitchen_subtitle),
                scrollBehavior = scrollBehavior,
                alwaysSmall = shortScreen,
                actions = {
                    // ⚙ top-right: opens Settings (theme + language).
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.kitchen_settings),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            ) {
                PillSearchField(
                    query = state.query,
                    onQueryChange = onQueryChange,
                    placeholder = stringResource(R.string.kitchen_search_hint),
                    modifier = Modifier
                        .padding(horizontal = Spacing.screen)
                        .onFocusChanged { searchFocused = it.isFocused },
                )
                Spacer(Modifier.height(Spacing.m))
                CategoryChips(state.categories, state.selectedCategory, onCategory)
                Spacer(Modifier.height(Spacing.s))
            }

            // STAGGERED ("masonry") GRID, the Pinterest trick:
            // A normal grid forces every tile in a row to share one height, so a tile with a
            // 2-line name ("Coriander Leaves") left gaps beside its 1-line neighbours.
            // A staggered grid has no rows: each column is its own stack, and every new tile
            // goes into whichever column is currently SHORTEST. Tiles keep their natural
            // height and the gaps disappear. Reading order zig-zags a little; that's normal.
            LazyVerticalStaggeredGrid(
                // Adaptive = as many 104dp+ columns as fit: 3 on a phone, more on a tablet.
                // Big text gets wider tiles (2 on a phone), so words don't break in the middle.
                columns = StaggeredGridCells.Adaptive(minSize = if (largeText) 145.dp else 104.dp),
                // imePadding: with the keyboard open the grid ends at the keyboard, so you can
                // still scroll to the last row (BUG-001).
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    // Guide step 1 lights up the whole grid: remember where it is.
                    .onGloballyPositioned { gridBounds = it.boundsInWindow() },
                contentPadding = PaddingValues(
                    start = Spacing.screen,
                    end = Spacing.screen,
                    top = Spacing.s,
                    // Leave room so the floating bar never hides the last row.
                    bottom = if (hasSelection) 200.dp else Spacing.xl,
                ),
                horizontalArrangement = Arrangement.spacedBy(Spacing.m),
                verticalItemSpacing = Spacing.m,
            ) {
                fullWidth("staples") {
                    StaplesRow(state.assumeStaples, state.stapleNames, onAssumeStaples, onEditStaples)
                }

                when {
                    state.status is DataStatus.Error -> fullWidth("error") {
                        InfoCard(
                            emoji = "⚠️",
                            title = stringResource(R.string.data_error_title),
                            message = state.status.message ?: stringResource(R.string.data_empty_book),
                        )
                    }
                    state.status is DataStatus.Loading -> fullWidth("loading") {
                        InfoCard(
                            emoji = "📖",
                            title = stringResource(R.string.data_loading_title),
                            message = stringResource(R.string.data_loading_message),
                        )
                    }
                    state.showNoResults -> fullWidth("empty") {
                        NoResults(query = state.query, onReset = {
                            onQueryChange("")
                            if (state.selectedCategory != null) onCategory(state.selectedCategory)
                        })
                    }
                }

                // The tiles. key = id lets Compose animate tiles in/out instead of redrawing all.
                items(state.visibleIngredients, key = { it.id }, contentType = { "tile" }) { ingredient ->
                    val selected = ingredient.id in state.selectedIds
                    IngredientTile(
                        ingredient = ingredient,
                        selected = selected,
                        onToggle = {
                            haptics.performHapticFeedback(
                                if (selected) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn,
                            )
                            onToggle(ingredient.id)
                        },
                        modifier = Modifier.animateItem(Motion.fadeQuick(), Motion.itemMove(), Motion.fadeQuick()),
                    )
                }
            }
        }

        // The floating bar: slides up from the bottom when the first ingredient is picked.
        // imePadding = while the keyboard is open (you're searching), the bar sits just ABOVE
        // the keyboard instead of hiding behind it (BUG-001). It follows the keyboard smoothly.
        // offset = it also steps up while an "… deleted · Undo" message shows (SnackbarLift.kt).
        AnimatedVisibility(
            visible = hasSelection,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .imePadding()
                .offset { IntOffset(0, -snackbarLift.value.roundToPx()) },
            enter = slideInVertically(Motion.gentle()) { it } + fadeIn(Motion.fadeQuick()),
            exit = slideOutVertically(Motion.gentle()) { it } + fadeOut(Motion.fadeQuick()),
        ) {
            SelectionBar(
                selected = state.selectedIngredients,
                readyCount = state.readyCount,
                almostCount = state.almostCount,
                onClear = onClear,
                onFindDishes = onFindDishes,
                // Keyboard open = slim bar, so it never covers the search box on a small phone.
                compact = WindowInsets.isImeVisible,
                modifier = Modifier
                    .padding(horizontal = Spacing.m, vertical = Spacing.m)
                    // Guide step 2 points at this bar: remember where it is.
                    .onGloballyPositioned { barBounds = it.boundsInWindow() },
            )
        }

        // The quick guide lies on top of everything (last child of the Box = drawn last).
        if (guideStep != null) {
            val picking = guideStep == GuideStep.PICK
            GuideSpotlight(
                step = guideStep,
                target = if (picking) gridBounds else barBounds,
                title = stringResource(if (picking) R.string.guide_pick_title else R.string.guide_find_title),
                body = stringResource(if (picking) R.string.guide_pick_body else R.string.guide_find_body),
                onSkip = onSkipGuide,
                onNext = if (picking) onGuideNext else null,
                nextEnabled = hasSelection,
            )
        }
    }
}

/** Below this height (in dp) Kitchen shows only the small title bar (e.g. a phone turned sideways). */
private const val SHORT_SCREEN_DP = 520

/** Small helper: one grid item that spans the full width (all columns). */
private fun LazyStaggeredGridScope.fullWidth(
    key: String,
    content: @Composable () -> Unit,
) = item(key = key, span = StaggeredGridItemSpan.FullLine, contentType = key) { content() }

/** "All · Vegetables · Dals & Pulses · …" scrollable sideways. */
@Composable
private fun CategoryChips(categories: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val chipColors = FilterChipDefaults.filterChipColors(
        containerColor = colors.surfaceContainerLowest,
        selectedContainerColor = colors.secondaryContainer,
        selectedLabelColor = colors.onSecondaryContainer,
    )
    val allLabel = stringResource(R.string.kitchen_category_all)
    LazyRow(
        contentPadding = PaddingValues(horizontal = Spacing.screen),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        item(key = "all") {
            FilterChip(
                selected = selected == null,
                onClick = { if (selected != null) onSelect(selected) }, // selecting the current chip again = All
                label = { Text(allLabel) },
                shape = PillShape,
                colors = chipColors,
                border = null,
            )
        }
        items(categories, key = { it }) { category ->
            FilterChip(
                selected = category == selected,
                onClick = { onSelect(category) },
                label = { Text(categoryLabel(category)) },
                shape = PillShape,
                colors = chipColors,
                border = null,
            )
        }
    }
}

/** "I have basic masala & staples" switch, with an ⓘ that lists the staples (and opens the page to change them). */
@Composable
private fun StaplesRow(checked: Boolean, stapleNames: List<String>, onChange: (Boolean) -> Unit, onEdit: () -> Unit) {
    var showInfo by rememberSaveable { mutableStateOf(false) }
    val label = stringResource(R.string.kitchen_staples_label)

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        // The whole row is one switch for TalkBack and for your thumb.
        // (checked = …) also makes TalkBack say if it is on or off.
        checked = checked,
        onCheckedChange = onChange,
        modifier = Modifier.fillMaxWidth().semantics { role = Role.Switch },
    ) {
        Row(
            Modifier.padding(start = Spacing.l, end = Spacing.s, top = Spacing.xs, bottom = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { showInfo = true }) {
                Icon(Icons.Outlined.Info, contentDescription = stringResource(R.string.kitchen_staples_info))
            }
            Switch(checked = checked, onCheckedChange = null) // the Surface handles the tap
        }
    }

    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text(stringResource(R.string.ok)) } },
            dismissButton = {
                TextButton(onClick = { showInfo = false; onEdit() }) { Text(stringResource(R.string.staples_change)) }
            },
            title = { Text(stringResource(R.string.kitchen_staples_dialog_title)) },
            text = {
                Text(
                    stringResource(R.string.kitchen_staples_dialog_message) + "\n\n" + stapleNames.joinToString(", "),
                    // Scrolls when the list is long (your own staples, big font, small phone).
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
        )
    }
}

/** Shown when the search/chip hides every tile. */
@Composable
private fun NoResults(query: String, onReset: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        InfoCard(
            emoji = "🔍",
            title = if (query.isBlank()) stringResource(R.string.kitchen_empty_category_title)
            else stringResource(R.string.kitchen_no_results_title, query.trim()),
            message = stringResource(R.string.kitchen_no_results_message),
        )
        OutlinedButton(onClick = onReset, shape = PillShape) {
            Text(stringResource(R.string.kitchen_show_all))
        }
    }
}

/** Picks "Good morning" / "Good afternoon" / "Good evening" from the hour (0–23). */
private fun greetingFor(hour: Int): Int = when (hour) {
    in 5..11 -> R.string.greeting_morning
    in 12..16 -> R.string.greeting_afternoon
    else -> R.string.greeting_evening
}

// ── Previews: see the screen in Android Studio's Design/Split view without running the app ──

private val previewIngredients = listOf(
    Ingredient("potato", "Potato", "Vegetables", "🥔"),
    Ingredient("brinjal", "Brinjal", "Vegetables", "🍆"),
    Ingredient("onion", "Onion", "Vegetables", "🧅"),
    Ingredient("okra", "Okra", "Vegetables", null),
    Ingredient("rajma", "Rajma", "Dals & Pulses", "🫘"),
    Ingredient("milk", "Milk", "Dairy", "🥛"),
)

@Preview(name = "Kitchen · light", showBackground = true, heightDp = 800)
@Preview(name = "Kitchen · dark", showBackground = true, heightDp = 800, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun KitchenScreenPreview() {
    IngredientoTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            KitchenContent(
                state = KitchenUiState(
                    status = DataStatus.Ready(61, 32),
                    visibleIngredients = previewIngredients,
                    selectedIds = setOf("brinjal", "onion", "potato"),
                    selectedIngredients = previewIngredients.take(3),
                    readyCount = 2,
                    almostCount = 5,
                ),
                showGuide = false, guidePressedNext = false, onGuideNext = {}, onSkipGuide = {},
                onToggle = {}, onClear = {}, onQueryChange = {}, onCategory = {},
                onAssumeStaples = {}, onFindDishes = {}, onOpenSettings = {}, onEditStaples = {},
            )
        }
    }
}
