package com.bhavyakorat.ingrediento.ui.editor

/*
 * RecipeEditorScreen: add or change a recipe in Recipe Studio (no coding, no JSON).
 *
 *   ✕  Edit recipe                              [Save]
 *   ( English | हिंदी | ગુજરાતી )      ← which language the text boxes edit
 *   Details      name, description, time, servings, Veg/Non-veg, "Checked by a cook"
 *   Ingredients  🥔 Potato  [2 medium, cubed]  Optional ☐  ✕      [+ Add ingredients]
 *   Masala & basics
 *                🧂 Salt    [to taste]  (a pinch)(1/2 tsp)(1 tsp)(to taste)…   ← tap an amount
 *                (+ Oil) (+ Turmeric) (+ Red chilli powder) …   ← one tap adds the usual ones
 *                                                                 [+ More spices]
 *   Steps        (1) [Heat oil…]  ↑ ↓ 🗑                          [+ Add step]
 *
 * "Masala & basics" = spices + staples (Ingredient.isMasalaOrBasic). They get their own
 * section so a recipe always says HOW MUCH salt, oil, haldi… to use, not just the vegetables.
 * The amount chips also fill in the Hindi/Gujarati words (MASALA_QUANTITIES in RecipeDraft.kt).
 *
 * English = the main recipe: everything can be changed there.
 * हिंदी / ગુજરાતી = only the TEXT (name, description, quantities, steps). The English text is
 * shown under each box so you know what to translate. Empty boxes simply show English.
 *
 * Save checks the recipe first (RecipeDraft.problems) and shows friendly messages under the
 * fields. Leaving with unsaved changes (✕ or Back) asks "Discard changes?" first.
 * This file only DRAWS; RecipeEditorViewModel decides what happens.
 */

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bhavyakorat.ingrediento.R
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.SPICES_CATEGORY
import com.bhavyakorat.ingrediento.domain.model.isMasalaOrBasic
import com.bhavyakorat.ingrediento.ui.components.InfoCard
import com.bhavyakorat.ingrediento.ui.kitchen.IngredientEmoji
import com.bhavyakorat.ingrediento.ui.components.Choice
import com.bhavyakorat.ingrediento.ui.components.ChoiceRow
import com.bhavyakorat.ingrediento.ui.components.isLargeText
import com.bhavyakorat.ingrediento.ui.theme.IngredientoTheme
import com.bhavyakorat.ingrediento.ui.theme.Spacing
import com.bhavyakorat.ingrediento.ui.theme.Motion

/** The three text languages, with their names written in their own script. */
private val EDIT_LANGUAGES = listOf(ENGLISH to "English", "hi" to "हिंदी", "gu" to "ગુજરાતી")

/**
 * Entry point used by navigation. [onClose] goes back to Studio (after saving or discarding).
 * [onDeleted] runs after the recipe was deleted: it also closes the recipe page under the editor.
 */
