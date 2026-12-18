package com.bhavyakorat.ingrediento.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.bhavyakorat.ingrediento.data.DeletedRecipesStore
import com.bhavyakorat.ingrediento.data.seed.SeedVersionStore
import com.bhavyakorat.ingrediento.domain.StapleChoices
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/*
 * DataStore = a tiny key-value store for settings (like a notepad: "theme = dark").
 * Here we keep (a) which recipes.json version was last loaded, (b) the staples toggle,
 * (c) the theme choice (System / Light / Dark) and (d) the ids of built-in recipes you
 * deleted, so recipes.json never brings them back (see data/DeletedRecipesStore.kt),
 * (e) your own changes to the "always at home" list (see domain/StapleChoices.kt),
 * (f) whether the 3-step quick guide was finished or skipped (see ui/guide/QuickGuide.kt).
 * The LANGUAGE choice is not kept here: Android itself remembers it (see ui/settings/AppLanguage.kt).
 */
private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) : SeedVersionStore, DeletedRecipesStore {

    private object Keys {
        val SEEDED_DATA_VERSION = intPreferencesKey("seeded_data_version")
        val ASSUME_STAPLES = booleanPreferencesKey("assume_staples")
        val STAPLES_ADDED = stringSetPreferencesKey("staples_added")
        val STAPLES_REMOVED = stringSetPreferencesKey("staples_removed")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DELETED_BUILTIN_IDS = stringSetPreferencesKey("deleted_builtin_ids")
        val GUIDE_DONE = booleanPreferencesKey("guide_done")
    }

    /** The recipes.json dataVersion that is already in the database (0 = never loaded). */
    override suspend fun seededDataVersion(): Int =
        context.settingsDataStore.data.first()[Keys.SEEDED_DATA_VERSION] ?: 0

    override suspend fun setSeededDataVersion(version: Int) {
        context.settingsDataStore.edit { it[Keys.SEEDED_DATA_VERSION] = version }
    }

    // ---- deleted built-in recipes (a "string set": a list of ids with no duplicates) ----

    override suspend fun deletedBuiltInIds(): Set<String> =
        context.settingsDataStore.data.first()[Keys.DELETED_BUILTIN_IDS] ?: emptySet()

    override suspend fun markDeleted(recipeId: String) {
        context.settingsDataStore.edit { it[Keys.DELETED_BUILTIN_IDS] = (it[Keys.DELETED_BUILTIN_IDS] ?: emptySet()) + recipeId }
    }

    override suspend fun unmarkDeleted(recipeId: String) {
        context.settingsDataStore.edit { it[Keys.DELETED_BUILTIN_IDS] = (it[Keys.DELETED_BUILTIN_IDS] ?: emptySet()) - recipeId }
    }

    override suspend fun clearDeleted() {
        context.settingsDataStore.edit { it.remove(Keys.DELETED_BUILTIN_IDS) }
    }

    /** "Assume I have salt, oil, basic masalas": on by default. */
    val assumeStaples: Flow<Boolean> =
        context.settingsDataStore.data.map { it[Keys.ASSUME_STAPLES] ?: true }

    suspend fun setAssumeStaples(value: Boolean) {
        context.settingsDataStore.edit { it[Keys.ASSUME_STAPLES] = value }
    }

    /** Where your kitchen differs from the usual staples list (Settings -> Always at home). */
    val stapleChoices: Flow<StapleChoices> =
        context.settingsDataStore.data.map { it.stapleChoices() }.distinctUntilChanged()

    /** Reads, changes and saves the choices in one step, so two fast taps both count. */
    suspend fun updateStapleChoices(change: (StapleChoices) -> StapleChoices) {
        context.settingsDataStore.edit { saved ->
            val new = change(saved.stapleChoices())
            saved[Keys.STAPLES_ADDED] = new.added
            saved[Keys.STAPLES_REMOVED] = new.removed
        }
    }

    private fun Preferences.stapleChoices() = StapleChoices(
        added = this[Keys.STAPLES_ADDED] ?: emptySet(),
        removed = this[Keys.STAPLES_REMOVED] ?: emptySet(),
    )

    /** true once the quick guide was finished or skipped. false (first start) = show it. */
    val guideDone: Flow<Boolean> =
        context.settingsDataStore.data.map { it[Keys.GUIDE_DONE] ?: false }.distinctUntilChanged()

    /** true = never show the guide again; false = show it again (Settings → Show the quick guide again). */
    suspend fun setGuideDone(value: Boolean) {
        context.settingsDataStore.edit { it[Keys.GUIDE_DONE] = value }
    }

    /** Light or dark colours. Follows the phone ("System") until you pick one in Settings. */
    val themeMode: Flow<ThemeMode> =
        context.settingsDataStore.data.map { ThemeMode.fromKey(it[Keys.THEME_MODE]) }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }
}

/**
 * The three theme choices in Settings. `key` is the word saved on the phone ("dark"), so
 * renaming the Kotlin names later never loses anyone's choice.
 */
enum class ThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    /** Should the app be dark right now? [systemIsDark] = the phone's own dark mode. */
    fun isDark(systemIsDark: Boolean): Boolean = when (this) {
        SYSTEM -> systemIsDark
        LIGHT -> false
        DARK -> true
    }

    companion object {
        /** Unknown or missing value (first launch) -> SYSTEM. */
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}
