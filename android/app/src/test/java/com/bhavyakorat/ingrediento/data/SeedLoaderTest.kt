package com.bhavyakorat.ingrediento.data

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.bhavyakorat.ingrediento.data.db.AppDatabase
import com.bhavyakorat.ingrediento.data.db.entity.RecipeEntity
import com.bhavyakorat.ingrediento.data.seed.SeedLoader
import com.bhavyakorat.ingrediento.data.seed.SeedParser
import com.bhavyakorat.ingrediento.data.seed.SeedResult
import com.bhavyakorat.ingrediento.data.seed.SeedVersionStore
import com.bhavyakorat.ingrediento.domain.RecipeMatcher
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/*
 * Tests for the database + SeedLoader, using a REAL Room database kept in memory.
 * Robolectric = a fake Android on the laptop, so no phone is needed.
 * @Config(application = Application::class) = don't start our IngredientoApp here
 * (it would load recipes into its own database in the background).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SeedLoaderTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: RecipeRepository
    private val versions = FakeVersionStore()

    /** The real recipes.json from the app. */
    private val realJson = File("src/main/assets/recipes.json").readText(Charsets.UTF_8)

    /** How much is in recipes.json today (so these tests keep working when you add a recipe). */
    private val builtIn = SeedParser.parse(realJson)

    /** Same file, but with a higher dataVersion and Aloo Baingan renamed (to see what changes). */
    private val newerJson = realJson
        .replaceFirst(Regex("\"dataVersion\": \\d+"), "\"dataVersion\": 999")
        .replace("\"name\": \"Aloo Baingan\"", "\"name\": \"Aloo Baingan NEW\"")
        .replace("\"name\": \"Aloo Gobi\"", "\"name\": \"Aloo Gobi NEW\"")

    private fun loader(text: String) = SeedLoader(db, versions) { text }

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(), AppDatabase::class.java,
        ).allowMainThreadQueries().build()
        repository = RecipeRepository(db)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun first_launch_loads_everything() = runTest {
        val result = loader(realJson).seedIfNeeded()

        assertTrue("got $result", result is SeedResult.Loaded)
        assertEquals(SeedParser.parse(realJson).dataVersion, versions.version)
        val counts = repository.observeCounts().first()
        assertEquals(builtIn.ingredients.size, counts.ingredients)
        assertEquals(builtIn.recipes.size, counts.recipes)
    }

    @Test
    fun aloo_baingan_comes_back_complete_and_in_order() = runTest {
        loader(realJson).seedIfNeeded()

        val recipe = repository.observeRecipe("aloo-baingan").first()!!
        assertEquals("Aloo Baingan", recipe.name)
        assertEquals(35, recipe.cookTimeMinutes)
        assertEquals(14, recipe.ingredients.size)
        assertEquals("potato", recipe.ingredients.first().ingredientId)   // order kept
        assertEquals(8, recipe.steps.size)
        assertTrue(recipe.steps.first().startsWith("Cut the potatoes"))
        assertTrue(recipe.ingredients.first { it.ingredientId == "tomato" }.isOptional)
    }

    @Test
    fun golden_flow_through_the_database() = runTest {
        loader(realJson).seedIfNeeded()

        val recipes = repository.observeRecipes().first()
        val staples = repository.observeIngredients().first().filter { it.isStaple }.map { it.id }.toSet()
        val outcome = RecipeMatcher.match(recipes, setOf("potato", "brinjal", "onion"), staples, true)
        assertTrue(outcome.ready.any { it.recipe.id == "aloo-baingan" })
    }

    @Test
    fun same_version_twice_does_nothing() = runTest {
        loader(realJson).seedIfNeeded()
        val second = loader(realJson).seedIfNeeded()
        assertEquals(SeedResult.UpToDate, second)
    }

    @Test
    fun newer_version_updates_built_in_recipes() = runTest {
        loader(realJson).seedIfNeeded()
        val result = loader(newerJson).seedIfNeeded()

        assertTrue(result is SeedResult.Loaded)
        assertEquals(999, versions.version)
        assertEquals("Aloo Baingan NEW", repository.observeRecipe("aloo-baingan").first()!!.name)
    }

    @Test
    fun newer_version_never_overwrites_a_recipe_bhavya_edited() = runTest {
        loader(realJson).seedIfNeeded()
        // Pretend Bhavya edited Aloo Gobi in Recipe Studio.
        val dao = db.recipeDao()
        val gobi = dao.getAll().first { it.id == "aloo-gobi" }
        dao.upsertRecipe(gobi.copy(name = "My Aloo Gobi", isUserModified = true))

        val result = loader(newerJson).seedIfNeeded() as SeedResult.Loaded

        assertEquals("My Aloo Gobi", repository.observeRecipe("aloo-gobi").first()!!.name)
        assertEquals(1, result.skippedUserItems)
        // Other recipes still update.
        assertEquals("Aloo Baingan NEW", repository.observeRecipe("aloo-baingan").first()!!.name)
    }

    @Test
    fun newer_version_never_touches_a_user_created_recipe() = runTest {
        loader(realJson).seedIfNeeded()
        db.recipeDao().saveRecipe(
            RecipeEntity(id = "my-maggi", name = "My Maggi", isUserCreated = true),
            links = emptyList(), steps = emptyList(),
        )

        loader(newerJson).seedIfNeeded()

        assertEquals("My Maggi", repository.observeRecipe("my-maggi").first()!!.name)
        assertEquals(builtIn.recipes.size + 1, repository.observeCounts().first().recipes)
    }

    @Test
    fun favourites_survive_a_reseed() = runTest {
        loader(realJson).seedIfNeeded()
        repository.setFavorite("aloo-baingan", true)

        loader(newerJson).seedIfNeeded()

        assertTrue(repository.observeRecipe("aloo-baingan").first()!!.isFavorite)
    }

    @Test
    fun broken_json_fails_politely_and_changes_nothing() = runTest {
        val result = loader("{ this is not json").seedIfNeeded()

        assertTrue(result is SeedResult.Failed)
        assertEquals(0, repository.observeCounts().first().recipes)
        assertEquals(0, versions.version)
    }

    @Test
    fun typo_in_an_ingredient_id_fails_with_a_clear_message() = runTest {
        // Change only the recipe's use of brinjal (the line followed by "quantity"), not the ingredient itself.
        val typo = realJson.replaceFirst(Regex("\"id\": \"brinjal\",(\\s+)\"quantity\""), "\"id\": \"brinjall\",$1\"quantity\"")
        assertTrue("test setup: typo not inserted", typo != realJson)
        val result = loader(typo).seedIfNeeded()

        assertTrue("got $result", result is SeedResult.Failed)
        assertTrue((result as SeedResult.Failed).message.contains("brinjall"))
        assertEquals(0, repository.observeCounts().first().recipes)
    }

    @Test
    fun empty_database_is_refilled_even_if_version_was_saved() = runTest {
        versions.version = 1   // settings say "already loaded", but the database is empty
        val result = loader(realJson).seedIfNeeded()

        assertTrue(result is SeedResult.Loaded)
        assertEquals(builtIn.recipes.size, repository.observeCounts().first().recipes)
    }

    @Test
    fun deleting_a_recipe_also_deletes_its_steps_and_links() = runTest {
        loader(realJson).seedIfNeeded()
        db.recipeDao().deleteRecipe("aloo-baingan")

        assertEquals(null, db.recipeDao().getWithDetails("aloo-baingan"))
        assertEquals(builtIn.recipes.size - 1, repository.observeCounts().first().recipes)
        // potato is still used by other recipes, and the ingredient itself is untouched
        assertTrue(db.ingredientDao().countRecipesUsing("potato") > 0)
    }

    /** Simple stand-in for SettingsRepository: keeps the version in a variable. */
    private class FakeVersionStore : SeedVersionStore {
        var version = 0
        override suspend fun seededDataVersion() = version
        override suspend fun setSeededDataVersion(version: Int) { this.version = version }
    }
}
