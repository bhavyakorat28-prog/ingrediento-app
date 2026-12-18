package com.bhavyakorat.ingrediento.ui.settings

import com.bhavyakorat.ingrediento.data.backup.ExportedFile
import com.bhavyakorat.ingrediento.data.backup.ImportCheck
import com.bhavyakorat.ingrediento.data.backup.ImportPlan
import com.bhavyakorat.ingrediento.data.seed.SeedFile
import com.bhavyakorat.ingrediento.data.settings.ThemeMode
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Theme choice (System / Light / Dark) and the language list. */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsTest {

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun theme_follows_the_phone_only_on_system() {
        assertTrue(ThemeMode.SYSTEM.isDark(systemIsDark = true))
        assertFalse(ThemeMode.SYSTEM.isDark(systemIsDark = false))
        assertFalse(ThemeMode.LIGHT.isDark(systemIsDark = true))   // Light wins over a dark phone
        assertTrue(ThemeMode.DARK.isDark(systemIsDark = false))
    }

    @Test
    fun saved_theme_word_reads_back_and_unknown_means_system() {
        ThemeMode.entries.forEach { assertEquals(it, ThemeMode.fromKey(it.key)) }
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey(null))      // first launch
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("purple"))  // garbage on disk
    }

    @Test
    fun language_codes_map_to_our_languages_or_english() {
        assertEquals(AppLanguage.HINDI, AppLanguage.fromTag("hi"))
        assertEquals(AppLanguage.HINDI, AppLanguage.fromTag("hi-IN"))
        assertEquals(AppLanguage.GUJARATI, AppLanguage.fromTag("gu_IN"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("en-GB"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("fr"))  // not translated -> app shows English
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag(null))
    }

    @Test
    fun picking_a_theme_saves_it_and_the_screen_shows_it() = runTest {
        val disk = MutableStateFlow(ThemeMode.SYSTEM) // pretend DataStore
        val vm = SettingsViewModel(disk, saveThemeMode = { disk.value = it }, resetToBuiltIn = { true })
        backgroundScope.launch { vm.themeMode.collect {} }

        vm.setThemeMode(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, disk.value)
        assertEquals(ThemeMode.DARK, vm.themeMode.first { it == ThemeMode.DARK })
    }

    @Test
    fun reset_reports_done_or_failed() {
        var resets = 0
        val ok = SettingsViewModel(MutableStateFlow(ThemeMode.SYSTEM), saveThemeMode = {}, resetToBuiltIn = { resets++; true })
        assertEquals(ResetState.IDLE, ok.resetState.value)
        ok.resetToBuiltInData()
        assertEquals(ResetState.DONE, ok.resetState.value)
        assertEquals(1, resets)

        val broken = SettingsViewModel(MutableStateFlow(ThemeMode.SYSTEM), saveThemeMode = {}, resetToBuiltIn = { error("disk full") })
        broken.resetToBuiltInData()
        assertEquals(ResetState.FAILED, broken.resetState.value)
    }

    // ---- Back up your recipes: Export / Import (with fake functions, no phone needed) ----

    private val anyFile = SeedFile(dataVersion = 3, categories = emptyList(), ingredients = emptyList(), recipes = emptyList())

    private fun settings(
        exportRecipes: suspend (String) -> ExportedFile = { error("not used") },
        checkRecipeFile: suspend (String) -> ImportCheck = { error("not used") },
        importRecipes: suspend (SeedFile) -> ImportPlan = { error("not used") },
    ) = SettingsViewModel(
        MutableStateFlow(ThemeMode.SYSTEM), saveThemeMode = {}, resetToBuiltIn = { true },
        exportRecipes = exportRecipes, checkRecipeFile = checkRecipeFile, importRecipes = importRecipes,
    )

    @Test
    fun export_says_how_much_was_saved_or_that_it_failed() {
        var savedTo: String? = null
        val vm = settings(exportRecipes = { address -> savedTo = address; ExportedFile("{}", recipes = 33, ingredients = 62) })
        vm.exportTo("content://downloads/7")
        assertEquals("content://downloads/7", savedTo)
        assertEquals(BackupState.Exported(recipes = 33, ingredients = 62), vm.backupState.value)

        val broken = settings(exportRecipes = { throw IOException("disk full") })
        broken.exportTo("content://downloads/8")
        assertEquals(BackupState.ExportFailed, broken.backupState.value)
    }

    @Test
    fun import_asks_first_and_writes_only_after_import_is_tapped() {
        val plan = ImportPlan(newRecipes = listOf("Kokum Sherbet"), changedRecipes = listOf("Aloo Gobi"))
        var written: SeedFile? = null
        val vm = settings(checkRecipeFile = { ImportCheck.Ready(anyFile, plan) }, importRecipes = { written = it; plan })

        vm.checkImportFile("content://backup.json")
        assertEquals(BackupState.AskImport(anyFile, plan), vm.backupState.value)
        assertNull("nothing written before Import is tapped", written)

        vm.cancelImport()
        assertEquals(BackupState.Idle, vm.backupState.value)
        assertNull(written)

        vm.checkImportFile("content://backup.json")
        vm.confirmImport()
        assertEquals(anyFile, written)
        assertEquals(BackupState.Imported(plan), vm.backupState.value)
    }

    @Test
    fun import_explains_unchanged_wrong_and_unreadable_files() {
        val same = settings(checkRecipeFile = { ImportCheck.Ready(anyFile, ImportPlan(sameRecipes = 32)) })
        same.checkImportFile("a")
        assertEquals(BackupState.NothingToImport, same.backupState.value)

        val wrong = settings(checkRecipeFile = { ImportCheck.HasProblems(listOf("Recipe 'x' has no steps.")) })
        wrong.checkImportFile("b")
        assertEquals(BackupState.FileHasProblems(listOf("Recipe 'x' has no steps.")), wrong.backupState.value)

        val photo = settings(checkRecipeFile = { ImportCheck.Unreadable("Unexpected JSON token at offset 0") })
        photo.checkImportFile("c")
        assertEquals(BackupState.Unreadable("Unexpected JSON token at offset 0"), photo.backupState.value)

        // The file vanished / no permission: also "can't read this file", never a crash.
        val gone = settings(checkRecipeFile = { throw SecurityException("Permission denied") })
        gone.checkImportFile("d")
        assertEquals(BackupState.Unreadable("Permission denied"), gone.backupState.value)

        val diskFull = settings(checkRecipeFile = { ImportCheck.Ready(anyFile, ImportPlan(newRecipes = listOf("X"))) }, importRecipes = { error("disk full") })
        diskFull.checkImportFile("e")
        diskFull.confirmImport()
        assertEquals(BackupState.ImportFailed, diskFull.backupState.value)
    }
}
