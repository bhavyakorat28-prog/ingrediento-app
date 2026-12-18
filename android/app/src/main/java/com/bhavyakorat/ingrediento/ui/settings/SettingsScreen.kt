package com.bhavyakorat.ingrediento.ui.settings

/*
 * SettingsScreen: opened from the ⚙ at the top-right of the Kitchen screen.
 *
 *   ←  Settings
 *   APPEARANCE
 *   ┌──────────────────────────────┐
 *   │ Theme                         │
 *   │ [ ◐ System | ☀ Light | ☾ Dark ] │   3-way segmented button
 *   └──────────────────────────────┘
 *   LANGUAGE
 *   ┌──────────────────────────────┐
 *   │ English                    ◉  │   each language written in its own script,
 *   │ हिंदी · Hindi               ○  │   so anyone can find theirs
 *   │ ગુજરાતી · Gujarati           ○  │
 *   └──────────────────────────────┘
 *   YOUR RECIPES
 *   ┌──────────────────────────────┐
 *   │ Back up your recipes          │   Export… = Android's "Save as" screen
 *   │ [💾 Export…] [📂 Import…]     │   Import… = Android's "Open" screen, then
 *   │ ✓ Saved: 32 recipes and …     │             "Import recipes?" with what would change
 *   └──────────────────────────────┘
 *   ┌ Reset to built-in data ───────┐
 *   ┌ ⓘ How your data works       › ┐   opens DataInfoScreen
 *
 * Theme and language apply instantly. Theme: the colours change in place. Language: Android
 * rebuilds the screen in the new language (you stay here; your Kitchen picks are kept).
 * "Always at home" opens the staples list (StaplesScreen.kt).
 */

import android.content.ActivityNotFoundException
import android.content.res.Configuration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bhavyakorat.ingrediento.R
import com.bhavyakorat.ingrediento.data.backup.ImportPlan
import com.bhavyakorat.ingrediento.data.backup.RecipeBackup
import com.bhavyakorat.ingrediento.data.settings.ThemeMode
import com.bhavyakorat.ingrediento.ui.components.Choice
import com.bhavyakorat.ingrediento.ui.components.ChoiceRow
import com.bhavyakorat.ingrediento.ui.theme.IngredientoTheme
import com.bhavyakorat.ingrediento.ui.theme.Spacing
import java.time.LocalDate

/**
 * File types the "Open" screen lets you pick for Import. Android names a .json file differently
 * depending on where it came from (Downloads, WhatsApp, Drive...), so we accept all three.
 */
private val IMPORT_FILE_TYPES = arrayOf("application/json", "text/plain", "application/octet-stream")

/** The real screen: reads the theme from the ViewModel and the language from Android. */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenDataInfo: () -> Unit,
    onOpenStaples: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val resetState by viewModel.resetState.collectAsStateWithLifecycle()
    val backupState by viewModel.backupState.collectAsStateWithLifecycle()
    // The language the screen is ACTUALLY shown in right now (a phone set to French shows English).
    val language = AppLanguage.fromTag(LocalConfiguration.current.locales[0].language)

    // Android's own "Save as" and "Open" screens (Storage Access Framework). Each gives back the
    // address of the ONE file you chose, or null if you pressed Back.
    val saveAsScreen = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { file ->
        if (file != null) viewModel.exportTo(file.toString())
    }
    val openScreen = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { file ->
        if (file != null) viewModel.checkImportFile(file.toString())
    }

    SettingsContent(
        themeMode = themeMode,
        language = language,
        onThemeMode = viewModel::setThemeMode,
        onLanguage = { if (it != language) AppLanguage.apply(it) },
        backupState = backupState,
        onExport = {
            try {
                saveAsScreen.launch(RecipeBackup.suggestedFileName(LocalDate.now()))
            } catch (e: ActivityNotFoundException) {
                viewModel.filePickerMissing(BackupAction.EXPORT)
            }
        },
        onImport = {
            try {
                openScreen.launch(IMPORT_FILE_TYPES)
            } catch (e: ActivityNotFoundException) {
                viewModel.filePickerMissing(BackupAction.IMPORT)
            }
        },
        onConfirmImport = viewModel::confirmImport,
        onCancelImport = viewModel::cancelImport,
        resetState = resetState,
        onReset = viewModel::resetToBuiltInData,
        onOpenDataInfo = onOpenDataInfo,
        onOpenStaples = onOpenStaples,
        onBack = onBack,
        // Back to Kitchen, where the guide starts at step 1.
        onShowGuide = { viewModel.showGuideAgain(then = onBack) },
        modifier = modifier,
    )
}

