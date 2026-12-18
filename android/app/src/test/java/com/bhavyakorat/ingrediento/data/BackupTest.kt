package com.bhavyakorat.ingrediento.data

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.bhavyakorat.ingrediento.data.backup.ImportCheck
import com.bhavyakorat.ingrediento.data.backup.RecipeBackup
import com.bhavyakorat.ingrediento.data.backup.sameContentAs
import com.bhavyakorat.ingrediento.data.db.AppDatabase
import com.bhavyakorat.ingrediento.data.seed.SeedFile
import com.bhavyakorat.ingrediento.data.seed.SeedLoader
import com.bhavyakorat.ingrediento.data.seed.SeedParser
import com.bhavyakorat.ingrediento.data.seed.SeedRecipe
import com.bhavyakorat.ingrediento.data.seed.SeedRecipeIngredient
import com.bhavyakorat.ingrediento.data.seed.SeedVersionStore
import com.bhavyakorat.ingrediento.domain.IngredientSearch
import com.bhavyakorat.ingrediento.domain.RecipeMatcher
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.IngredientText
import com.bhavyakorat.ingrediento.domain.model.Recipe
import com.bhavyakorat.ingrediento.domain.model.RecipeIngredient
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/*
 * Settings -> Export / Import (data/backup/RecipeBackup.kt), on real in-memory databases
 * loaded from the real recipes.json. Two pretend phones: what phone A exports, phone B imports.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class BackupTest {

    // Windows line endings (\r\n) would only differ in invisible characters: compare without them.
    private val realJson = File("src/main/assets/recipes.json").readText(Charsets.UTF_8).replace("\r\n", "\n")
    private val builtIn = SeedParser.parse(realJson)
    private val builtInVersion = builtIn.dataVersion
    // Counted from the file, so these tests keep working when you add a recipe.
    private val recipeCount = builtIn.recipes.size
    private val ingredientCount = builtIn.ingredients.size

    /** One pretend phone: its own database, "deleted" list, repository and backup. */
    private inner class Phone {
        val db: AppDatabase = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(), AppDatabase::class.java,
        ).allowMainThreadQueries().build()
        val deleted = InMemoryDeletedRecipes()
        val versions = object : SeedVersionStore {
            var version = 0
            override suspend fun seededDataVersion() = version
            override suspend fun setSeededDataVersion(version: Int) { this.version = version }
        }
        val repository = RecipeRepository(db, deletedRecipes = deleted)
        val backup = RecipeBackup(db, deleted) { realJson }
        fun seeder(json: String) = SeedLoader(db, versions, deleted) { json }
    }

    private val phones = mutableListOf<Phone>()

    /** A phone with the app freshly installed (recipes.json loaded). */
    private suspend fun newPhone(): Phone = Phone().also {
        phones += it
        it.seeder(realJson).seedIfNeeded()
    }

    @After
    fun tearDown() = phones.forEach { it.db.close() }

    // Things Bhavya could make in Studio.
    private val whiteOnion = Ingredient(
        id = "white-onion", name = "White Onion", category = "Others", emoji = "🧅",
        translations = mapOf("hi" to IngredientText(name = "सफ़ेद प्याज़")),
    )
    private val kachumber = Recipe(
        id = "onion-kachumber", name = "Onion Kachumber", description = "A quick salad.",
        ingredients = listOf(RecipeIngredient("white-onion", "2, chopped"), RecipeIngredient("sugar", "3 tbsp")),
        steps = listOf("Put the onion in a bowl.", "Add sugar and mix."),
    )

    // ---- Export ------------------------------------------------------------------------------

    @Test
    fun writer_gives_back_recipes_json_exactly() {
        // Read + write without any change = the very same text (same layout, same Hindi letters).
        assertEquals(realJson, SeedParser.toJson(SeedParser.parse(realJson)))
    }

    @Test
    fun export_of_untouched_data_is_recipes_json_with_the_next_data_version() = runTest {
        val exported = newPhone().backup.export()

        val expected = realJson.replaceFirst(
            "\"dataVersion\": $builtInVersion,", "\"dataVersion\": ${builtInVersion + 1},",
        )
        assertEquals(expected, exported.text)
        assertEquals(recipeCount, exported.recipes)
        assertEquals(ingredientCount, exported.ingredients)
    }

    @Test
    fun export_has_my_things_last_and_not_the_recipe_i_deleted() = runTest {
        val phone = newPhone()
        phone.repository.saveIngredient(whiteOnion)
        phone.repository.saveRecipe(kachumber)
        phone.repository.deleteRecipe("aloo-gobi")

        val file = SeedParser.parse(phone.backup.export().text)

        assertEquals("onion-kachumber", file.recipes.last().id)
        assertEquals("white-onion", file.ingredients.last().id)
        assertEquals("सफ़ेद प्याज़", file.ingredients.last().translations["hi"]?.name)
        assertTrue(file.recipes.none { it.id == "aloo-gobi" })
        assertEquals(recipeCount, file.recipes.size)   // all - Aloo Gobi + Onion Kachumber
        // It's a valid recipes.json: it could be pasted into the app as is.
        assertEquals(emptyList<String>(), SeedParser.validate(file))
    }

    @Test
    fun suggested_file_name_has_the_date() {
        assertEquals("ingrediento-recipes-2026-12-14.json", RecipeBackup.suggestedFileName(LocalDate.of(2026, 12, 14)))
    }

    // ---- Import ------------------------------------------------------------------------------

    @Test
    fun importing_my_own_export_changes_nothing() = runTest {
        val phone = newPhone()
        phone.repository.saveIngredient(whiteOnion)
        phone.repository.saveRecipe(kachumber)

        val check = phone.backup.checkImport(phone.backup.export().text) as ImportCheck.Ready

        assertFalse(check.plan.changesAnything)
        assertEquals(recipeCount + 1, check.plan.sameRecipes)
        assertEquals(ingredientCount + 1, check.plan.sameIngredients)
    }

    @Test
    fun new_phone_gets_my_recipes_and_edits_and_keeps_its_own_things() = runTest {
        // Phone A: one new recipe (with a new ingredient) and one edited built-in recipe.
        val a = newPhone()
        a.repository.saveIngredient(whiteOnion)
        a.repository.saveRecipe(kachumber)
        val gobi = a.repository.getRecipeForEditing("aloo-gobi")!!
        a.repository.saveRecipe(gobi.copy(cookTimeMinutes = 50)) // recipes.json says 30
        val backupFile = a.backup.export().text

        // Phone B: its own recipe and a ♡ that are NOT in A's file.
        val b = newPhone()
        b.repository.saveRecipe(kachumber.copy(id = "b-special", name = "B Special", ingredients = listOf(RecipeIngredient("potato"))))
        b.repository.setFavorite("aloo-gobi", true)

        val check = b.backup.checkImport(backupFile) as ImportCheck.Ready
        assertEquals(listOf("Onion Kachumber"), check.plan.newRecipes)
        assertEquals(listOf("Aloo Gobi"), check.plan.changedRecipes)
        assertEquals(recipeCount - 1, check.plan.sameRecipes)
        assertEquals(listOf("White Onion"), check.plan.newIngredients)
        assertEquals(emptyList<String>(), check.plan.changedIngredients)

        val done = b.backup.applyImport(check.file)
        assertEquals(check.plan, done)

        val salad = b.repository.getRecipeForEditing("onion-kachumber")!!
        assertTrue("new recipe = Mine", salad.isUserCreated)
        assertEquals("2, chopped", salad.ingredients.first().quantity)
        assertTrue("new ingredient = Mine", b.repository.getIngredientForEditing("white-onion")!!.isUserCreated)

        val bGobi = b.repository.getRecipeForEditing("aloo-gobi")!!
        assertEquals("the file's version wins", 50, bGobi.cookTimeMinutes)
        assertTrue("built-in + changed = Edited", bGobi.isUserModified && !bGobi.isUserCreated)
        assertTrue("B's ♡ stays", bGobi.isFavorite)

        assertNotNull("nothing is deleted", b.repository.getRecipeForEditing("b-special"))
        assertFalse("same text = untouched", b.repository.getRecipeForEditing("aloo-baingan")!!.isUserModified)
        assertEquals(recipeCount + 2, b.repository.observeCounts().first().recipes)
    }

    @Test
    fun import_brings_back_a_deleted_built_in_recipe_as_edited() = runTest {
        val backupFile = newPhone().backup.export().text
        val b = newPhone()
        b.repository.deleteRecipe("aloo-gobi")
        b.repository.forgetRecentlyDeleted()

        val check = b.backup.checkImport(backupFile) as ImportCheck.Ready
        assertEquals(listOf("Aloo Gobi"), check.plan.newRecipes)
        b.backup.applyImport(check.file)

        val gobi = b.repository.getRecipeForEditing("aloo-gobi")!!
        assertFalse(gobi.isUserCreated)
        assertTrue(gobi.isUserModified)
        assertFalse("no longer on the deleted list", "aloo-gobi" in b.deleted.deletedBuiltInIds())

        // Reset to built-in data makes it the app's own version again.
        b.seeder(realJson).resetToBuiltIn()
        assertFalse(b.repository.getRecipeForEditing("aloo-gobi")!!.isUserModified)
    }

    @Test
    fun a_file_with_one_recipe_may_use_ingredients_already_on_the_phone() = runTest {
        val phone = newPhone()
        val small = SeedFile(
            dataVersion = 1, categories = IngredientSearch.CATEGORY_ORDER, ingredients = emptyList(),
            recipes = listOf(
                SeedRecipe(
                    id = "aloo-fry", name = "Aloo Fry", isVeg = true, verified = false,
                    ingredients = listOf(SeedRecipeIngredient("potato", "2"), SeedRecipeIngredient("salt", "to taste")),
                    steps = listOf("Fry the potatoes with salt."),
                ),
            ),
        )

        val check = phone.backup.checkImport(SeedParser.toJson(small)) as ImportCheck.Ready
        assertEquals(listOf("Aloo Fry"), check.plan.newRecipes)
        phone.backup.applyImport(check.file)

        // It's matched like any other recipe: potato alone (+ staples) -> Ready to cook.
        val recipes = phone.repository.observeRecipes().first()
        val stapleIds = phone.repository.observeIngredients().first().filter { it.isStaple }.map { it.id }.toSet()
        val outcome = RecipeMatcher.match(recipes, selectedIds = setOf("potato"), stapleIds = stapleIds, assumeStaples = true)
        assertTrue(outcome.ready.any { it.recipe.id == "aloo-fry" })
    }

    @Test
    fun a_broken_or_wrong_file_changes_nothing() = runTest {
        val phone = newPhone()
        val before = phone.backup.export().text

        assertTrue(phone.backup.checkImport("hello") is ImportCheck.Unreadable)
        assertTrue(phone.backup.checkImport("{\"recipes\": []}") is ImportCheck.Unreadable)   // not shaped like recipes.json

        // A recipe with an ingredient that exists nowhere, and one made only of staples.
        val wrong = SeedFile(
            dataVersion = 1, categories = IngredientSearch.CATEGORY_ORDER, ingredients = emptyList(),
            recipes = listOf(
                SeedRecipe(id = "mystery", name = "Mystery", isVeg = true, verified = false,
                    ingredients = listOf(SeedRecipeIngredient("unicorn", "1")), steps = listOf("Cook.")),
                SeedRecipe(id = "salty", name = "Salty", isVeg = true, verified = false,
                    ingredients = listOf(SeedRecipeIngredient("salt", "1 tsp")), steps = listOf("Eat.")),
            ),
        )
        val check = phone.backup.checkImport(SeedParser.toJson(wrong)) as ImportCheck.HasProblems
        assertTrue(check.problems.toString(), check.problems.any { "unicorn" in it })
        assertTrue(check.problems.toString(), check.problems.any { "'salty'" in it && "non-staple" in it })

        // Even when called directly, a wrong file is refused as a whole.
        assertTrue(runCatching { phone.backup.applyImport(wrong) }.isFailure)
        assertEquals(before, phone.backup.export().text)
    }

    @Test
    fun extra_spaces_and_mine_edited_marks_dont_count_as_a_change() {
        val potato = Ingredient("potato", "Potato", "Vegetables", "🥔", listOf("aloo"))
        assertTrue(potato.sameContentAs(potato.copy(name = " Potato ", aliases = listOf("aloo", " "), isUserModified = true)))
        assertFalse(potato.sameContentAs(potato.copy(emoji = "🍠")))

        assertTrue(kachumber.sameContentAs(kachumber.copy(isFavorite = true, isUserCreated = true, steps = kachumber.steps + " ")))
        assertFalse(kachumber.sameContentAs(kachumber.copy(steps = kachumber.steps.reversed())))
    }
}
