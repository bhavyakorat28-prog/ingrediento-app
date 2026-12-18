package com.bhavyakorat.ingrediento.data.backup

/*
 * RecipeBackup: Settings -> "Export" and "Import" (Day 5).
 *
 * EXPORT   database  ->  one JSON text in EXACTLY the recipes.json format
 *   - every recipe and every ingredient on this phone (built-in, Edited and Mine),
 *   - in the same order as recipes.json; things YOU made come last, A-Z,
 *   - "dataVersion" = the number in recipes.json + 1.
 *   So the file is (a) a full backup and (b) ready to be pasted over
 *   app/src/main/assets/recipes.json: the next app update then gives your recipes to every
 *   phone (the +1 is what makes phones load it again).
 *   Not in the file: your ♡ and the Mine/Edited marks (recipes.json has no place for them).
 *
 * IMPORT   JSON text  ->  checked  ->  "what would change" (ImportPlan)  ->  you tap Import  ->  written
 *   Rules (Bhavya chose "the file's version wins", 2026-12-14):
 *   - Nothing on the phone is ever deleted. Recipes that are not in the file stay.
 *   - A recipe or ingredient the phone doesn't have          -> added as "Mine".
 *   - The phone has it with the SAME text                    -> left alone (it doesn't turn "Edited").
 *   - The phone has it with DIFFERENT text                   -> the FILE's version is saved.
 *     A built-in one then shows "Edited" (app updates won't overwrite it); yours stays "Mine".
 *   - A built-in recipe you had deleted comes back, marked "Edited" (it's the file's version;
 *     Settings -> Reset to built-in data turns it back into the app's own version).
 *   - Your ♡ stay.
 *   Everything is written in ONE database transaction: if anything goes wrong, nothing changes.
 *
 * The rules that need no database (comparing, ordering) are plain functions at the bottom of
 * this file, so BackupTest can check them.
 */