/** Draws the screen for the given values (used by the real screen and the previews). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsContent(
    themeMode: ThemeMode,
    language: AppLanguage,
    onThemeMode: (ThemeMode) -> Unit,
    onLanguage: (AppLanguage) -> Unit,
    backupState: BackupState,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onConfirmImport: () -> Unit,
    onCancelImport: () -> Unit,
    resetState: ResetState,
    onReset: () -> Unit,
    onOpenDataInfo: () -> Unit,
    onOpenStaples: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onShowGuide: () -> Unit = {},
) {
    var askReset by rememberSaveable { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Column(modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection)) {
        LargeTopAppBar(
            title = {
                Text(
                    stringResource(R.string.settings_title),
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
            colors = TopAppBarDefaults.largeTopAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                scrolledContainerColor = MaterialTheme.colorScheme.background,
            ),
            scrollBehavior = scrollBehavior,
        )

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = Spacing.screen, end = Spacing.screen, bottom = Spacing.xxl),
        ) {
            SectionLabel(stringResource(R.string.settings_section_appearance))
            SettingsCard {
                Text(
                    stringResource(R.string.settings_theme),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    stringResource(R.string.settings_theme_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Spacing.m))
                ThemePicker(themeMode, onThemeMode)
            }

            Spacer(Modifier.height(Spacing.xl))
            SectionLabel(stringResource(R.string.settings_section_language))
            SettingsCard(contentPadding = Spacing.s) {
                LanguagePicker(language, onLanguage)
            }
            Text(
                stringResource(R.string.settings_language_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.s, vertical = Spacing.m),
            )

            // ---- Your kitchen: what is always at home ----
            Spacer(Modifier.height(Spacing.xl))
            SectionLabel(stringResource(R.string.settings_section_kitchen))
            LinkRow(
                icon = Icons.Outlined.Kitchen,
                title = stringResource(R.string.staples_title),
                hint = stringResource(R.string.staples_row_hint),
                onClick = onOpenStaples,
            )

            // ---- Your recipes: Back up (Export / Import), Reset, How your data works ----
            Spacer(Modifier.height(Spacing.xl))
            SectionLabel(stringResource(R.string.settings_section_data))
            BackupCard(backupState, onExport, onImport)

            Spacer(Modifier.height(Spacing.m))
            SettingsCard {
                Text(
                    stringResource(R.string.settings_reset_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    stringResource(R.string.settings_reset_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Spacing.m))
                OutlinedButton(onClick = { askReset = true }, enabled = resetState != ResetState.RUNNING) {
                    if (resetState == ResetState.RUNNING) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text(stringResource(R.string.settings_reset_button))
                    }
                }
                // The result, read aloud by TalkBack when it appears (liveRegion).
                val result = when (resetState) {
                    ResetState.DONE -> stringResource(R.string.settings_reset_done)
                    ResetState.FAILED -> stringResource(R.string.settings_reset_failed)
                    else -> null
                }
                if (result != null) {
                    Text(
                        result,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (resetState == ResetState.FAILED) MaterialTheme.colorScheme.error else IngredientoTheme.colors.ready,
                        modifier = Modifier
                            .padding(top = Spacing.s)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }

            Spacer(Modifier.height(Spacing.m))
            LinkRow(
                icon = Icons.Outlined.Info,
                title = stringResource(R.string.data_info_title),
                hint = stringResource(R.string.data_info_row_hint),
                onClick = onOpenDataInfo,
            )
            Spacer(Modifier.height(Spacing.s))
            LinkRow(
                icon = Icons.Outlined.TouchApp,
                title = stringResource(R.string.settings_guide_title),
                hint = stringResource(R.string.settings_guide_hint),
                onClick = onShowGuide,
            )
        }
    }

    // "Import recipes?": shows what would change before anything is written.
    if (backupState is BackupState.AskImport) {
        ImportQuestion(backupState.plan, onConfirm = onConfirmImport, onCancel = onCancelImport)
    }

    if (askReset) {
        AlertDialog(
            onDismissRequest = { askReset = false },
            title = { Text(stringResource(R.string.settings_reset_dialog_title)) },
            text = { Text(stringResource(R.string.settings_reset_dialog_message)) },
            confirmButton = {
                TextButton(
                    onClick = { askReset = false; onReset() },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.settings_reset_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { askReset = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

/** System · Light · Dark. The selected one gets a ✓ instead of its icon. */
@Composable
private fun ThemePicker(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    val haptics = LocalHapticFeedback.current
    ChoiceRow(
        choices = ThemeMode.entries.map { Choice(it, stringResource(it.labelRes()), it.icon()) },
        selected = selected,
        onSelect = { mode ->
            if (mode != selected) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onSelect(mode)
            }
        },
    )
}

