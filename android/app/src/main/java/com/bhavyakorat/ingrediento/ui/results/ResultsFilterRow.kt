package com.bhavyakorat.ingrediento.ui.results

/*
 * ResultsFilterRow: the filter chips above the dishes.
 *
 *   (✕ Clear filters) (Veg) (Vegan) (No onion or garlic) (Breakfast) (Snack) (Region ▾)
 *
 * With hundreds of recipes, potato + onion alone finds a very long list; these chips make it short.
 * Only useful chips are shown (buildResults decides which ones). They scroll sideways.
 * "Region ▾" opens a small menu, because there are too many regions for chips.
 */

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.bhavyakorat.ingrediento.R
import com.bhavyakorat.ingrediento.domain.Diet
import com.bhavyakorat.ingrediento.domain.model.MealType
import com.bhavyakorat.ingrediento.ui.components.dietLabel
import com.bhavyakorat.ingrediento.ui.components.mealLabel
import com.bhavyakorat.ingrediento.ui.components.regionLabel
import com.bhavyakorat.ingrediento.ui.theme.Motion
import com.bhavyakorat.ingrediento.ui.theme.Spacing

/** What the chips can do (KitchenViewModel has the real functions; previews use these empty ones). */
class FilterActions(
    val onDiet: (Diet) -> Unit = {},
    val onMeal: (MealType) -> Unit = {},
    /** null = any region. */
    val onRegion: (String?) -> Unit = {},
    val onClear: () -> Unit = {},
)

@Composable
fun ResultsFilterRow(
    options: FilterOptions,
    filter: ResultsFilter,
    actions: FilterActions,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = Spacing.screen),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        if (filter.isOn) {
            item(key = "clear") {
                Chip(
                    text = stringResource(R.string.results_filter_clear),
                    selected = false,
                    onClick = actions.onClear,
                    icon = Icons.Rounded.Close,
                    modifier = Modifier.animateItem(Motion.fadeQuick(), Motion.itemMove(), Motion.fadeQuick()),
                )
            }
        }
        items(options.diets, key = { "diet-$it" }) { diet ->
            Chip(dietLabel(diet), selected = diet in filter.diets, onClick = { actions.onDiet(diet) })
        }
        items(options.meals, key = { "meal-$it" }) { meal ->
            Chip(mealLabel(meal), selected = meal == filter.meal, onClick = { actions.onMeal(meal) })
        }
        if (options.regions.size > 1) {
            item(key = "region") { RegionChip(options.regions, filter.region, actions.onRegion) }
        }
    }
}

/** "Region ▾", or the picked region. Opens the menu. */
@Composable
private fun RegionChip(regions: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Chip(
            text = selected?.let { regionLabel(it) } ?: stringResource(R.string.results_filter_region),
            selected = selected != null,
            onClick = { open = true },
            trailingIcon = Icons.Rounded.ArrowDropDown,
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            (listOf<String?>(null) + regions).forEach { region ->
                DropdownMenuItem(
                    text = { Text(region?.let { regionLabel(it) } ?: stringResource(R.string.results_filter_any_region)) },
                    onClick = { open = false; onSelect(region) },
                    trailingIcon = if (region == selected) {
                        { Icon(Icons.Rounded.Check, contentDescription = null) }
                    } else null,
                )
            }
        }
    }
}

/** One chip, in the same look as the chips in Recipe Studio. */
@Composable
private fun Chip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
) {
    val colors = MaterialTheme.colorScheme
    val size = Modifier.size(FilterChipDefaults.IconSize)
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text) },
        leadingIcon = icon?.let { { Icon(it, contentDescription = null, size) } },
        trailingIcon = trailingIcon?.let { { Icon(it, contentDescription = null, size) } },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = colors.surfaceContainerLowest,
            selectedContainerColor = colors.secondaryContainer,
            selectedLabelColor = colors.onSecondaryContainer,
            selectedTrailingIconColor = colors.onSecondaryContainer,
        ),
        border = null,
        modifier = modifier,
    )
}