@Composable
fun RecipeEditorScreen(
    viewModel: RecipeEditorViewModel,
    onClose: () -> Unit,
    onDeleted: () -> Unit,
    /** "＋ New ingredient" in the picker: (what you searched for, category or null). */
    onNewIngredient: (name: String, category: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var askDiscard by rememberSaveable { mutableStateOf(false) }
    var askDelete by rememberSaveable { mutableStateOf(false) }
    // Which ingredient panel is open: null = none, true = masala & basics, false = main ingredients.
    var picker by rememberSaveable { mutableStateOf<Boolean?>(null) }

    // Saved -> close the editor (Studio's list already shows the change).
    LaunchedEffect(state.saved) { if (state.saved) onClose() }
    // Deleted -> close (the app then shows "… deleted · Undo" at the bottom).
    LaunchedEffect(state.deleted) { if (state.deleted) onDeleted() }

    // Back (button or swipe) with unsaved changes -> ask first. No changes -> just leave.
    val done = state.saved || state.deleted
    val tryClose = { if (state.hasChanges && !done) askDiscard = true else onClose() }
    BackHandler(enabled = state.hasChanges && !done) { askDiscard = true }

    EditorContent(
        state = state,
        onClose = tryClose,
        onSave = viewModel::save,
        onLanguage = viewModel::setLanguage,
        onEdit = viewModel::edit,
        onAddIngredients = { masala -> picker = masala },
        onDelete = { askDelete = true },
        modifier = modifier,
    )

    picker?.let { masala ->
        IngredientPickerSheet(
            title = stringResource(if (masala) R.string.section_masala_basics else R.string.editor_picker_title),
            all = state.ingredientsById.values.filter { it.isMasalaOrBasic == masala },
            chosenIds = state.draft.ingredients.map { it.ingredientId }.toSet(),
            onToggle = { id ->
                viewModel.edit { d ->
                    if (d.ingredients.any { it.ingredientId == id }) d.withIngredientRemoved(id) else d.withIngredientAdded(id)
                }
            },
            onDismiss = { picker = null },
            onAddNew = { query ->
                picker = null
                onNewIngredient(query, if (masala) SPICES_CATEGORY else null)
            },
        )
    }

    if (askDelete) {
        val name = state.draft.name.ifBlank { stringResource(R.string.editor_this_recipe) }
        AlertDialog(
            onDismissRequest = { askDelete = false },
            title = { Text(stringResource(R.string.editor_delete_title, name)) },
            text = {
                // Built-in recipes: say clearly that app updates won't bring it back.
                Text(stringResource(if (state.isBuiltIn) R.string.editor_delete_message_builtin else R.string.editor_delete_message_mine))
            },
            confirmButton = {
                TextButton(
                    onClick = { askDelete = false; viewModel.delete() },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.editor_delete_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { askDelete = false }) { Text(stringResource(R.string.editor_delete_cancel)) }
            },
        )
    }

    if (askDiscard) {
        AlertDialog(
            onDismissRequest = { askDiscard = false },
            title = { Text(stringResource(R.string.editor_discard_title)) },
            text = { Text(stringResource(R.string.editor_discard_message)) },
            confirmButton = {
                TextButton(onClick = { askDiscard = false; onClose() }) { Text(stringResource(R.string.editor_discard)) }
            },
            dismissButton = {
                TextButton(onClick = { askDiscard = false }) { Text(stringResource(R.string.editor_keep_editing)) }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorContent(
    state: EditorUiState,
    onClose: () -> Unit,
    onSave: () -> Unit,
    onLanguage: (String) -> Unit,
    onEdit: ((RecipeDraft) -> RecipeDraft) -> Unit,
    onAddIngredients: (masala: Boolean) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    stringResource(if (state.isNew) R.string.editor_title_new else R.string.editor_title_edit),
                    color = IngredientoTheme.colors.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            navigationIcon = {
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.editor_close))
                }
            },
            actions = {
                if (!state.loading && !state.notFound) {
                    FilledTonalButton(
                        onClick = onSave,
                        enabled = !state.saving,
                        modifier = Modifier.padding(end = Spacing.s),
                    ) {
                        if (state.saving) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Text(stringResource(R.string.editor_save))
                        }
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        )

        when {
            state.loading -> Unit   // a blink: the recipe comes from the phone's own database
            state.notFound -> InfoCard(
                emoji = "🔍",
                title = stringResource(R.string.detail_not_found_title),
                message = stringResource(R.string.editor_not_found),
                modifier = Modifier.padding(Spacing.screen),
            )
            else -> EditorForm(state, onLanguage, onEdit, onAddIngredients, onDelete)
        }
    }
}

@Composable
private fun EditorForm(
    state: EditorUiState,
    onLanguage: (String) -> Unit,
    onEdit: ((RecipeDraft) -> RecipeDraft) -> Unit,
    onAddIngredients: (masala: Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    val draft = state.draft
    val lang = state.language
    val english = lang == ENGLISH
    // Errors appear only after the first Save press (see EditorUiState.showProblems).
    fun shows(problem: DraftProblem) = state.showProblems && problem in state.problems

    LazyColumn(
        modifier = Modifier.fillMaxSize().imePadding(),   // the keyboard never covers the box you type in
        contentPadding = PaddingValues(start = Spacing.screen, end = Spacing.screen, bottom = Spacing.xxxl),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        item(key = "language") {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                LanguageTabs(lang, onLanguage)
                if (!english) Hint(stringResource(R.string.editor_language_hint))
                if (state.saveFailed) ErrorText(stringResource(R.string.editor_save_failed))
                if (draft.isBuiltIn && !state.isNew && english) {
                    NoteCard(stringResource(R.string.editor_built_in_note))
                }
            }
        }

        // ---- Details ----
        item(key = "details-title") { SectionTitle(stringResource(R.string.editor_section_details)) }
        item(key = "name") {
            TextBox(
                value = if (english) draft.name else draft.nameTranslations[lang].orEmpty(),
                onChange = { text -> onEdit { it.withName(lang, text) } },
                label = stringResource(R.string.editor_name),
                english = draft.name.takeUnless { english },
                error = if (shows(DraftProblem.NAME_MISSING)) stringResource(R.string.editor_error_name) else null,
                capitalization = KeyboardCapitalization.Words,
            )
        }
        item(key = "description") {
            TextBox(
                value = if (english) draft.description else draft.descriptionTranslations[lang].orEmpty(),
                onChange = { text -> onEdit { it.withDescription(lang, text) } },
                label = stringResource(R.string.editor_description),
                english = draft.description.takeUnless { english },
                singleLine = false,
            )
        }
        if (english) {
            item(key = "numbers") {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                    TextBox(
                        value = draft.cookTime,
                        onChange = { text -> onEdit { it.copy(cookTime = text) } },
                        label = stringResource(R.string.editor_cook_time),
                        suffix = stringResource(R.string.editor_minutes_suffix),
                        error = if (shows(DraftProblem.BAD_COOK_TIME)) stringResource(R.string.editor_error_time) else null,
                        hint = stringResource(R.string.editor_unknown_hint),
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                    TextBox(
                        value = draft.servings,
                        onChange = { text -> onEdit { it.copy(servings = text) } },
                        label = stringResource(R.string.editor_servings),
                        error = if (shows(DraftProblem.BAD_SERVINGS)) stringResource(R.string.editor_error_servings) else null,
                        hint = stringResource(R.string.editor_unknown_hint),
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            item(key = "veg") { VegChoice(draft.isVeg) { veg -> onEdit { it.copy(isVeg = veg) } } }
        }

        // ---- Ingredients ----
        item(key = "ingredients-title") {
            SectionTitle(stringResource(R.string.editor_section_ingredients))
            if (shows(DraftProblem.NO_MAIN_INGREDIENT)) ErrorText(stringResource(R.string.editor_error_ingredient))
        }
        val (masalaLines, mainLines) = draft.ingredients.partition {
            state.ingredientsById[it.ingredientId]?.isMasalaOrBasic == true
        }
        itemsIndexed(mainLines, key = { _, line -> "ing-${line.ingredientId}" }) { _, line ->
            IngredientLine(
                line = line,
                ingredient = state.ingredientsById[line.ingredientId],
                language = lang,
                onEdit = onEdit,
                modifier = Modifier.animateItem(Motion.fadeQuick(), Motion.itemMove(), Motion.fadeQuick()),
            )
        }
        if (english) {
            item(key = "add-ingredient") {
                AddButton(stringResource(R.string.editor_add_ingredient)) { onAddIngredients(false) }
            }
        }

        // ---- Masala & basics (salt, oil, haldi, chilli powder…) ----
        item(key = "masala-title") {
            SectionTitle(stringResource(R.string.section_masala_basics))
            if (english) Hint(stringResource(R.string.editor_masala_hint))
        }
        itemsIndexed(masalaLines, key = { _, line -> "ing-${line.ingredientId}" }) { _, line ->
            IngredientLine(
                line = line,
                ingredient = state.ingredientsById[line.ingredientId],
                language = lang,
                onEdit = onEdit,
                amountChips = true,
                modifier = Modifier.animateItem(Motion.fadeQuick(), Motion.itemMove(), Motion.fadeQuick()),
            )
        }
        if (english) {
            item(key = "masala-quick-add") {
                // The everyday staples that aren't in the recipe yet: one tap adds one.
                val chosen = draft.ingredients.map { it.ingredientId }.toSet()
                val usual = state.ingredientsById.values.filter { it.isStaple && it.id !in chosen }
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    QuickAddChips(usual) { id -> onEdit { it.withIngredientAdded(id) } }
                    AddButton(stringResource(R.string.editor_add_masala)) { onAddIngredients(true) }
                }
            }
        }

        // ---- Steps ----
        item(key = "steps-title") {
            SectionTitle(stringResource(R.string.editor_section_steps))
            if (shows(DraftProblem.NO_STEPS)) ErrorText(stringResource(R.string.editor_error_steps))
        }
        stepItems(draft, lang, onEdit)
        if (english) {
            item(key = "add-step") {
                AddButton(stringResource(R.string.editor_add_step)) { onEdit { it.withStepAdded() } }
            }
        }

        // ---- Delete (only for a recipe that is already saved) ----
        if (!state.isNew) {
            item(key = "delete") {
                Column(Modifier.padding(top = Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    OutlinedButton(
                        onClick = onDelete,
                        enabled = !state.deleting && !state.saving,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(Spacing.s))
                        Text(stringResource(R.string.editor_delete))
                    }
                    if (state.deleteFailed) ErrorText(stringResource(R.string.editor_delete_failed))
                }
            }
        }
    }
}

/** One numbered step: its text box and (in English) ↑ ↓ 🗑. key = the step's fixed key, so moves animate. */
private fun LazyListScope.stepItems(draft: RecipeDraft, lang: String, onEdit: ((RecipeDraft) -> RecipeDraft) -> Unit) {
    val english = lang == ENGLISH
    itemsIndexed(draft.steps, key = { _, step -> "step-${step.key}" }) { index, step ->
        val number = index + 1
        Row(
            Modifier.animateItem(Motion.fadeQuick(), Motion.itemMove(), Motion.fadeQuick()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            StepNumber(number, Modifier.padding(top = Spacing.l))
            Column(Modifier.weight(1f)) {
                TextBox(
                    value = if (english) step.text else step.translations[lang].orEmpty(),
                    onChange = { text -> onEdit { it.withStepText(step.key, lang, text) } },
                    label = stringResource(R.string.editor_step_label, number),
                    english = step.text.takeUnless { english },
                    singleLine = false,
                )
                if (english) {
                    Row(Modifier.align(Alignment.End)) {
                        IconButton(onClick = { onEdit { it.withStepMoved(step.key, -1) } }, enabled = index > 0) {
                            Icon(Icons.Rounded.KeyboardArrowUp, stringResource(R.string.editor_step_up, number))
                        }
                        IconButton(onClick = { onEdit { it.withStepMoved(step.key, +1) } }, enabled = index < draft.steps.lastIndex) {
                            Icon(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.editor_step_down, number))
                        }
                        IconButton(onClick = { onEdit { it.withStepRemoved(step.key) } }) {
                            Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.editor_step_delete, number))
                        }
                    }
                }
            }
        }
    }
}

/**
 * 🥔 Potato   [quantity]   ☐ Optional   ✕ (the last two only in English).
 * [amountChips] = masala line: a scrolling row of (a pinch) (1/2 tsp) (1 tsp) (to taste)… under the box.
 */
@Composable
private fun IngredientLine(
    line: DraftIngredient,
    ingredient: Ingredient?,
    language: String,
    onEdit: ((RecipeDraft) -> RecipeDraft) -> Unit,
    modifier: Modifier = Modifier,
    amountChips: Boolean = false,
) {
    val english = language == ENGLISH
    val name = ingredient?.name ?: line.ingredientId
    // With big text "Optional" moves to its own line, so the name isn't squeezed ("Bri/njal").
    val largeText = isLargeText()
    val optionalBox = @Composable {
        OptionalBox(line.isOptional) { on -> onEdit { it.withOptional(line.ingredientId, on) } }
    }
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = Spacing.m, end = Spacing.xs, top = Spacing.s, bottom = Spacing.m)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (ingredient != null) IngredientEmoji(ingredient, size = 22)
                Spacer(Modifier.width(Spacing.s))
                Text(
                    name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (english) {
                    if (!largeText) optionalBox()
                    IconButton(onClick = { onEdit { it.withIngredientRemoved(line.ingredientId) } }) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.editor_remove_ingredient, name))
                    }
                }
            }
            if (english && largeText) optionalBox()
            TextBox(
                value = if (english) line.quantity else line.quantityTranslations[language].orEmpty(),
                onChange = { text -> onEdit { it.withQuantity(line.ingredientId, language, text) } },
                label = stringResource(if (amountChips) R.string.editor_quantity_masala else R.string.editor_quantity),
                english = line.quantity.takeUnless { english },
                modifier = Modifier.padding(end = Spacing.s),
            )
            if (amountChips && english) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(end = Spacing.s),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                ) {
                    MASALA_QUANTITIES.forEach { preset ->
                        FilterChip(
                            selected = line.quantity == preset.english,
                            onClick = { onEdit { it.withQuantityPreset(line.ingredientId, preset) } },
                            label = { Text(preset.english) },
                        )
                    }
                }
            }
        }
    }
}