/** One row per language, like radio buttons: tap anywhere on the row. */
@Composable
private fun LanguagePicker(selected: AppLanguage, onSelect: (AppLanguage) -> Unit) {
    val haptics = LocalHapticFeedback.current
    Column(Modifier.selectableGroup()) {
        AppLanguage.entries.forEach { language ->
            val isSelected = language == selected
            // "Hindi" in the current language; hidden when it's the same as the native name.
            val localName = stringResource(language.nameRes)
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .selectable(
                        selected = isSelected,
                        role = Role.RadioButton,
                        onClick = {
                            if (!isSelected) {
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                onSelect(language)
                            }
                        },
                    )
                    .padding(horizontal = Spacing.m, vertical = Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        language.nativeName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (localName != language.nativeName) {
                        Text(
                            localName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                // onClick = null: the whole row is the button (bigger target, one TalkBack stop).
                RadioButton(selected = isSelected, onClick = null)
            }
        }
    }
}

/** "Back up your recipes": two buttons, and below them what happened last time. */
@Composable
private fun BackupCard(state: BackupState, onExport: () -> Unit, onImport: () -> Unit) {
    SettingsCard {
        Text(
            stringResource(R.string.settings_backup_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            stringResource(R.string.settings_backup_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.m))
        val busy = (state as? BackupState.Busy)?.action
        // FlowRow: if both buttons don't fit on one line (small phone, long Hindi words), the
        // second one moves to the next line instead of being squeezed.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            BackupButton(R.string.settings_export_button, Icons.Rounded.SaveAlt, busy == BackupAction.EXPORT, enabled = busy == null, onExport)
            BackupButton(R.string.settings_import_button, Icons.Rounded.FolderOpen, busy == BackupAction.IMPORT, enabled = busy == null, onImport)
        }
        BackupResult(state)
    }
}

/** An outlined button with an icon; while it's busy a small spinner takes the icon's place. */
@Composable
private fun BackupButton(@StringRes label: Int, icon: ImageVector, busy: Boolean, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, enabled = enabled, contentPadding = ButtonDefaults.ButtonWithIconContentPadding) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(ButtonDefaults.IconSize), strokeWidth = 2.dp)
        } else {
            Icon(icon, contentDescription = null, Modifier.size(ButtonDefaults.IconSize))
        }
        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
        Text(stringResource(label))
    }
}

