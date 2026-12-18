package com.bhavyakorat.ingrediento.data

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.bhavyakorat.ingrediento.data.db.AppDatabase
import com.bhavyakorat.ingrediento.data.seed.SeedLoader
import com.bhavyakorat.ingrediento.data.seed.SeedVersionStore
import com.bhavyakorat.ingrediento.domain.RecipeMatcher
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.IngredientText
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

/* The ingredient manager's data rules, on a real in-memory database with the real recipes.json. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class IngredientRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: RecipeRepository
    private val deleted = InMemoryDeletedRecipes()
    private val versions = object : SeedVersionStore {
        var version = 0
        override suspend fun seededDataVersion() = version
        override suspend fun setSeededDataVersion(version: Int) { this.version = version }
    }
    private val realJson = File("src/main/assets/recipes.json").readText(Charsets.UTF_8)
    private val newerJson = realJson.replaceFirst(Regex("\"dataVersion\": \\d+"), "\"dataVersion\": 999")

    @Before
    fun setUp() = runTest {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repository = RecipeRepository(db, language = flowOf("hi"), deletedRecipes = deleted)
        SeedLoader(db, versions, deleted) { realJson }.seedIfNeeded()
    }

    @After
    fun tearDown() = db.close()

    private suspend fun addBreadfruit(): String {
        val id = repository.newIngredientId("Breadfruit")
        repository.saveIngredient(
            Ingredient(id, "Breadfruit", "Others", "🟣", aliases = listOf("neer phanas"), translations = mapOf("hi" to IngredientText("नीर फणस"))),
        )
        return id
    }

    @Test
    fun a_new_ingredient_is_mine_searchable_in_hindi_and_usable_in_recipes() = runTest {
        val id = addBreadfruit()
        assertEquals("breadfruit", id)
        assertEquals("breadfruit-2", repository.newIngredientId("Breadfruit"))

        val saved = repository.getIngredientForEditing(id)!!
        assertTrue(saved.isUserCreated)
        assertFalse(saved.isUserModified)
        // Screens get it in Hindi (the repository is set to "hi" here).
        assertEquals("नीर फणस", repository.observeIngredients().first().first { it.id == id }.name)

        // A recipe can use it, and the matcher finds that recipe.
        repository.saveRecipe(Recipe("breadfruit-sherbet", "Breadfruit Sherbet", ingredients = listOf(RecipeIngredient(id)), steps = listOf("Mix.")))
        val outcome = RecipeMatcher.match(repository.observeRecipes().first(), setOf(id), emptySet(), assumeStaples = false)
        assertTrue(outcome.ready.any { it.recipe.id == "breadfruit-sherbet" })
    }

    @Test
    fun an_edited_built_in_ingredient_survives_updates_and_reset_undoes_it() = runTest {
        val potato = repository.getIngredientForEditing("potato")!!
        repository.saveIngredient(potato.copy(emoji = "🍠", aliases = potato.aliases + "batata"))
        assertTrue(repository.getIngredientForEditing("potato")!!.isUserModified)

        SeedLoader(db, versions, deleted) { newerJson }.seedIfNeeded()
        assertEquals("🍠", repository.getIngredientForEditing("potato")!!.emoji)       // app update: kept

        SeedLoader(db, versions, deleted) { realJson }.resetToBuiltIn()
        val reset = repository.getIngredientForEditing("potato")!!
        assertEquals(potato.emoji, reset.emoji)                                         // Reset: back to built-in
        assertFalse(reset.isUserModified)
    }

    @Test
    fun my_ingredient_survives_reset() = runTest {
        val id = addBreadfruit()
        SeedLoader(db, versions, deleted) { realJson }.resetToBuiltIn()
        assertEquals("Breadfruit", repository.getIngredientForEditing(id)?.name)
    }

    @Test
    fun delete_rules_built_in_no_used_no_unused_mine_yes() = runTest {
        assertEquals(IngredientDeleteResult.BuiltIn, repository.deleteIngredient("potato"))

        val id = addBreadfruit()
        repository.saveRecipe(Recipe("breadfruit-sherbet", "Breadfruit Sherbet", ingredients = listOf(RecipeIngredient(id)), steps = listOf("Mix.")))
        assertEquals(IngredientDeleteResult.UsedBy(1), repository.deleteIngredient(id))

        repository.deleteRecipe("breadfruit-sherbet")
        assertEquals(IngredientDeleteResult.Deleted, repository.deleteIngredient(id))
        assertNull(repository.getIngredientForEditing(id))
        assertEquals(IngredientDeleteResult.NotFound, repository.deleteIngredient(id))
    }
}