import androidx.room.withTransaction
import com.bhavyakorat.ingrediento.data.DeletedRecipesStore
import com.bhavyakorat.ingrediento.data.InMemoryDeletedRecipes
import com.bhavyakorat.ingrediento.data.db.AppDatabase
import com.bhavyakorat.ingrediento.data.db.entity.joinList
import com.bhavyakorat.ingrediento.data.db.entity.splitList
import com.bhavyakorat.ingrediento.data.seed.SeedFile
import com.bhavyakorat.ingrediento.data.seed.SeedIngredient
import com.bhavyakorat.ingrediento.data.seed.SeedParser
import com.bhavyakorat.ingrediento.data.seed.SeedRecipe
import com.bhavyakorat.ingrediento.data.seed.SeedRecipeIngredient
import com.bhavyakorat.ingrediento.data.toDomain
import com.bhavyakorat.ingrediento.data.toEntity
import com.bhavyakorat.ingrediento.data.toLinks
import com.bhavyakorat.ingrediento.data.toSteps
import com.bhavyakorat.ingrediento.domain.IngredientSearch
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.Recipe
import com.bhavyakorat.ingrediento.domain.model.RecipeIngredient
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class RecipeBackup(
    private val database: AppDatabase,
    /** Built-in recipes you deleted (the app passes SettingsRepository). Import may bring them back. */
    private val deletedRecipes: DeletedRecipesStore = InMemoryDeletedRecipes(),
    /** The recipes.json text inside the app: Export copies its order, dataVersion and imageAsset names. */
    private val readBuiltInText: () -> String,
) {

    private val ingredientDao = database.ingredientDao()
    private val recipeDao = database.recipeDao()

    /** Builds the export text. Doesn't save anything: AppContainer writes it where you chose. */
    suspend fun export(): ExportedFile = withContext(Dispatchers.IO) {
        val builtIn = runCatching { SeedParser.parse(readBuiltInText()) }.getOrNull()
        val (ingredients, recipes) = readPhone()
        val file = buildExportFile(builtIn, ingredients.values, recipes.values)
        ExportedFile(SeedParser.toJson(file), recipes = file.recipes.size, ingredients = file.ingredients.size)
    }

    /** Reads [text] and says what Import WOULD change. Changes nothing. */
    suspend fun checkImport(text: String): ImportCheck = withContext(Dispatchers.IO) {
        val file = try {
            SeedParser.parse(text)
        } catch (e: Exception) {
            // Not JSON at all, or JSON that isn't shaped like recipes.json.
            return@withContext ImportCheck.Unreadable(shortReason(e))
        }
        val (ingredients, recipes) = readPhone()
        val problems = SeedParser.validate(file, ingredientsOnPhone = ingredients.mapValues { it.value.isStaple })
        if (problems.isNotEmpty()) return@withContext ImportCheck.HasProblems(problems)
        ImportCheck.Ready(file, planImport(file, ingredients, recipes))
    }

    /**
     * Writes a file that [checkImport] said is fine. Returns what it actually changed.
     * Throws if something went wrong; then NOTHING was changed (one transaction).
     */
    suspend fun applyImport(file: SeedFile): ImportPlan = withContext(Dispatchers.IO) {
        val deletedIds = deletedRecipes.deletedBuiltInIds()
        val restoredIds = mutableListOf<String>()

        val plan = database.withTransaction {
            val phoneIngredients = ingredientDao.getAll().associate { it.id to it.toDomain() }
            val phoneRecipes = recipeDao.getAllWithDetails().associate { it.recipe.id to it.toDomain() }
            // Check again: the phone may have changed since checkImport() (an ingredient deleted...).
            val problems = SeedParser.validate(file, ingredientsOnPhone = phoneIngredients.mapValues { it.value.isStaple })
            if (problems.isNotEmpty()) throw IllegalStateException("The file has problems: ${problems.first()}")

            // 1) Ingredients first, because recipes point at them.
            for (seed in file.ingredients) {
                val incoming = seed.toIngredient()
                val onPhone = phoneIngredients[seed.id]
                if (onPhone != null && onPhone.sameContentAs(incoming)) continue   // already the same
                val toStore = incoming.copy(
                    isUserCreated = onPhone?.isUserCreated ?: true,                  // new -> "Mine"
                    isUserModified = onPhone != null && !onPhone.isUserCreated,      // built-in -> "Edited"
                )
                ingredientDao.upsert(toStore.toEntity())
            }

            // 2) Recipes.
            for (seed in file.recipes) {
                val incoming = seed.toRecipe()
                val onPhone = phoneRecipes[seed.id]
                if (onPhone != null && onPhone.sameContentAs(incoming)) continue
                val bringsBackDeletedBuiltIn = onPhone == null && seed.id in deletedIds
                val toStore = incoming.copy(
                    // On the phone: keep its kind (Mine stays Mine, built-in becomes Edited).
                    // Not on the phone: new -> Mine; a deleted built-in one -> Edited.
                    isUserCreated = onPhone?.isUserCreated ?: !bringsBackDeletedBuiltIn,
                    isUserModified = if (onPhone != null) !onPhone.isUserCreated else bringsBackDeletedBuiltIn,
                    isFavorite = onPhone?.isFavorite ?: false,                       // your ♡ stays
                )
                recipeDao.saveRecipe(toStore.toEntity(), toStore.toLinks(), toStore.toSteps())
                if (bringsBackDeletedBuiltIn) restoredIds += seed.id
            }
            planImport(file, phoneIngredients, phoneRecipes)
        }

        // Only after the database part worked: those recipes are no longer on the "deleted" list.
        restoredIds.forEach { deletedRecipes.unmarkDeleted(it) }
        plan
    }

    /** Everything on the phone right now, in English, by id. One transaction = one consistent snapshot. */
    private suspend fun readPhone(): Pair<Map<String, Ingredient>, Map<String, Recipe>> =
        database.withTransaction {
            ingredientDao.getAll().associate { it.id to it.toDomain() } to
                recipeDao.getAllWithDetails().associate { it.recipe.id to it.toDomain() }
        }

    companion object {
        /** "ingrediento-recipes-2026-12-14.json": the name Android's "Save as" screen suggests. */
        fun suggestedFileName(date: LocalDate): String = "ingrediento-recipes-$date.json"

        /** The first line of an error, short enough to show on screen. */
        fun shortReason(e: Throwable): String =
            (e.message ?: e::class.simpleName ?: "Unknown error").lineSequence().first().take(200)
    }
}

