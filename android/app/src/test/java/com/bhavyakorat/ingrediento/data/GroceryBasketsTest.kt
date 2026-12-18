package com.bhavyakorat.ingrediento.data

import com.bhavyakorat.ingrediento.data.backup.toIngredient
import com.bhavyakorat.ingrediento.data.backup.toRecipe
import com.bhavyakorat.ingrediento.data.seed.SeedParser
import com.bhavyakorat.ingrediento.domain.IngredientSearch
import com.bhavyakorat.ingrediento.domain.RecipeMatcher
import com.bhavyakorat.ingrediento.domain.model.MatchOutcome
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/*
 * "I have these groceries at home. What can I cook?", tried with REAL Indian shopping baskets on
 * the REAL recipes.json. Each test says which well-known dishes must show up for a basket.
 * If one fails after you edited recipes.json, a dish probably got a new REQUIRED ingredient
 * (should it be "optional": true?).
 */
class GroceryBasketsTest {

    private val file = SeedParser.parse(File("src/main/assets/recipes.json").readText(Charsets.UTF_8))
    private val recipes = file.recipes.map { it.toRecipe() }
    private val ingredients = file.ingredients.map { it.toIngredient() }
    private val staples = ingredients.filter { it.isStaple }.map { it.id }.toSet()

    private fun basket(vararg ids: String, staplesAtHome: Boolean = true): MatchOutcome {
        val unknown = ids.toSet() - ingredients.map { it.id }.toSet()
        assertTrue("typo in this test: $unknown", unknown.isEmpty())
        return RecipeMatcher.match(recipes, ids.toSet(), staples, staplesAtHome)
    }

    private fun MatchOutcome.mustBeReady(vararg ids: String) {
        val ready = ready.map { it.recipe.id }
        assertEquals("missing from Ready to cook (ready = $ready)", emptyList<String>(), ids.toList() - ready.toSet())
    }

    private fun MatchOutcome.mustBeAlmost(id: String, missing: Set<String>) {
        val match = almost.firstOrNull { it.recipe.id == id }
        assertTrue("$id should be Almost there", match != null)
        assertEquals("what is missing for $id", missing, match!!.missingIngredientIds.toSet())
    }

    /** The golden rule of the app. */
    @Test
    fun potato_brinjal_onion_gives_aloo_baingan() =
        basket("potato", "brinjal", "onion").mustBeReady("aloo-baingan", "jeera-aloo")

    @Test
    fun potato_onion_tomato() =
        basket("potato", "onion", "tomato").mustBeReady("jeera-aloo", "bataka-nu-shaak", "aloo-chokha")

    @Test
    fun rice_and_moong_dal() =
        basket("rice", "moong-dal").mustBeReady("khichdi", "moong-dal", "jeera-rice", "ven-pongal")

    @Test
    fun wheat_flour_and_potato() =
        basket("wheat-flour", "potato").mustBeReady("aloo-paratha", "chapati", "puri", "jeera-aloo")

    @Test
    fun besan_and_onion() =
        basket("besan", "onion").mustBeReady("besan-chilla", "kanda-bhaji", "zunka")

    @Test
    fun brinjal_onion_tomato() =
        basket("brinjal", "onion", "tomato").mustBeReady("baingan-bharta", "baingan-chokha")

    @Test
    fun spinach_and_potato() =
        basket("spinach", "potato").mustBeReady("aloo-palak")

    @Test
    fun curd_and_besan() =
        basket("curd", "besan").mustBeReady("gujarati-kadhi", "khandvi", "rajasthani-kadhi")

    @Test
    fun rice_and_urad_dal_soaked_for_breakfast() =
        basket("rice", "urad-dal").mustBeReady("idli", "dosa", "uttapam", "medu-vada")

    /** Fasting day: sabudana, potato, peanuts. */
    @Test
    fun vrat_basket() =
        basket("sabudana", "potato", "peanuts").mustBeReady("sabudana-khichdi", "sabudana-vada")

    @Test
    fun eggs_onion_tomato() =
        basket("egg", "onion", "tomato").mustBeReady("egg-bhurji", "egg-curry", "masala-omelette")

