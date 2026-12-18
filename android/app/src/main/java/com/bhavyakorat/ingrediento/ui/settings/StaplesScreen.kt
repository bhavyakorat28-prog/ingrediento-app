package com.bhavyakorat.ingrediento.ui.settings

/*
 * StaplesScreen: Settings -> "Always at home" (also from the ⓘ on Kitchen).
 * Tick what is always in your kitchen (salt, oil, haldi…). Dishes then count those as
 * already there, so you don't have to tap them every time.
 *
 *   [switch] I have basic masala & staples
 *   11 always at home            [Back to the usual list]   ← only after you changed something
 *   Spices & Masala
 *     🧂 Salt              ☑
 *     …
 * The ticks stay visible but greyed while the switch is off (they don't count then).
 */

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bhavyakorat.ingrediento.R
import com.bhavyakorat.ingrediento.domain.StapleChoices
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.ui.components.InfoCard
import com.bhavyakorat.ingrediento.ui.components.PillSearchField
import com.bhavyakorat.ingrediento.ui.components.SwitchRow
import com.bhavyakorat.ingrediento.ui.components.categoryLabel
import com.bhavyakorat.ingrediento.ui.kitchen.IngredientEmoji
import com.bhavyakorat.ingrediento.ui.theme.IngredientoTheme
import com.bhavyakorat.ingrediento.ui.theme.Motion
import com.bhavyakorat.ingrediento.ui.theme.Spacing

@Composable
fun StaplesScreen(viewModel: StaplesViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    StaplesContent(
        state = state,
        query = query,
        onQueryChange = viewModel::onQueryChange,
        onAssumeStaples = viewModel::setAssumeStaples,
        onAtHome = viewModel::setAtHome,
        onUsualList = viewModel::backToUsualList,
        onBack = onBack,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaplesContent(
    state: StaplesUiState,
    query: String,
    onQueryChange: (String) -> Unit,
    onAssumeStaples: (Boolean) -> Unit,
    onAtHome: (Ingredient, Boolean) -> Unit,
    onUsualList: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val list = rememberLazyListState()
    // New search text: back to the top, where the best match is.
    LaunchedEffect(query) { if (query.isNotBlank()) list.scrollToItem(0) }
    Column(modifier.fillMaxSize().imePadding()) {
        TopAppBar(
            title = {
                Text(
                    stringResource(R.string.staples_title),
                    color = IngredientoTheme.colors.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.detail_back))
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        )
        PillSearchField(
            query = query,
            onQueryChange = onQueryChange,
            placeholder = stringResource(R.string.ingredients_search_hint),
            modifier = Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.s),
        )
        val bottomBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LazyColumn(
            Modifier.fillMaxSize(),
            state = list,
            contentPadding = PaddingValues(
                start = Spacing.screen, end = Spacing.screen, top = Spacing.s, bottom = bottomBar + Spacing.xl,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            if (state.loading) return@LazyColumn

            // The switch and the summary step aside while you search.
            if (query.isBlank()) {
                item(key = "switch") {
                    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLowest) {
                        SwitchRow(
                            title = stringResource(R.string.kitchen_staples_label),
                            hint = stringResource(R.string.staples_hint),
                            checked = state.assumeStaples,
                            onChange = onAssumeStaples,
                            titleStyle = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(Spacing.l),
                        )
                    }
                }
                item(key = "summary") {
                    FlowRow(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = Spacing.s),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            pluralStringResource(R.plurals.staples_count, state.atHomeCount, state.atHomeCount),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (!state.isUsualList) {
                            TextButton(onClick = onUsualList) { Text(stringResource(R.string.staples_usual)) }
                        }
                    }
                }
            }

            if (state.groups.isEmpty()) {
                item(key = "empty") {
                    InfoCard(
                        emoji = "🔍",
                        title = stringResource(R.string.ingredients_empty_title, query.trim()),
                        message = stringResource(R.string.staples_empty_message),
                    )
                }
            }
            for (group in state.groups) {
                if (group.category != null) {
                    item(key = "title-${group.category}", contentType = "title") {
                        Text(
                            categoryLabel(group.category),
                            style = MaterialTheme.typography.labelLarge,
                            color = IngredientoTheme.colors.ready,
                            modifier = Modifier.padding(start = Spacing.s, top = Spacing.m).semantics { heading() },
                        )
                    }
                }
                items(group.rows, key = { it.ingredient.id }, contentType = { "row" }) { row ->
                    StapleLine(
                        row = row,
                        counts = state.assumeStaples,
                        onChange = { atHome ->
                            haptics.performHapticFeedback(if (atHome) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                            onAtHome(row.ingredient, atHome)
                        },
                        modifier = Modifier.animateItem(Motion.fadeQuick(), Motion.itemMove(), Motion.fadeQuick()),
                    )
                }
            }
        }
    }
}

/** 🧂 Salt ☑ : the whole row is the tick box. Greyed (but still tappable) while the switch is off. */
@Composable
private fun StapleLine(row: StapleRow, counts: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        checked = row.atHome,
        onCheckedChange = onChange,
        shape = MaterialTheme.shapes.medium,
        color = if (row.atHome && counts) colors.secondaryContainer else colors.surfaceContainerLowest,
        contentColor = if (row.atHome && counts) colors.onSecondaryContainer else colors.onSurface,
        modifier = modifier.fillMaxWidth().semantics { role = Role.Checkbox },
    ) {
        Row(
            Modifier.heightIn(min = 56.dp).padding(horizontal = Spacing.m, vertical = Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Box(Modifier.widthIn(min = 36.dp), contentAlignment = Alignment.Center) { IngredientEmoji(row.ingredient, size = 24) }
            Text(row.ingredient.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Checkbox(checked = row.atHome, onCheckedChange = null, enabled = counts)
        }
    }
}

@Preview(name = "Always at home · light", showBackground = true)
@Preview(name = "Always at home · dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun StaplesPreview() {
    val all = listOf(
        Ingredient("salt", "Salt", "Spices & Masala", "🧂", isStaple = true),
        Ingredient("hing", "Hing (Asafoetida)", "Spices & Masala", isStaple = true),
        Ingredient("potato", "Potato", "Vegetables", "🥔"),
    )
    IngredientoTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            StaplesContent(
                state = buildStaples(all, StapleChoices(added = setOf("potato"), removed = setOf("hing")), assumeStaples = true, query = ""),
                query = "", onQueryChange = {}, onAssumeStaples = {}, onAtHome = { _, _ -> }, onUsualList = {}, onBack = {},
            )
        }
    }
}
