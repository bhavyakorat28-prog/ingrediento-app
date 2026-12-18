package com.bhavyakorat.ingrediento.ui.settings

/*
 * SettingsViewModel: the Settings screen's brain: the theme, "Back up your recipes"
 * (Export / Import) and "Reset to built-in data".
 * (The language is read from the screen itself, see AppLanguage.kt.)
 *
 * Export / Import step by step:
 *   Export: you pick a place in Android's "Save as" screen -> exportTo(address) -> Exported
 *   Import: you pick a file in Android's "Open" screen     -> checkImportFile(address)
 *           -> AskImport (the "Import recipes?" question with what would change)
 *           -> Import  -> confirmImport() -> Imported
 *           -> Cancel  -> cancelImport()  -> nothing changed
 * The file address is plain text ("content://..."), so this class has no Android parts and
 * SettingsTest can drive it with fake functions.
 */

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.bhavyakorat.ingrediento.IngredientoApp
import com.bhavyakorat.ingrediento.data.backup.ExportedFile
import com.bhavyakorat.ingrediento.data.backup.ImportCheck
import com.bhavyakorat.ingrediento.data.backup.ImportPlan
import com.bhavyakorat.ingrediento.data.backup.RecipeBackup
import com.bhavyakorat.ingrediento.data.seed.SeedFile
import com.bhavyakorat.ingrediento.data.seed.SeedResult
import com.bhavyakorat.ingrediento.data.settings.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Where "Reset to built-in data" is: not pressed, busy, finished, or failed. */
enum class ResetState { IDLE, RUNNING, DONE, FAILED }

/** Which backup button is busy (it shows the spinner). */
enum class BackupAction { EXPORT, IMPORT }

/** What the "Back up your recipes" card shows right now. */
sealed interface BackupState {
    data object Idle : BackupState
    data class Busy(val action: BackupAction) : BackupState
    data class Exported(val recipes: Int, val ingredients: Int) : BackupState
    data object ExportFailed : BackupState
    /** The chosen file was read and checked: the "Import recipes?" question is open. */
    data class AskImport(val file: SeedFile, val plan: ImportPlan) : BackupState
    data class Imported(val plan: ImportPlan) : BackupState
    /** The phone already has everything in the file, exactly like this. */
    data object NothingToImport : BackupState
    /** Not a recipe file, or a damaged one. [detail] = the technical reason (helps when hand-editing). */
    data class Unreadable(val detail: String) : BackupState
    /** A recipe file with mistakes (e.g. an ingredient id that doesn't exist). Nothing was changed. */
    data class FileHasProblems(val problems: List<String>) : BackupState
    data object ImportFailed : BackupState
}