    @Test
    fun chicken_onion_tomato() =
        basket("chicken", "onion", "tomato").mustBeReady("chicken-curry")

    @Test
    fun milk_and_rice() =
        basket("milk", "rice").mustBeReady("kheer", "payesh", "phirni")

    /** One thing short: "Almost there" must say exactly what to buy. */
    @Test
    fun almost_there_names_the_missing_thing() {
        basket("potato", "onion").mustBeAlmost("aloo-baingan", setOf("brinjal"))
        basket("spinach", "onion").mustBeAlmost("palak-paneer", setOf("paneer"))
        basket("rice").mustBeAlmost("khichdi", setOf("moong-dal"))
    }

    /** Optional things never block a dish: Aloo Baingan is ready without tomato or coriander. */
    @Test
    fun optional_ingredients_are_never_missing() {
        val all = listOf(basket("potato", "brinjal", "onion"), basket("rice", "curd"), basket("wheat-flour", "potato"))
        for (outcome in all) for (match in outcome.almost) {
            val optional = match.recipe.ingredients.filter { it.isOptional }.map { it.ingredientId }.toSet()
            assertEquals(match.recipe.id, emptySet<String>(), match.missingIngredientIds.toSet() intersect optional)
        }
    }

    /** With the staples switch OFF, oil and salt are missing again: nothing pretends to be ready. */
    @Test
    fun without_staples_nothing_is_ready_from_potato_alone() {
        assertTrue(basket("potato", staplesAtHome = false).ready.isEmpty())
    }

    /** Every recipe must be findable: pick exactly its required things and it has to be Ready. */
    @Test
    fun every_recipe_is_ready_when_you_have_its_required_ingredients() {
        val notFound = recipes.filter { recipe ->
            val picks = recipe.ingredients.filter { !it.isOptional && it.ingredientId !in staples }.map { it.ingredientId }.toSet()
            RecipeMatcher.match(recipes, picks, staples, true).ready.none { it.recipe.id == recipe.id }
        }
        assertEquals(emptyList<String>(), notFound.map { it.id })
    }

    /** Every ingredient must be useful: tapping it alone leads to at least one dish that uses it. */
    @Test
    fun every_ingredient_is_used_by_a_recipe() {
        val used = recipes.flatMap { r -> r.ingredients.map { it.ingredientId } }.toSet()
        assertEquals(emptyList<String>(), ingredients.map { it.id } - used)
    }

    /** People type the regional name: the right tile must come first or second. */
    @Test
    fun regional_names_find_the_ingredient() {
        val expected = mapOf(
            "aloo" to "potato",
            "ringan" to "brinjal",
            "kanda" to "onion",
            "bhindi" to "okra",
            "dudhi" to "bottle-gourd",
            "karela" to "bitter-gourd",
            "tindora" to "ivy-gourd",
            "parwal" to "pointed-gourd",
            "turiya" to "ridge-gourd",
            "gawar" to "cluster-beans",
            "kaddu" to "pumpkin",
            "mooli" to "radish",
            "saragva" to "drumstick",
            "vazhakkai" to "raw-banana",
            "suran" to "yam",
            "sabudana" to "sabudana",
            "atta" to "wheat-flour",
            "suji" to "rava",
            "matki" to "moth-beans",
            "kulith" to "horse-gram",
            "kala chana" to "black-chickpeas",
            "lobia" to "black-eyed-peas",
            "tuvar" to "toor-dal",
            "adad" to "urad-dal",
            "mawa" to "khoya",
            "imli" to "tamarind",
            "til" to "sesame-seeds",
            "elaichi" to "cardamom",
            "saunf" to "fennel-seeds",
            "kesar" to "saffron",
            "kaju" to "cashews",
            "badam" to "almonds",
            "nariyal" to "coconut",
            "mamra" to "puffed-rice",
            "keema" to "minced-meat",
            "jhinga" to "prawns",
            "machli" to "fish",
            "posto" to "poppy-seeds",
        )
        val wrong = expected.filter { (typed, id) -> IngredientSearch.filter(ingredients, typed, null).take(2).none { it.id == id } }
        assertEquals(emptyMap<String, String>(), wrong)
    }
}