/** The result of the last Export / Import: green = good news, red = a problem (nothing changed). */
@Composable
private fun BackupResult(state: BackupState) {
    val (message, isProblem) = when (state) {
        is BackupState.Exported ->
            pluralStringResource(R.plurals.settings_export_done, state.recipes, state.recipes, state.ingredients) to false
        BackupState.ExportFailed -> stringResource(R.string.settings_export_failed) to true
        is BackupState.Imported -> stringResource(R.string.settings_import_done) to false
        BackupState.NothingToImport -> stringResource(R.string.settings_import_nothing) to false
        is BackupState.Unreadable -> stringResource(R.string.settings_import_unreadable) to true
        is BackupState.FileHasProblems ->
            pluralStringResource(R.plurals.settings_import_problems, state.problems.size, state.problems.size) to true
        BackupState.ImportFailed -> stringResource(R.string.settings_import_failed) to true
        BackupState.Idle, is BackupState.Busy, is BackupState.AskImport -> return   // nothing to say
    }
    // The technical reason, for whoever edited the file by hand (the app's own exports never
    // land here). It's in English because it names ids and fields from the file.
    val details = when (state) {
        is BackupState.Unreadable -> listOf(state.detail)
        is BackupState.FileHasProblems -> state.problems.take(3) +
            listOfNotNull((state.problems.size - 3).takeIf { it > 0 }?.let { pluralStringResource(R.plurals.settings_import_more, it, it) })
        else -> emptyList()
    }
    // liveRegion: TalkBack reads the result out loud when it appears.
    Column(
        Modifier
            .padding(top = Spacing.s)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isProblem) MaterialTheme.colorScheme.error else IngredientoTheme.colors.ready,
        )
        details.forEach {
            Text(
                "• $it",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * "Import recipes?": what the file would add or replace, with the dish names, so nothing is
 * overwritten by surprise. Nothing is written until you tap Import.
 */
@Composable
private fun ImportQuestion(plan: ImportPlan, onConfirm: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.settings_import_dialog_title)) },
        text = {
            // Scrolls if the list is long (big font, small phone).
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                PlanLine(R.plurals.settings_import_new_recipes, plan.newRecipes)
                PlanLine(R.plurals.settings_import_changed_recipes, plan.changedRecipes)
                PlanLine(R.plurals.settings_import_new_ingredients, plan.newIngredients)
                PlanLine(R.plurals.settings_import_changed_ingredients, plan.changedIngredients)
                if (plan.sameRecipes > 0) {
                    Text(
                        pluralStringResource(R.plurals.settings_import_same_recipes, plan.sameRecipes, plan.sameRecipes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    stringResource(R.string.settings_import_dialog_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.settings_import_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
        },
    )
}

/** "2 new recipes" with the names below ("Kokum Sherbet, Dal Dhokli"). Nothing if the list is empty. */
@Composable
private fun PlanLine(@PluralsRes countText: Int, names: List<String>) {
    if (names.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            pluralStringResource(countText, names.size, names.size),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        val shown = names.take(5).joinToString(", ")
        val more = names.size - 5
        Text(
            if (more > 0) "$shown, ${pluralStringResource(R.plurals.settings_import_more, more, more)}" else shown,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** "icon  Title / hint  ›": a row that opens another page (Always at home, How your data works). */
@Composable
private fun LinkRow(icon: ImageVector, title: String, hint: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier
                .heightIn(min = 56.dp)
                .padding(horizontal = Spacing.l, vertical = Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Icon(icon, contentDescription = null, tint = IngredientoTheme.colors.ready)
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    hint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = IngredientoTheme.colors.ready,
        modifier = Modifier
            .padding(start = Spacing.s, top = Spacing.s, bottom = Spacing.s)
            .semantics { heading() },
    )
}

@Composable
private fun SettingsCard(
    contentPadding: Dp = Spacing.l,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(contentPadding), content = content)
    }
}

private fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.settings_theme_system
    ThemeMode.LIGHT -> R.string.settings_theme_light
    ThemeMode.DARK -> R.string.settings_theme_dark
}

private fun ThemeMode.icon(): ImageVector = when (this) {
    ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
    ThemeMode.LIGHT -> Icons.Rounded.LightMode
    ThemeMode.DARK -> Icons.Rounded.DarkMode
}

@Preview(name = "Settings · light", showBackground = true)
@Preview(name = "Settings · dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SettingsPreview() {
    IngredientoTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            SettingsContent(
                themeMode = ThemeMode.SYSTEM, language = AppLanguage.ENGLISH,
                onThemeMode = {}, onLanguage = {},
                backupState = BackupState.Exported(recipes = 33, ingredients = 62),
                onExport = {}, onImport = {}, onConfirmImport = {}, onCancelImport = {},
                resetState = ResetState.DONE, onReset = {}, onOpenDataInfo = {}, onOpenStaples = {}, onBack = {},
            )
        }
    }
}

@Preview(name = "Import question", showBackground = true)
@Composable
private fun ImportQuestionPreview() {
    IngredientoTheme {
        ImportQuestion(
            ImportPlan(
                newRecipes = listOf("Kokum Sherbet"),
                changedRecipes = listOf("Aloo Gobi", "Dal Tadka"),
                sameRecipes = 30,
                newIngredients = listOf("Kokum"),
            ),
            onConfirm = {}, onCancel = {},
        )
    }
}
