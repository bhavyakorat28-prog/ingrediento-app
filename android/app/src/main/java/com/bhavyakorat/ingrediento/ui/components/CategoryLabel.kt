package com.bhavyakorat.ingrediento.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.bhavyakorat.ingrediento.R

/**
 * The text for an ingredient category, in the app's language (Kitchen chips, the ingredient
 * list and the ingredient editor). recipes.json keeps the English names (they're ids too);
 * a category we don't know yet (one Bhavya adds later) shows as written.
 */
@Composable
fun categoryLabel(category: String): String = when (category) {
    "Vegetables" -> stringResource(R.string.category_vegetables)
    "Dals & Pulses" -> stringResource(R.string.category_dals)
    "Grains & Flours" -> stringResource(R.string.category_grains)
    "Dairy" -> stringResource(R.string.category_dairy)
    "Fruits & Nuts" -> stringResource(R.string.category_fruits_nuts)
    "Meat, Fish & Eggs" -> stringResource(R.string.category_meat)
    "Spices & Masala" -> stringResource(R.string.category_spices)
    "Others" -> stringResource(R.string.category_others)
    else -> category
}
