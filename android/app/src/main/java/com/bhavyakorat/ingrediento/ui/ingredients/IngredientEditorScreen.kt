package com.bhavyakorat.ingrediento.ui.ingredients

/*
 * IngredientEditorScreen: add or change ONE ingredient.
 *
 *   ✕  New ingredient / Edit ingredient                 [Save]
 *   ( 🥔 )  live preview of the tile
 *   Name (English) · Name in Hindi · Name in Gujarati
 *   Category chips · Emoji · Other names · "Every kitchen has this" switch
 *   [Delete ingredient]   (only your own ingredients)
 *
 * Errors show only after the first Save. Leaving with changes asks "Discard changes?".
 * After Save it closes; when it was opened from the recipe editor's picker, the recipe
 * editor adds the new ingredient by itself (see AppNavHost, NEW_INGREDIENT_ID).
 */

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bhavyakorat.ingrediento.R
import com.bhavyakorat.ingrediento.domain.IngredientSearch
import com.bhavyakorat.ingrediento.ui.components.InfoCard
import com.bhavyakorat.ingrediento.ui.components.categoryLabel
import com.bhavyakorat.ingrediento.ui.components.rememberIngredientIcon
import com.bhavyakorat.ingrediento.ui.kitchen.IngredientEmoji
import com.bhavyakorat.ingrediento.ui.components.SwitchRow
import com.bhavyakorat.ingrediento.ui.theme.IngredientoTheme
import com.bhavyakorat.ingrediento.ui.theme.Spacing

/**
 * @param onSaved runs with the ingredient's id after Save (then the screen should close).
 * @param onClose closes without saving (after "Discard changes?" when needed) or after Delete.
 */
