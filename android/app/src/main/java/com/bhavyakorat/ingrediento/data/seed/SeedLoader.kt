package com.bhavyakorat.ingrediento.data.seed

import androidx.room.withTransaction
import com.bhavyakorat.ingrediento.data.DeletedRecipesStore
import com.bhavyakorat.ingrediento.data.InMemoryDeletedRecipes
import com.bhavyakorat.ingrediento.data.TranslationsJson
import com.bhavyakorat.ingrediento.data.db.AppDatabase
import com.bhavyakorat.ingrediento.data.db.entity.IngredientEntity
import com.bhavyakorat.ingrediento.data.db.entity.RecipeEntity
import com.bhavyakorat.ingrediento.data.db.entity.RecipeIngredientCrossRef
import com.bhavyakorat.ingrediento.data.db.entity.RecipeStepEntity
import com.bhavyakorat.ingrediento.data.db.entity.joinList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What happened when the app tried to load recipes.json. The UI shows [Failed.message]. */
sealed interface SeedResult {
    /** recipes.json was loaded or updated. [skippedUserItems] = items kept because Bhavya edited them. */
    data class Loaded(val dataVersion: Int, val skippedUserItems: Int) : SeedResult
    /** The database already has this version: nothing to do. */
    data object UpToDate : SeedResult
    /** Something was wrong. The app keeps working with whatever the database already has. */
    data class Failed(val message: String) : SeedResult
}

/**
 * Remembers which recipes.json version is already in the database.
 * It's an interface (a "promise of functions") so tests can use a simple fake.
 * In the app, SettingsRepository (DataStore) does this job.
 */
interface SeedVersionStore {
    suspend fun seededDataVersion(): Int
    suspend fun setSeededDataVersion(version: Int)
}

/*
 * SeedLoader: copies the built-in recipes from recipes.json into the database.
 *
 *  - First launch (nothing loaded yet)         -> load everything.
 *  - recipes.json has a HIGHER dataVersion     -> update the built-in items.
 *  - The database is empty (e.g. it was wiped) -> load everything again.
 *  - Otherwise                                 -> do nothing (fast).
 *
 * THE GOLDEN RULE: anything Bhavya created or edited in Recipe Studio
 * (isUserCreated / isUserModified) is NEVER overwritten. Favourites are kept too.
 * The only exception: Settings -> "Reset to built-in data" ([resetToBuiltIn]), which YOU
 * start on purpose. It undoes edits to built-in recipes; your own recipes still stay.
 * Recipes removed from recipes.json stay in the database (we never delete anything).
 * A built-in recipe you DELETED in Studio is skipped (its id is in [deletedRecipes]),
 * so an app update can never bring it back. Settings -> Reset to built-in data clears that list.
 *
 * A broken recipes.json never crashes the app: we return [SeedResult.Failed] and change
 * nothing (everything is written in ONE transaction: all or nothing).
 *
 * @param deletedRecipes ids of built-in recipes you deleted (the app passes SettingsRepository).
 * @param readSeedText gives the recipes.json text. The app reads it from assets;
 *                     tests pass any text they like.
 */
