package com.bhavyakorat.ingrediento.data

import com.bhavyakorat.ingrediento.data.seed.SeedFile
import com.bhavyakorat.ingrediento.data.seed.SeedParser
import com.bhavyakorat.ingrediento.domain.RecipeMatcher
import com.bhavyakorat.ingrediento.domain.model.Recipe
import com.bhavyakorat.ingrediento.domain.model.RecipeIngredient
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/*
 * Safety net for recipes.json. Run it after EVERY edit of the file:
 *     gradlew.bat testDebugUnitTest
 * If it fails, the message says exactly what is wrong (e.g. "uses ingredient 'potatoe'
 * which does not exist"). The same checks run inside the app (SeedLoader), where a problem
 * shows an error message instead of loading the data.
 */
class RecipesJsonValidationTest {

    // Unit tests run with the module folder (android/app) as the working directory.
    private val file: SeedFile by lazy {
        val text = File("src/main/assets/recipes.json").readText(Charsets.UTF_8)
        SeedParser.parse(text)
    }

    @Test
    fun recipes_json_has_no_problems() {
        val problems = SeedParser.validate(file)
        assertTrue("recipes.json problems:\n" + problems.joinToString("\n") { " - $it" }, problems.isEmpty())
    }

    /**
     * Every built-in dish and ingredient has Hindi and Gujarati text, with the same number of
     * steps as English. (Inside the app a missing translation just shows English; this test is
     * stricter so we notice when a new recipe was added without its translations.)
     */
    @Test
    fun every_recipe_and_ingredient_is_translated() {
        val problems = SeedParser.translationProblems(file)
        assertTrue("Missing translations:\n" + problems.joinToString("\n") { " - $it" }, problems.isEmpty())
    }

    @Test
    fun has_a_reasonable_amount_of_data() {
        assertTrue("expected at least 25 recipes", file.recipes.size >= 25)
        assertTrue("expected at least 50 ingredients", file.ingredients.size >= 50)
        assertTrue("dataVersion must be 1 or higher", file.dataVersion >= 1)
    }

    @Test
    fun default_staples_are_marked() {
        val expected = setOf(
            "salt", "oil", "water", "turmeric", "red-chilli-powder", "cumin-seeds",
            "mustard-seeds", "coriander-powder", "garam-masala", "sugar", "hing",
        )
        val staples = file.ingredients.filter { it.isStaple }.map { it.id }.toSet()
        assertEquals(expected, staples)
    }

    @Test
    fun new_recipes_are_unverified_until_bhavya_checks_them() {
        // Update this list when Bhavya verifies a recipe. Today nothing is verified.
        val verified = file.recipes.filter { it.verified }.map { it.id }
        assertTrue("These are marked verified: $verified. Only set verified=true after a human checked.", verified.isEmpty())
    }

    @Test
    fun aloo_baingan_matches_the_spec() {
        val r = file.recipes.first { it.id == "aloo-baingan" }
        val required = r.ingredients.filter { !it.optional }.map { it.id }.toSet()
        assertTrue(required.containsAll(setOf("potato", "brinjal", "onion")))
        assertEquals(setOf("tomato", "green-chilli", "ginger-garlic-paste", "coriander-leaves"),
            r.ingredients.filter { it.optional }.map { it.id }.toSet())
    }

    /** Only these regions have Hindi/Gujarati names (RecipeLabels.kt). A typo would show up here. */
    @Test
    fun every_region_is_one_the_app_knows() {
        val labels = File("src/main/java/com/bhavyakorat/ingrediento/ui/components/RecipeLabels.kt").readText()
        val known = Regex("\"([^\"]+)\" -> stringResource\\(R.string.region_").findAll(labels).map { it.groupValues[1] }.toSet()
        val unknown = file.recipes.flatMap { it.regions }.toSet() - known
        assertEquals("add these to RecipeLabels.kt + strings.xml (3 languages)", emptySet<String>(), unknown)
    }

    @Test
    fun every_recipe_can_be_found_by_region_and_meal() {
        assertEquals(emptyList<String>(), file.recipes.filter { it.regions.isEmpty() || it.mealTypes.isEmpty() }.map { it.id })
    }

    /** A dish with meat, fish or egg in it must never carry the green Veg mark (and the other way round). */
    @Test
    fun the_veg_mark_agrees_with_the_ingredients() {
        val nonVeg = file.ingredients.filter { it.category == "Meat, Fish & Eggs" }.map { it.id }.toSet()
        val wrong = file.recipes.filter { r -> r.isVeg == r.ingredients.any { it.id in nonVeg } }.map { it.id }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test
    fun no_two_recipes_have_the_same_name() {
        val twice = file.recipes.groupBy { it.name.lowercase() }.filterValues { it.size > 1 }.keys
        assertEquals(emptySet<String>(), twice)
    }

    /** The golden rule, tested against the REAL file: potato + brinjal + onion -> Aloo Baingan is ready. */
    @Test
    fun golden_flow_with_real_data() {
        val recipes = file.recipes.map { s ->
            Recipe(
                id = s.id, name = s.name,
                ingredients = s.ingredients.map { RecipeIngredient(it.id, it.quantity, it.optional) },
            )
        }
        val staples = file.ingredients.filter { it.isStaple }.map { it.id }.toSet()
        val outcome = RecipeMatcher.match(recipes, setOf("potato", "brinjal", "onion"), staples, assumeStaples = true)
        assertTrue(
            "Aloo Baingan must be in Ready to cook. Ready = ${outcome.ready.map { it.recipe.id }}",
            outcome.ready.any { it.recipe.id == "aloo-baingan" },
        )
    }
}