class SettingsViewModel(
    themeMode: Flow<ThemeMode>,
    private val saveThemeMode: suspend (ThemeMode) -> Unit,
    /** Reloads recipes.json over the built-in recipes; true = it worked. */
    private val resetToBuiltIn: suspend () -> Boolean,
    /** Writes every recipe + ingredient into the file at the address. Throws if it failed. */
    private val exportRecipes: suspend (address: String) -> ExportedFile = { error("Export is not connected") },
    /** Reads the file at the address and says what Import would change. */
    private val checkRecipeFile: suspend (address: String) -> ImportCheck = { error("Import is not connected") },
    /** Writes a checked file into the database. Throws if it failed (then nothing changed). */
    private val importRecipes: suspend (SeedFile) -> ImportPlan = { error("Import is not connected") },
    /** Switches the quick guide back on (it shows on Kitchen next). */
    private val restartGuide: suspend () -> Unit = {},
) : ViewModel() {

    /** "Show the quick guide again": switch it on, THEN go back to Kitchen ([then]), where it starts. */
    fun showGuideAgain(then: () -> Unit) {
        viewModelScope.launch {
            restartGuide()
            then()
        }
    }

    /** The theme choice shown as selected. */
    val themeMode: StateFlow<ThemeMode> =
        themeMode.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemeMode.SYSTEM)

    /** Save the choice. The whole app re-colours as soon as it's saved (MainActivity watches it). */
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { saveThemeMode(mode) }
    }

    // ---- Reset to built-in data ----------------------------------------------------------

    private val _resetState = MutableStateFlow(ResetState.IDLE)
    val resetState: StateFlow<ResetState> = _resetState.asStateFlow()

    /** Call only after the user said "Reset" in the dialog. */
    fun resetToBuiltInData() {
        if (_resetState.value == ResetState.RUNNING) return
        _resetState.value = ResetState.RUNNING
        viewModelScope.launch {
            val ok = runCatching { resetToBuiltIn() }.getOrDefault(false)
            _resetState.value = if (ok) ResetState.DONE else ResetState.FAILED
        }
    }

    // ---- Back up your recipes: Export / Import ----------------------------------------------

    private val _backupState = MutableStateFlow<BackupState>(BackupState.Idle)
    val backupState: StateFlow<BackupState> = _backupState.asStateFlow()

    private val isBusy get() = _backupState.value is BackupState.Busy

    /** You chose where to save the file ([address]) in Android's "Save as" screen. */
    fun exportTo(address: String) {
        if (isBusy) return
        _backupState.value = BackupState.Busy(BackupAction.EXPORT)
        viewModelScope.launch {
            _backupState.value = runCatching { exportRecipes(address) }.fold(
                onSuccess = { BackupState.Exported(recipes = it.recipes, ingredients = it.ingredients) },
                onFailure = { BackupState.ExportFailed },
            )
        }
    }

    /** You picked a file ([address]) in Android's "Open" screen: read it and ask before importing. */
    fun checkImportFile(address: String) {
        if (isBusy) return
        _backupState.value = BackupState.Busy(BackupAction.IMPORT)
        viewModelScope.launch {
            val check = runCatching { checkRecipeFile(address) }
                .getOrElse { ImportCheck.Unreadable(RecipeBackup.shortReason(it)) }
            _backupState.value = when (check) {
                is ImportCheck.Unreadable -> BackupState.Unreadable(check.detail)
                is ImportCheck.HasProblems -> BackupState.FileHasProblems(check.problems)
                is ImportCheck.Ready ->
                    if (check.plan.changesAnything) BackupState.AskImport(check.file, check.plan)
                    else BackupState.NothingToImport
            }
        }
    }

    /** "Import" in the question. */
    fun confirmImport() {
        val ask = _backupState.value as? BackupState.AskImport ?: return
        _backupState.value = BackupState.Busy(BackupAction.IMPORT)
        viewModelScope.launch {
            _backupState.value = runCatching { importRecipes(ask.file) }.fold(
                onSuccess = { BackupState.Imported(it) },
                onFailure = { BackupState.ImportFailed },
            )
        }
    }

    /** "Cancel" in the question (or tapping outside it): nothing changes. */
    fun cancelImport() {
        if (_backupState.value is BackupState.AskImport) _backupState.value = BackupState.Idle
    }

    /** The phone has no "Save as" / "Open" screen at all (very rare, e.g. a stripped-down phone). */
    fun filePickerMissing(action: BackupAction) {
        _backupState.value = if (action == BackupAction.EXPORT) BackupState.ExportFailed else BackupState.ImportFailed
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as IngredientoApp).container
                SettingsViewModel(
                    themeMode = container.themeMode.filterNotNull(),
                    saveThemeMode = container.settingsRepository::setThemeMode,
                    resetToBuiltIn = { container.resetToBuiltInData() is SeedResult.Loaded },
                    exportRecipes = container::exportRecipes,
                    checkRecipeFile = container::checkRecipeFile,
                    importRecipes = container::importRecipes,
                    restartGuide = { container.settingsRepository.setGuideDone(false) },
                )
            }
        }
    }
}