class SeedLoader(
    private val database: AppDatabase,
    private val versionStore: SeedVersionStore,
    private val deletedRecipes: DeletedRecipesStore = InMemoryDeletedRecipes(),
    private val readSeedText: () -> String,
) {

    suspend fun seedIfNeeded(): SeedResult = withContext(Dispatchers.IO) {
        try {
            val file = readValidFile()

            val databaseIsEmpty = database.ingredientDao().count() == 0
            if (!databaseIsEmpty && file.dataVersion <= versionStore.seededDataVersion()) {
                return@withContext SeedResult.UpToDate
            }

            val deletedIds = deletedRecipes.deletedBuiltInIds()
            val skipped = database.withTransaction { applySeed(file, deletedIds, keepEdits = true) }
            versionStore.setSeededDataVersion(file.dataVersion)
            SeedResult.Loaded(file.dataVersion, skipped)
        } catch (e: BadSeedFile) {
            SeedResult.Failed(e.message)
        } catch (e: Exception) {
            // Covers: file missing, JSON typo (SerializationException), database problem.
            SeedResult.Failed("Could not load the built-in recipes: ${e.message ?: e::class.simpleName}")
        }
    }

    /**
     * Settings -> "Reset to built-in data" (decision O8). Loads recipes.json again and:
     *  - brings back every built-in recipe you DELETED (the deleted list is emptied),
     *  - undoes your changes to built-in recipes ("Edited" ones get the recipes.json version again),
     *  - KEEPS your own recipes ("Mine") and every ♡.
     * All in one transaction: if anything goes wrong, nothing changes.
     */
    suspend fun resetToBuiltIn(): SeedResult = withContext(Dispatchers.IO) {
        try {
            val file = readValidFile()
            val kept = database.withTransaction { applySeed(file, deletedIds = emptySet(), keepEdits = false) }
            deletedRecipes.clearDeleted()   // only after the database part worked
            versionStore.setSeededDataVersion(file.dataVersion)
            SeedResult.Loaded(file.dataVersion, kept)
        } catch (e: BadSeedFile) {
            SeedResult.Failed(e.message)
        } catch (e: Exception) {
            SeedResult.Failed("Could not reset the built-in recipes: ${e.message ?: e::class.simpleName}")
        }
    }

    /** Reads recipes.json and checks it. Throws [BadSeedFile] if the checker finds problems. */
    private fun readValidFile(): SeedFile {
        val file = SeedParser.parse(readSeedText())
        val problems = SeedParser.validate(file)
        if (problems.isNotEmpty()) {
            throw BadSeedFile("recipes.json has ${problems.size} problem(s). First one: ${problems.first()}")
        }
        return file
    }

    private class BadSeedFile(override val message: String) : Exception(message)

    /**
     * Writes everything. Returns how many of YOUR items were left alone.
     * @param deletedIds built-in recipes you deleted: not added again.
     * @param keepEdits true = leave "Edited" built-in items alone (normal update);
     *                  false = overwrite them with recipes.json (Reset). "Mine" is always kept.
     */
    private suspend fun applySeed(file: SeedFile, deletedIds: Set<String>, keepEdits: Boolean): Int {
        val ingredientDao = database.ingredientDao()
        val recipeDao = database.recipeDao()
        var skipped = 0

        // 1) Ingredients first, because recipes point at them.
        val existingIngredients = ingredientDao.getAll().associateBy { it.id }
        for (seed in file.ingredients) {
            val existing = existingIngredients[seed.id]
            if (existing != null && (existing.isUserCreated || (keepEdits && existing.isUserModified))) {
                skipped++
                continue
            }
            ingredientDao.upsert(seed.toEntity())
        }

        // 2) Recipes. Ones you deleted in Studio stay deleted.
        val existingRecipes = recipeDao.getAll().associateBy { it.id }
        for (seed in file.recipes) {
            if (seed.id in deletedIds) continue
            val existing = existingRecipes[seed.id]
            if (existing != null && (existing.isUserCreated || (keepEdits && existing.isUserModified))) {
                skipped++
                continue
            }
            recipeDao.saveRecipe(
                recipe = seed.toEntity(keepFavorite = existing?.isFavorite ?: false),
                links = seed.ingredients.mapIndexed { index, ri ->
                    RecipeIngredientCrossRef(seed.id, ri.id, ri.quantity, ri.optional, sortOrder = index)
                },
                steps = seed.steps.mapIndexed { index, text ->
                    RecipeStepEntity(seed.id, stepNumber = index + 1, text = text.trim())
                },
            )
        }
        return skipped
    }

    companion object {
        const val ASSET_NAME = "recipes.json"
    }
}

// ---- converters: JSON object -> database row ----------------------------------------------

private fun SeedIngredient.toEntity() = IngredientEntity(
    id = id,
    name = name.trim(),
    category = category,
    emoji = emoji?.takeIf { it.isNotBlank() },
    aliases = IngredientEntity.joinAliases(aliases),
    isStaple = isStaple,
    translations = TranslationsJson.encodeIngredient(translations),
)

private fun SeedRecipe.toEntity(keepFavorite: Boolean) = RecipeEntity(
    id = id,
    name = name.trim(),
    description = description?.trim()?.takeIf { it.isNotEmpty() },
    cookTimeMinutes = cookTimeMinutes,
    servings = servings,
    isVeg = isVeg,
    verified = verified,
    tags = tags.joinToString("|"),
    isFavorite = keepFavorite,   // keep the heart the user gave it
    translations = TranslationsJson.encodeRecipe(translations),
    aliases = joinList(aliases),
    regions = joinList(regions),
    mealTypes = joinList(mealTypes),
    source = source?.trim().orEmpty(),
)
