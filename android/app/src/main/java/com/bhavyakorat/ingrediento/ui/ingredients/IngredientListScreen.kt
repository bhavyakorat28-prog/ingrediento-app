package com.bhavyakorat.ingrediento.ui.ingredients

/*
 * IngredientListScreen: Studio -> Ingredients. Every ingredient, grouped by category
 * (Vegetables, Dals…), with a search box. Each row shows the emoji, the English name, the
 * Hindi · Gujarati names, and small badges (Mine / Edited / Staple). A reminder appears when
 * a Hindi or Gujarati name is still missing.
 * Tap a row -> the ingredient editor. ＋ New ingredient -> an empty editor.
 */

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bhavyakorat.ingrediento.R
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.IngredientText
import com.bhavyakorat.ingrediento.ui.components.AddFab
import com.bhavyakorat.ingrediento.ui.components.InfoCard
import com.bhavyakorat.ingrediento.ui.components.maxLinesFor
import com.bhavyakorat.ingrediento.ui.components.PillSearchField
import com.bhavyakorat.ingrediento.ui.components.categoryLabel
import com.bhavyakorat.ingrediento.ui.kitchen.IngredientEmoji
import com.bhavyakorat.ingrediento.ui.theme.IngredientoTheme
import com.bhavyakorat.ingrediento.ui.theme.PillShape
import com.bhavyakorat.ingrediento.ui.theme.Spacing
import com.bhavyakorat.ingrediento.ui.theme.Motion

@Composable
fun IngredientListScreen(
    viewModel: IngredientListViewModel,
    onBack: () -> Unit,
    onOpenIngredient: (String) -> Unit,
    onNewIngredient: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    IngredientListContent(state.copy(query = query), viewModel::onQueryChange, onBack, onOpenIngredient, onNewIngredient, modifier)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IngredientListContent(
    state: IngredientListUiState,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    onOpenIngredient: (String) -> Unit,
    onNewIngredient: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.ingredients_title) + if (state.total > 0) " · ${state.total}" else "",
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
                query = state.query,
                onQueryChange = onQueryChange,
                placeholder = stringResource(R.string.ingredients_search_hint),
                modifier = Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.s),
            )
            LazyColumn(
                Modifier.fillMaxSize(),
                // Room at the bottom so the ＋ button never hides the last row.
                contentPadding = PaddingValues(start = Spacing.screen, end = Spacing.screen, top = Spacing.s, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                if (!state.loading && state.isEmpty) {
                    item(key = "empty") {
                        InfoCard(
                            emoji = "🔍",
                            title = stringResource(R.string.ingredients_empty_title, state.query.trim()),
                            message = stringResource(R.string.ingredients_empty_message),
                            modifier = Modifier.animateItem(Motion.fadeQuick(), Motion.itemMove(), Motion.fadeQuick()),
                        )
                    }
                }
                for (group in state.groups) {
                    if (group.category != null && group.rows.isNotEmpty()) {
                        item(key = "title-${group.category}", contentType = "title") {
                            Text(
                                categoryLabel(group.category),
                                style = MaterialTheme.typography.labelLarge,
                                color = IngredientoTheme.colors.ready,
                                modifier = Modifier
                                    .animateItem(Motion.fadeQuick(), Motion.itemMove(), Motion.fadeQuick())
                                    .padding(start = Spacing.s, top = Spacing.m)
                                    .semantics { heading() },
                            )
                        }
                    }
                    items(group.rows, key = { it.ingredient.id }, contentType = { "row" }) { row ->
                        IngredientListRow(row, onClick = { onOpenIngredient(row.ingredient.id) }, modifier = Modifier.animateItem(Motion.fadeQuick(), Motion.itemMove(), Motion.fadeQuick()))
                    }
                }
            }
        }
        AddFab(
            label = stringResource(R.string.ingredients_new),
            onClick = onNewIngredient,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(Spacing.screen),
        )
    }
}

@Composable
private fun IngredientListRow(row: IngredientRow, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val ingredient = row.ingredient
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = colors.surfaceContainerLowest,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m),
            horizontalArrangement = Arrangement.spacedBy(Spacing.l),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = IngredientoTheme.colors.categoryTint(ingredient.category),
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) { IngredientEmoji(ingredient, size = 26) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(ingredient.name, style = MaterialTheme.typography.titleMedium, color = colors.onSurface, maxLines = maxLinesFor(2), overflow = TextOverflow.Ellipsis)
                if (row.translatedNames.isNotEmpty()) {
                    Text(row.translatedNames, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
                if (row.missingTranslation) {
                    Text(
                        stringResource(R.string.ingredients_missing_translation),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.tertiary,
                    )
                }
                val showBadges = ingredient.isUserCreated || ingredient.isUserModified || ingredient.isStaple
                if (showBadges) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                        modifier = Modifier.padding(top = Spacing.xs),
                    ) {
                        if (ingredient.isUserCreated) SmallBadge(stringResource(R.string.studio_badge_mine), colors.primaryContainer, colors.onPrimaryContainer)
                        if (ingredient.isUserModified) SmallBadge(stringResource(R.string.studio_badge_edited), colors.secondaryContainer, colors.onSecondaryContainer)
                        if (ingredient.isStaple) SmallBadge(stringResource(R.string.ingredients_badge_staple), colors.surfaceContainerHigh, colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallBadge(text: String, container: Color, content: Color) {
    Surface(shape = PillShape, color = container, contentColor = content) {
        Text(text, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = Spacing.s + 2.dp, vertical = 2.dp))
    }
}

@Preview(name = "Ingredients · light", showBackground = true)
@Preview(name = "Ingredients · dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun IngredientListPreview() {
    val all = listOf(
        Ingredient("potato", "Potato", "Vegetables", "🥔", translations = mapOf("hi" to IngredientText("आलू"), "gu" to IngredientText("બટાકા"))),
        Ingredient("kokum", "Kokum", "Others", isUserCreated = true),
        Ingredient("salt", "Salt", "Spices & Masala", "🧂", isStaple = true, isUserModified = true),
    )
    IngredientoTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            IngredientListContent(buildIngredientList(all, ""), {}, {}, {}, {})
        }
    }
}