/** "☐ Optional": box and word are one button, so the word can be tapped too and TalkBack reads both. */
@Composable
private fun OptionalBox(checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange)
            .padding(horizontal = Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(stringResource(R.string.editor_optional), style = MaterialTheme.typography.labelLarge)
    }
}

/** (+ 🧂 Salt) (+ Oil) (+ Turmeric)… wrapping onto more lines on a small phone. */
@Composable
private fun QuickAddChips(ingredients: List<Ingredient>, onAdd: (String) -> Unit) {
    if (ingredients.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        ingredients.forEach { ingredient ->
            val spoken = stringResource(R.string.editor_quick_add, ingredient.name)
            AssistChip(
                onClick = { onAdd(ingredient.id) },
                label = { Text(ingredient.name) },
                leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.semantics { contentDescription = spoken },
            )
        }
    }
}

/** English · हिंदी · ગુજરાતી */
@Composable
private fun LanguageTabs(selected: String, onSelect: (String) -> Unit) {
    ChoiceRow(EDIT_LANGUAGES.map { (code, label) -> Choice(code, label) }, selected, onSelect)
}

@Composable
private fun VegChoice(isVeg: Boolean, onChange: (Boolean) -> Unit) {
    ChoiceRow(
        choices = listOf(
            Choice(true, stringResource(R.string.results_veg)),
            Choice(false, stringResource(R.string.results_non_veg)),
        ),
        selected = isVeg,
        onSelect = onChange,
    )
}

/**
 * A text box. [english] = the English text, shown under the box while translating.
 * [error] (red, replaces the hint) appears only after Save was pressed.
 */
@Composable
private fun TextBox(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    english: String? = null,
    error: String? = null,
    hint: String? = null,
    /** A unit shown at the end of the box, e.g. "min". */
    suffix: String? = null,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Sentences,
) {
    val below = error ?: english?.takeIf { it.isNotBlank() }?.let { stringResource(R.string.editor_english_shown, it) } ?: hint
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        suffix = suffix?.let { { Text(it) } },
        supportingText = below?.let { { Text(it) } },
        isError = error != null,
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        keyboardOptions = KeyboardOptions(capitalization = capitalization, keyboardType = keyboardType),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun StepNumber(number: Int, modifier: Modifier = Modifier) {
    Box(
        modifier.size(32.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(number.toString(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
    }
}

@Composable
private fun AddButton(text: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(Spacing.s))
        Text(text)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        color = IngredientoTheme.colors.title,
        modifier = Modifier.padding(top = Spacing.l).semantics { heading() },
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
private fun NoteCard(text: String) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(Spacing.m))
    }
}