@Composable
fun IngredientEditorScreen(
    viewModel: IngredientEditorViewModel,
    onSaved: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var askDiscard by rememberSaveable { mutableStateOf(false) }
    var askDelete by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.savedId) { state.savedId?.let(onSaved) }
    LaunchedEffect(state.deleted) { if (state.deleted) onClose() }

    val done = state.savedId != null || state.deleted
    val tryClose = { if (state.hasChanges && !done) askDiscard = true else onClose() }
    BackHandler(enabled = state.hasChanges && !done) { askDiscard = true }

    IngredientEditorContent(
        state = state,
        onClose = tryClose,
        onSave = viewModel::save,
        onEdit = viewModel::edit,
        onDelete = { askDelete = true },
        modifier = modifier,
    )

    if (askDelete) {
        AlertDialog(
            onDismissRequest = { askDelete = false },
            title = { Text(stringResource(R.string.ingredient_delete_title, state.draft.name.trim())) },
            text = { Text(stringResource(R.string.ingredient_delete_message)) },
            confirmButton = {
                TextButton(
                    onClick = { askDelete = false; viewModel.delete() },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.editor_delete_confirm)) }
            },
            dismissButton = { TextButton(onClick = { askDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (askDiscard) {
        AlertDialog(
            onDismissRequest = { askDiscard = false },
            title = { Text(stringResource(R.string.editor_discard_title)) },
            text = { Text(stringResource(R.string.editor_discard_message)) },
            confirmButton = { TextButton(onClick = { askDiscard = false; onClose() }) { Text(stringResource(R.string.editor_discard)) } },
            dismissButton = { TextButton(onClick = { askDiscard = false }) { Text(stringResource(R.string.editor_keep_editing)) } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IngredientEditorContent(
    state: IngredientEditorUiState,
    onClose: () -> Unit,
    onSave: () -> Unit,
    onEdit: ((IngredientDraft) -> IngredientDraft) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    stringResource(if (state.isNew) R.string.ingredient_editor_title_new else R.string.ingredient_editor_title_edit),
                    color = IngredientoTheme.colors.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            navigationIcon = {
                IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.editor_close)) }
            },
            actions = {
                if (!state.loading && !state.notFound) {
                    FilledTonalButton(onClick = onSave, enabled = !state.saving, modifier = Modifier.padding(end = Spacing.s)) {
                        if (state.saving) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        else Text(stringResource(R.string.editor_save))
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        )
        when {
            state.loading -> Unit
            state.notFound -> InfoCard(
                emoji = "🔍",
                title = stringResource(R.string.detail_not_found_title),
                message = stringResource(R.string.ingredient_not_found),
                modifier = Modifier.padding(Spacing.screen),
            )
            else -> IngredientForm(state, onEdit, onDelete)
        }
    }
}

@Composable
private fun IngredientForm(
    state: IngredientEditorUiState,
    onEdit: ((IngredientDraft) -> IngredientDraft) -> Unit,
    onDelete: () -> Unit,
) {
    val draft = state.draft
    fun shows(problem: IngredientProblem) = state.showProblems && problem in state.problems

    Column(
        Modifier
            .fillMaxSize()
            .imePadding()   // the keyboard never covers the box you type in
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = Spacing.screen, end = Spacing.screen, bottom = Spacing.xxxl),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        // Live preview: what the Kitchen tile will look like.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = IngredientoTheme.colors.categoryTint(draft.category),
                modifier = Modifier.size(72.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    IngredientEmoji(draft.toIngredient(draft.id ?: "new"), size = 36)
                }
            }
            Text(
                draft.name.trim().ifEmpty { "…" },
                style = MaterialTheme.typography.headlineSmall,
                color = IngredientoTheme.colors.title,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        if (!state.isNew && !state.isMine) Note(stringResource(R.string.ingredient_builtin_note))

        TextBox(
            label = stringResource(R.string.ingredient_name),
            value = draft.name,
            onValueChange = { text -> onEdit { it.copy(name = text) } },
            error = when {
                shows(IngredientProblem.NO_NAME) -> stringResource(R.string.ingredient_error_name)
                shows(IngredientProblem.NAME_TAKEN) -> stringResource(R.string.ingredient_error_name_taken)
                else -> null
            },
        )
        TextBox(stringResource(R.string.ingredient_name_hi), draft.nameHi, { text -> onEdit { it.copy(nameHi = text) } })
        TextBox(stringResource(R.string.ingredient_name_gu), draft.nameGu, { text -> onEdit { it.copy(nameGu = text) } })
        Hint(stringResource(R.string.ingredient_translation_hint))

        SectionTitle(stringResource(R.string.ingredient_category))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            // Kitchen's categories, plus this ingredient's own one if it is something else.
            val categories = (IngredientSearch.CATEGORY_ORDER + draft.category).distinct()
            for (category in categories) {
                FilterChip(
                    selected = draft.category == category,
                    onClick = { onEdit { it.copy(category = category) } },
                    label = { Text(categoryLabel(category)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                )
            }
        }

        TextBox(
            label = stringResource(R.string.ingredient_emoji),
            value = draft.emoji,
            onValueChange = { text -> onEdit { it.copy(emoji = text) } },
            error = if (shows(IngredientProblem.EMOJI_TOO_LONG)) stringResource(R.string.ingredient_error_emoji) else null,
            capitalize = false,
        )
        // With its own icon the emoji isn't shown anywhere: say so, or typing one seems broken.
        val hasIcon = draft.id?.let { rememberIngredientIcon(it) } != null
        Hint(stringResource(if (hasIcon) R.string.ingredient_emoji_icon_hint else R.string.ingredient_emoji_hint))

        TextBox(
            label = stringResource(R.string.ingredient_aliases),
            value = draft.aliases,
            onValueChange = { text -> onEdit { it.copy(aliases = text) } },
            capitalize = false,
            singleLine = false,
        )
        Hint(stringResource(R.string.ingredient_aliases_hint))

        Spacer(Modifier.height(Spacing.s))
        SwitchRow(
            title = stringResource(R.string.ingredient_staple),
            hint = stringResource(R.string.ingredient_staple_hint),
            checked = draft.isStaple,
            onChange = { on -> onEdit { it.copy(isStaple = on) } },
            titleStyle = MaterialTheme.typography.titleMedium,
        )

        if (state.saveFailed) ErrorText(stringResource(R.string.editor_save_failed))

        // Delete: only your own ingredients (built-in ones would come back with app updates).
        if (state.isMine) {
            Spacer(Modifier.height(Spacing.l))
            OutlinedButton(
                onClick = onDelete,
                enabled = !state.deleting && !state.saving,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(Spacing.s))
                Text(stringResource(R.string.ingredient_delete))
            }
            if (state.usedByRecipes > 0) {
                ErrorText(pluralStringResource(R.plurals.ingredient_used_by, state.usedByRecipes, state.usedByRecipes))
            }
            if (state.deleteFailed) ErrorText(stringResource(R.string.editor_delete_failed))
        }
    }
}

/** One text box with its label and (after Save) its error under it. */
@Composable
private fun TextBox(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    error: String? = null,
    capitalize: Boolean = true,
    singleLine: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(
            capitalization = if (capitalize) KeyboardCapitalization.Words else KeyboardCapitalization.None,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = IngredientoTheme.colors.title,
        modifier = Modifier.padding(top = Spacing.s).semantics { heading() },
    )
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ErrorText(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
}

@Composable
private fun Note(text: String) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(Spacing.m))
    }
}

@Preview(name = "Ingredient editor · light", showBackground = true, heightDp = 1400)
@Preview(name = "Ingredient editor · dark", showBackground = true, heightDp = 1400, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun IngredientEditorPreview() {
    IngredientoTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            IngredientEditorContent(
                state = IngredientEditorUiState(
                    loading = false,
                    draft = IngredientDraft(id = "kokum", name = "Kokum", nameHi = "कोकम", category = "Others", emoji = "🟣", aliases = "amsul"),
                    isMine = true,
                    usedByRecipes = 2,
                ),
                onClose = {}, onSave = {}, onEdit = {}, onDelete = {},
            )
        }
    }
}
