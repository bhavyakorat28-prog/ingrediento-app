package com.bhavyakorat.ingrediento.data

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.bhavyakorat.ingrediento.data.db.AppDatabase
import com.bhavyakorat.ingrediento.data.seed.SeedLoader
import com.bhavyakorat.ingrediento.data.seed.SeedVersionStore
import com.bhavyakorat.ingrediento.domain.model.Recipe
import com.bhavyakorat.ingrediento.domain.model.RecipeIngredient
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/*
 * Delete + Undo (Day 5), on a real in-memory database loaded from the real recipes.json.
 * Rule O8: a deleted BUILT-IN recipe stays deleted, even when a newer recipes.json arrives.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DeleteRecipeTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: RecipeRepository
    private val deleted = InMemoryDeletedRecipes()
    private val versions = object : SeedVersionStore {
        var version = 0
        override suspend fun seededDataVersion() = version
        override suspend fun setSeededDataVersion(version: Int) { this.version = version }
    }
    private val realJson = File("src/main/assets/recipes.json").readText(Charsets.UTF_8)

    /** The same recipes.json with a higher dataVersion = "the app was updated". */
    private val newerJson = realJson.replaceFirst(Regex("\"dataVersion\": \\d+"), "\"dataVersion\": 999")

    @Before
    fun setUp() = runTest {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(), AppDatabase::class.java,
        ).allowMainThreadQueries().build()
        repository = RecipeRepository(db, language = flowOf("hi"), deletedRecipes = deleted)
        SeedLoader(db, versions, deleted) { realJson }.seedIfNeeded()
    }

    @After
    fun tearDown() = db.close()

    private fun rowCount(table: String, recipeId: String): Int =
        db.query("SELECT COUNT(*) FROM $table WHERE recipeId = ?", arrayOf(recipeId)).use { it.moveToFirst(); it.getInt(0) }

    @Test
    fun deleting_removes_the_recipe_its_steps_links_and_heart() = runTest {
        repository.setFavorite("aloo-baingan", true)

        assertTrue(repository.deleteRecipe("aloo-baingan"))

        assertNull(repository.getRecipeForEditing("aloo-baingan"))
        assertEquals(0, rowCount("recipe_steps", "aloo-baingan"))
        assertEquals(0, rowCount("recipe_ingredients", "aloo-baingan"))
        assertTrue(repository.observeFavorites().first().none { it.id == "aloo-baingan" })
        assertTrue(repository.observeRecipes().first().none { it.id == "aloo-baingan" })
        // The snackbar gets the name in the app's language (Hindi here).
        assertEquals("आलू बैंगन", repository.recentlyDeleted.value?.displayName)
    }

    @Test
    fun a_deleted_built_in_recipe_stays_deleted_after_an_app_update() = runTest {
        repository.deleteRecipe("aloo-baingan")
        assertEquals(setOf("aloo-baingan"), deleted.deletedBuiltInIds())

        SeedLoader(db, versions, deleted) { newerJson }.seedIfNeeded()

        assertNull(repository.getRecipeForEditing("aloo-baingan"))
        // Other built-in recipes are still updated normally.
        assertTrue(repository.getRecipeForEditing("jeera-aloo") != null)
    }

    @Test
    fun an_edited_built_in_recipe_stays_deleted_too() = runTest {
        val original = repository.getRecipeForEditing("aloo-baingan")!!
        repository.saveRecipe(original.copy(description = "My way"))   // now "Edited"

        repository.deleteRecipe("aloo-baingan")
        SeedLoader(db, versions, deleted) { newerJson }.seedIfNeeded()

        assertNull(repository.getRecipeForEditing("aloo-baingan"))
    }

    @Test
    fun undo_brings_it_back_exactly_as_it_was() = runTest {
        val original = repository.getRecipeForEditing("aloo-baingan")!!
        repository.saveRecipe(original.copy(description = "My way"))   // Edited
        repository.setFavorite("aloo-baingan", true)
        val before = repository.getRecipeForEditing("aloo-baingan")!!

        repository.deleteRecipe("aloo-baingan")
        assertTrue(repository.undoDelete())

        assertEquals(before, repository.getRecipeForEditing("aloo-baingan"))   // ♡, Edited, steps, translations
        assertTrue(deleted.deletedBuiltInIds().isEmpty())                       // no longer "deleted"
        assertNull(repository.recentlyDeleted.value)
        assertFalse(repository.undoDelete())                                    // nothing left to undo
    }

    @Test
    fun deleting_my_own_recipe_does_not_touch_the_built_in_list() = runTest {
        val id = repository.newRecipeId("Test Aloo Fry")
        repository.saveRecipe(Recipe(id = id, name = "Test Aloo Fry", ingredients = listOf(RecipeIngredient("potato")), steps = listOf("Fry.")))

        assertTrue(repository.deleteRecipe(id))

        assertNull(repository.getRecipeForEditing(id))
        assertTrue(deleted.deletedBuiltInIds().isEmpty())
    }

    @Test
    fun reset_brings_back_deleted_and_edited_built_ins_but_keeps_mine_and_hearts() = runTest {
        // Before: one deleted, one edited + ♡, one of my own.
        repository.deleteRecipe("jeera-aloo")
        val original = repository.getRecipeForEditing("aloo-baingan")!!
        repository.saveRecipe(original.copy(description = "My way"))
        repository.setFavorite("aloo-baingan", true)
        val mineId = repository.newRecipeId("Test Aloo Fry")
        repository.saveRecipe(Recipe(id = mineId, name = "Test Aloo Fry", ingredients = listOf(RecipeIngredient("potato")), steps = listOf("Fry.")))

        val result = SeedLoader(db, versions, deleted) { realJson }.resetToBuiltIn()
        assertTrue(result is com.bhavyakorat.ingrediento.data.seed.SeedResult.Loaded)

        assertTrue(repository.getRecipeForEditing("jeera-aloo") != null)        // deleted -> back
        val reset = repository.getRecipeForEditing("aloo-baingan")!!
        assertEquals(original.description, reset.description)                    // edit undone
        assertFalse(reset.isUserModified)
        assertTrue(reset.isFavorite)                                             // ♡ kept
        assertEquals("Test Aloo Fry", repository.getRecipeForEditing(mineId)?.name)   // Mine kept
        assertTrue(deleted.deletedBuiltInIds().isEmpty())
    }

    @Test
    fun reset_with_a_broken_recipes_json_changes_nothing() = runTest {
        repository.deleteRecipe("jeera-aloo")

        val result = SeedLoader(db, versions, deleted) { "{ not json" }.resetToBuiltIn()

        assertTrue(result is com.bhavyakorat.ingrediento.data.seed.SeedResult.Failed)
        assertNull(repository.getRecipeForEditing("jeera-aloo"))
        assertEquals(setOf("jeera-aloo"), deleted.deletedBuiltInIds())          // list untouched
    }

    @Test
    fun the_golden_recipe_still_works_after_deleting_another_one() = runTest {
        repository.deleteRecipe("jeera-aloo")
        assertTrue(repository.observeRecipes().first().any { it.id == "aloo-baingan" })
        assertFalse(repository.deleteRecipe("no-such-recipe"))
    }
}
