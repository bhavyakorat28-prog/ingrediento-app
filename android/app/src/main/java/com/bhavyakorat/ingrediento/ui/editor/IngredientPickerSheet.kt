package com.bhavyakorat.ingrediento.ui.editor

/*
 * IngredientPickerSheet: the panel that slides up from the bottom when you tap
 * "Add ingredients" in the recipe editor.
 *
 * - Search works like on the Kitchen screen (aloo, pyaaz, आलू… via IngredientSearch).
 * - Tap an ingredient to add it (✓ appears); tap again to take it out. You can add
 *   several in one go, then tap Done (or swipe the panel down).
 * - Not in the list? The last row "＋ Add "kokum" as a new ingredient" opens the
 *   ingredient editor (pre-filled with what you typed); after Save it is added to the recipe.
 * - The editor opens it twice over: once for main ingredients and once for "Masala &
 *   basics" (salt, oil, haldi…). [all] is already only the right group; [title] says which.
 */

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bhavyakorat.ingrediento.R
import com.bhavyakorat.ingrediento.domain.IngredientSearch
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.ui.components.PillSearchField
import com.bhavyakorat.ingrediento.ui.kitchen.IngredientEmoji
import com.bhavyakorat.ingrediento.ui.theme.IngredientoTheme
import com.bhavyakorat.ingrediento.ui.theme.Spacing
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IngredientPickerSheet(
    title: String,
    all: List<Ingredient>,
    chosenIds: Set<String>,
    onToggle: (String) -> Unit,
    onDismiss: () -> Unit,
    /** "＋ New ingredient" with the search text. The sheet slides away first. */
    onAddNew: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(all, query) { IngredientSearch.filter(all, query, category = null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.screen),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                color = IngredientoTheme.colors.title,
                modifier = Modifier.weight(1f),
            )
            // Hide with the slide-down animation first, then remove the sheet.
            TextButton(onClick = { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } }) {
                Text(stringResource(R.string.editor_picker_done))
            }
        }
        PillSearchField(
            query = query,
            onQueryChange = { query = it },
            placeholder = stringResource(R.string.kitchen_search_hint),
            modifier = Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.s),
        )
        LazyColumn(
            Modifier.heightIn(max = 520.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            items(shown, key = { it.id }) { ingredient ->
                PickerRow(ingredient, chosen = ingredient.id in chosenIds, onClick = { onToggle(ingredient.id) })
            }
            item(key = "add-new") {
                val text = if (query.isBlank()) stringResource(R.string.ingredients_new)
                else stringResource(R.string.picker_add_new, query.trim())
                Surface(
                    onClick = { scope.launch { sheetState.hide() }.invokeOnCompletion { onAddNew(query.trim()) } },
                    color = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.primary,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.m),
                ) {
                    Row(Modifier.padding(Spacing.m), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(Spacing.m))
                        Text(text, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            item(key = "bottom-space") { Spacer(Modifier.padding(bottom = Spacing.xxl)) }
        }
    }
}

@Composable
private fun PickerRow(ingredient: Ingredient, chosen: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        color = if (chosen) colors.secondaryContainer else colors.surface.copy(alpha = 0f),
        contentColor = if (chosen) colors.onSecondaryContainer else colors.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.m)
            .semantics { selected = chosen },
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(
            Modifier.padding(horizontal = Spacing.m, vertical = Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IngredientEmoji(ingredient, size = 24)
            Spacer(Modifier.width(Spacing.m))
            Text(ingredient.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            // ✓ shows it's in the recipe (plus the tinted row: not colour only).
            if (chosen) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = colors.primary)
        }
    }
}
