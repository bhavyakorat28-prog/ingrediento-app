package com.bhavyakorat.ingrediento.di

/*
 * AppContainer: manual "dependency injection" (DI).
 *
 * Dependency = an object another object needs. Example: the Kitchen screen's ViewModel
 * needs the RecipeRepository, and the repository needs the database.
 * Instead of every screen building its own database (slow and buggy), we build each
 * shared object ONCE, here, and hand it out. Big apps use a library (Hilt) for this;
 * we do it by hand because it's easier to read and has no hidden magic.
 *
 * `by lazy` means "build it the first time someone asks for it".
 */

import android.content.Context
import com.bhavyakorat.ingrediento.data.RecipeRepository
import com.bhavyakorat.ingrediento.data.backup.ExportedFile
import com.bhavyakorat.ingrediento.data.backup.ImportCheck
import com.bhavyakorat.ingrediento.data.backup.ImportPlan
import com.bhavyakorat.ingrediento.data.backup.RecipeBackup
import com.bhavyakorat.ingrediento.data.backup.RecipeFiles
import com.bhavyakorat.ingrediento.data.db.AppDatabase
import com.bhavyakorat.ingrediento.data.seed.SeedFile
import com.bhavyakorat.ingrediento.data.seed.SeedLoader
import com.bhavyakorat.ingrediento.data.seed.SeedResult
import com.bhavyakorat.ingrediento.data.settings.SettingsRepository
import com.bhavyakorat.ingrediento.data.settings.ThemeMode
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppContainer(context: Context) {

    /** The whole-app context (safe to keep; never a screen's context). */
    val appContext: Context = context.applicationContext

    val database: AppDatabase by lazy { AppDatabase.create(appContext) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(appContext) }
    /**
     * The language recipes and ingredients are shown in: "en", "hi" or "gu".
     * MainActivity sets it every time the screen is (re)built, e.g. after you pick हिंदी.
     */
    private val contentLanguage = MutableStateFlow("en")
    fun setContentLanguage(tag: String) { contentLanguage.value = tag }

    // settingsRepository also keeps the list of deleted built-in recipes: the repository writes
    // it when you delete, the seed loader reads it so recipes.json never brings them back.
    val recipeRepository: RecipeRepository by lazy {
        RecipeRepository(database, contentLanguage, deletedRecipes = settingsRepository)
    }
    private val seedLoader: SeedLoader by lazy {
        SeedLoader(database, settingsRepository, deletedRecipes = settingsRepository) { readBuiltInRecipes() }
    }
    private val recipeBackup: RecipeBackup by lazy {
        RecipeBackup(database, deletedRecipes = settingsRepository) { readBuiltInRecipes() }
    }

    /** The recipes.json text that ships inside the app (app/src/main/assets). */
    private fun readBuiltInRecipes(): String =
        appContext.assets.open(SeedLoader.ASSET_NAME).bufferedReader().use { it.readText() }

    /** A scope that lives as long as the app (for work that must not be cancelled by a screen). */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _seedResult = MutableStateFlow<SeedResult?>(null)

    /** null while loading; later screens show an error state if this is [SeedResult.Failed]. */
    val seedResult: StateFlow<SeedResult?> = _seedResult

    /**
     * The theme choice, kept in memory for the whole app run. null = not read from disk yet
     * (the splash screen stays up until it is, so the app never flashes the wrong colours).
     * Because it lives here and not in a screen, the value is already known when the screen is
     * rebuilt (e.g. after changing the language), so there's no flash then either.
     */
    val themeMode: StateFlow<ThemeMode?> by lazy {
        settingsRepository.themeMode.stateIn(appScope, SharingStarted.Eagerly, null)
    }

    /**
     * Settings -> "Reset to built-in data". Runs in the app's scope (not the screen's), so
     * leaving Settings halfway can't stop it. Also drops a pending "Undo" (it would be stale).
     */
    suspend fun resetToBuiltInData(): SeedResult =
        appScope.async {
            seedLoader.resetToBuiltIn().also { recipeRepository.forgetRecentlyDeleted() }
        }.await()

    // ---- Settings -> Export / Import (see data/backup/RecipeBackup.kt) ----
    // [address] = the "content://..." text Android's "Save as" / "Open" screen gave us.

    /** Export: writes every recipe and ingredient into the file at [address]. Throws if it failed. */
    suspend fun exportRecipes(address: String): ExportedFile =
        appScope.async {
            recipeBackup.export().also { RecipeFiles.write(appContext, address, it.text) }
        }.await()

    /** Import, step 1: reads the file at [address] and says what Import would change. Changes nothing. */
    suspend fun checkRecipeFile(address: String): ImportCheck {
        val text = try {
            RecipeFiles.read(appContext, address)
        } catch (e: CancellationException) {
            throw e   // the screen closed: just stop
        } catch (e: Exception) {
            return ImportCheck.Unreadable(RecipeBackup.shortReason(e))
        }
        return recipeBackup.checkImport(text)
    }

    /**
     * Import, step 2 (after you tapped Import): writes it. In the app's scope like Reset, so
     * leaving Settings can't stop it halfway. Also drops a pending "Undo" (it would be stale).
     */
    suspend fun importRecipes(file: SeedFile): ImportPlan =
        appScope.async {
            recipeBackup.applyImport(file).also { recipeRepository.forgetRecentlyDeleted() }
        }.await()

    /** Called once from IngredientoApp: loads recipes.json into the database in the background. */
    fun startSeeding() {
        appScope.launch { _seedResult.value = seedLoader.seedIfNeeded() }
    }
}
