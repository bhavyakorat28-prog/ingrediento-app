package com.bhavyakorat.ingrediento.data

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.bhavyakorat.ingrediento.data.db.AppDatabase
import com.bhavyakorat.ingrediento.data.seed.SeedLoader
import com.bhavyakorat.ingrediento.data.seed.SeedVersionStore
import com.bhavyakorat.ingrediento.domain.RecipeMatcher
import com.bhavyakorat.ingrediento.domain.model.MatchStatus
import com.bhavyakorat.ingrediento.domain.model.Recipe
import com.bhavyakorat.ingrediento.domain.model.RecipeIngredient
import com.bhavyakorat.ingrediento.domain.model.RecipeText
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/*
 * Recipe Studio's data rules, on a real in-memory database loaded from the real recipes.json.
 * The repository is set to HINDI on purpose: Studio must still get and save English.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class StudioRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: RecipeRepository
    private val versions = object : SeedVersionStore {
        var version = 0
        override suspend fun seededDataVersion() = version
        override suspend fun setSeededDataVersion(version: Int) { this.version = version }
    }
    private val realJson = File("src/main/assets/recipes.json").readText(Charsets.UTF_8)

    @Before
    fun setUp() = runTest {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(), AppDatabase::class.java,
        ).allowMainThreadQueries().build()
        repository = RecipeRepository(db, language = flowOf("hi"))
        SeedLoader(db, versions) { realJson }.seedIfNeeded()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun studio_gets_english_with_translations_even_when_app_is_hindi() = runTest {
        val screenCopy = repository.observeRecipe("aloo-baingan").first()!!
        assertEquals("आलू बैंगन", screenCopy.name)            // screens: Hindi

        val studioCopy = repository.getRecipeForEditing("aloo-baingan")!!
        assertEquals("Aloo Baingan", studioCopy.name)          // Studio: English
        assertEquals("आलू बैंगन", studioCopy.translations["hi"]?.name)
        assertEquals("Aloo Baingan", repository.observeRecipesForStudio().first().first { it.id == "aloo-baingan" }.name)
    }

    @Test
    fun editing_a_built_in_recipe_marks_it_edited_and_keeps_the_heart() = runTest {
        repository.setFavorite("aloo-baingan", true)
        val original = repository.getRecipeForEditing("aloo-baingan")!!

        // The editor's copy says "not favourite" (stale): saving must not un-heart it.
        repository.saveRecipe(original.copy(description = "My way", isFavorite = false))

        val saved = repository.getRecipeForEditing("aloo-baingan")!!
        assertEquals("My way", saved.description)
        assertTrue(saved.isUserModified)
        assertFalse(saved.isUserCreated)
        assertTrue(saved.isFavorite)
        assertEquals("Aloo Baingan", saved.name)
        assertEquals(original.translations, saved.translations)   // Hindi/Gujarati untouched
        assertEquals(original.steps, saved.steps)
        assertEquals(original.ingredients, saved.ingredients)
    }

    @Test
    fun reseed_never_overwrites_a_studio_edit() = runTest {
        val original = repository.getRecipeForEditing("aloo-baingan")!!
        repository.saveRecipe(original.copy(description = "My way"))

        val newer = realJson
            .replaceFirst(Regex("\"dataVersion\": \\d+"), "\"dataVersion\": 999")
            .replace("\"name\": \"Aloo Baingan\"", "\"name\": \"Aloo Baingan NEW\"")
        SeedLoader(db, versions) { newer }.seedIfNeeded()

        val after = repository.getRecipeForEditing("aloo-baingan")!!
        assertEquals("Aloo Baingan", after.name)
        assertEquals("My way", after.description)
    }

    @Test
    fun new_recipe_is_mine_gets_a_free_id_and_is_matched() = runTest {
        val id = repository.newRecipeId("Aloo Baingan")
        assertEquals("aloo-baingan-2", id)

        val mine = Recipe(
            id = id,
            name = "  Aloo Baingan (Mummy style) ",
            ingredients = listOf(
                RecipeIngredient("potato", " 2 "),
                RecipeIngredient("brinjal", "1"),
            ),
            steps = listOf("Cut.", "  ", "Cook."),          // the blank step is dropped
            translations = mapOf("gu" to RecipeText(name = "બટાકા રીંગણ (મમ્મી)")),
        )
        repository.saveRecipe(mine)

        val saved = repository.getRecipeForEditing(id)
        assertNotNull(saved)
        saved!!
        assertTrue(saved.isUserCreated)
        assertFalse(saved.isUserModified)
        assertEquals("Aloo Baingan (Mummy style)", saved.name)
        assertEquals(listOf("Cut.", "Cook."), saved.steps)
        assertEquals("2", saved.ingredients.first().quantity)
        assertEquals("બટાકા રીંગણ (મમ્મી)", saved.translations["gu"]?.name)

        // And the matcher finds it like any other recipe.
        val ingredients = repository.observeIngredients().first()
        val recipes = repository.observeRecipes().first()
        val staples = ingredients.filter { it.isStaple }.map { it.id }.toSet()
        val outcome = RecipeMatcher.match(recipes, setOf("potato", "brinjal"), staples, assumeStaples = true)
        assertTrue(outcome.ready.any { it.recipe.id == id && it.status == MatchStatus.READY })

        // Re-saving my own recipe keeps it "Mine" (not "Edited").
        repository.saveRecipe(saved.copy(description = "Quick"))
        val again = repository.getRecipeForEditing(id)!!
        assertTrue(again.isUserCreated)
        assertFalse(again.isUserModified)
    }
}