/** The export: the file's text + how many recipes and ingredients are in it (for the "Saved" message). */
class ExportedFile(val text: String, val recipes: Int, val ingredients: Int)

/** What [RecipeBackup.checkImport] found. */
sealed interface ImportCheck {
    /** Not a recipe file (or a damaged one). [detail] = the technical reason, useful for Bhavya. */
    data class Unreadable(val detail: String) : ImportCheck
    /** A recipe file, but with mistakes (an unknown ingredient id, a recipe with no steps...). */
    data class HasProblems(val problems: List<String>) : ImportCheck
    /** Fine. [plan] = what Import would change. */
    data class Ready(val file: SeedFile, val plan: ImportPlan) : ImportCheck
}

/**
 * What Import changes: shown in the "Import recipes?" question before, and in the message after.
 * The names are the English names from the file.
 */
data class ImportPlan(
    val newRecipes: List<String> = emptyList(),
    val changedRecipes: List<String> = emptyList(),
    val sameRecipes: Int = 0,
    val newIngredients: List<String> = emptyList(),
    val changedIngredients: List<String> = emptyList(),
    val sameIngredients: Int = 0,
) {
    /** false = the phone already has everything in the file, exactly like this. */
    val changesAnything: Boolean
        get() = newRecipes.isNotEmpty() || changedRecipes.isNotEmpty() ||
            newIngredients.isNotEmpty() || changedIngredients.isNotEmpty()
}

// ---- the rules (plain Kotlin, no database) ---------------------------------------------------

/** Sorts every item of [file] into new / changed / same, compared with what the phone has. */
internal fun planImport(
    file: SeedFile,
    phoneIngredients: Map<String, Ingredient>,
    phoneRecipes: Map<String, Recipe>,
): ImportPlan {
    val newIngredients = mutableListOf<String>()
    val changedIngredients = mutableListOf<String>()
    var sameIngredients = 0
    for (seed in file.ingredients) {
        val onPhone = phoneIngredients[seed.id]
        when {
            onPhone == null -> newIngredients += seed.name.trim()
            onPhone.sameContentAs(seed.toIngredient()) -> sameIngredients++
            else -> changedIngredients += seed.name.trim()
        }
    }
    val newRecipes = mutableListOf<String>()
    val changedRecipes = mutableListOf<String>()
    var sameRecipes = 0
    for (seed in file.recipes) {
        val onPhone = phoneRecipes[seed.id]
        when {
            onPhone == null -> newRecipes += seed.name.trim()
            onPhone.sameContentAs(seed.toRecipe()) -> sameRecipes++
            else -> changedRecipes += seed.name.trim()
        }
    }
    return ImportPlan(newRecipes, changedRecipes, sameRecipes, newIngredients, changedIngredients, sameIngredients)
}

/**
 * Builds the export file from what's on the phone.
 * Order: as in the app's own recipes.json ([builtIn]); items that aren't in it (yours) last, A-Z.
 * That keeps the file easy to compare with recipes.json (only real changes show up).
 */
internal fun buildExportFile(builtIn: SeedFile?, ingredients: Collection<Ingredient>, recipes: Collection<Recipe>): SeedFile {
    val builtInIngredients = builtIn?.ingredients.orEmpty()
    val builtInRecipes = builtIn?.recipes.orEmpty()
    val ingredientPlace = builtInIngredients.withIndex().associate { (index, seed) -> seed.id to index }
    val recipePlace = builtInRecipes.withIndex().associate { (index, seed) -> seed.id to index }
    // The database doesn't keep picture file names (imageAsset) yet, so take them from recipes.json.
    val ingredientImages = builtInIngredients.associate { it.id to it.imageAsset }
    val recipeImages = builtInRecipes.associate { it.id to it.imageAsset }

    return SeedFile(
        dataVersion = (builtIn?.dataVersion ?: 0) + 1,
        categories = ((builtIn?.categories ?: IngredientSearch.CATEGORY_ORDER) + ingredients.map { it.category }).distinct(),
        ingredients = ingredients
            .sortedWith(compareBy<Ingredient> { ingredientPlace[it.id] ?: Int.MAX_VALUE }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }.thenBy { it.id })
            .map { it.toSeed(imageAsset = ingredientImages[it.id]) },
        recipes = recipes
            .sortedWith(compareBy<Recipe> { recipePlace[it.id] ?: Int.MAX_VALUE }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }.thenBy { it.id })
            .map { it.toSeed(imageAsset = recipeImages[it.id]) },
    )
}

/** true = same text and settings. The Mine/Edited marks and the ♡ don't count. */
internal fun Ingredient.sameContentAs(other: Ingredient): Boolean = comparable() == other.comparable()

internal fun Recipe.sameContentAs(other: Recipe): Boolean = comparable() == other.comparable()

// Tidied the same way the database stores things (trimmed text, no empty aliases/steps...),
// so "  Potato" in a file and "Potato" on the phone count as the same.
private fun Ingredient.comparable() = copy(
    name = name.trim(),
    emoji = emoji?.trim()?.ifEmpty { null },
    aliases = aliases.map { it.trim() }.filter { it.isNotEmpty() },
    isUserCreated = false,
    isUserModified = false,
)

private fun Recipe.comparable() = copy(
    name = name.trim(),
    description = description?.trim()?.ifEmpty { null },
    tags = tags.map { it.trim() }.filter { it.isNotEmpty() },
    aliases = splitList(joinList(aliases)),
    regions = splitList(joinList(regions)),
    mealTypes = splitList(joinList(mealTypes)),
    source = source?.trim()?.ifEmpty { null },
    ingredients = ingredients.map { it.copy(quantity = it.quantity.trim()) },
    steps = steps.map { it.trim() }.filter { it.isNotEmpty() },
    isUserCreated = false,
    isUserModified = false,
    isFavorite = false,
)

// ---- converters: file object <-> plain domain object ------------------------------------------

internal fun SeedIngredient.toIngredient() = Ingredient(
    id = id,
    name = name,
    category = category,
    emoji = emoji,
    aliases = aliases,
    isStaple = isStaple,
    translations = translations,
)

internal fun SeedRecipe.toRecipe() = Recipe(
    id = id,
    name = name,
    description = description,
    cookTimeMinutes = cookTimeMinutes,
    servings = servings,
    isVeg = isVeg,
    verified = verified,
    tags = tags,
    ingredients = ingredients.map { RecipeIngredient(it.id, it.quantity, it.optional) },
    steps = steps,
    translations = translations,
    aliases = aliases,
    regions = regions,
    mealTypes = mealTypes,
    source = source,
)

internal fun Ingredient.toSeed(imageAsset: String?) = SeedIngredient(
    id = id,
    name = name,
    category = category,
    emoji = emoji,
    aliases = aliases,
    isStaple = isStaple,
    imageAsset = imageAsset,
    translations = translations,
)

internal fun Recipe.toSeed(imageAsset: String?) = SeedRecipe(
    id = id,
    name = name,
    description = description,
    cookTimeMinutes = cookTimeMinutes,
    servings = servings,
    isVeg = isVeg,
    verified = verified,
    tags = tags,
    ingredients = ingredients.map { SeedRecipeIngredient(it.ingredientId, it.quantity, it.isOptional) },
    steps = steps,
    imageAsset = imageAsset,
    translations = translations,
    aliases = aliases,
    regions = regions,
    mealTypes = mealTypes,
    source = source,
)
