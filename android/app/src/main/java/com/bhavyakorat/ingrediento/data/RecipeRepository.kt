package com.bhavyakorat.ingrediento.data

import androidx.room.withTransaction
import com.bhavyakorat.ingrediento.data.db.AppDatabase
import com.bhavyakorat.ingrediento.data.db.entity.IngredientEntity
import com.bhavyakorat.ingrediento.data.db.entity.RecipeEntity
import com.bhavyakorat.ingrediento.data.db.entity.RecipeIngredientCrossRef
import com.bhavyakorat.ingrediento.data.db.entity.RecipeStepEntity
import com.bhavyakorat.ingrediento.data.db.entity.joinList
import com.bhavyakorat.ingrediento.data.db.entity.splitList
import com.bhavyakorat.ingrediento.data.db.relation.RecipeWithDetails
import com.bhavyakorat.ingrediento.domain.RecipeIds
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.Recipe
import com.bhavyakorat.ingrediento.domain.model.RecipeIngredient
import com.bhavyakorat.ingrediento.domain.model.inLanguage
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/*
 * RecipeRepository: the ONE door to recipe data. Screens and ViewModels ask this class,
 * never Room directly. It converts database rows (entities) into plain domain models.
 * Recipe Studio reads and saves through the "Recipe Studio" functions at the bottom.
 *
 * LANGUAGE: every list comes out already in the app's language ([language] = "en", "hi" or
 * "gu"). Pick हिंदी in Settings -> MainActivity updates [language] -> these Flows send the
 * same data again with Hindi names, quantities and steps -> every screen redraws.
 * Ids never change with the language, so matching and favourites don't care.
 *
 * SPEED: turning database rows into recipes (reading the translations' JSON, sorting steps) is real
 * work. `.flowOn(worker)` does it on a background thread, so the main thread (the one that
 * draws the screen) stays free and scrolling stays smooth.
 *
 * DELETE: [deleteRecipe] removes a recipe; [recentlyDeleted] keeps a full copy for a few seconds
 * so the "Undo" snackbar (IngredientoAppRoot) can put it back exactly as it was.
 */
class RecipeRepository(
    private val database: AppDatabase,
    private val language: Flow<String> = flowOf("en"),
    private val deletedRecipes: DeletedRecipesStore = InMemoryDeletedRecipes(),
    /** The background threads that do the converting. */
    private val worker: CoroutineDispatcher = Dispatchers.Default,
) {

    private val ingredientDao = database.ingredientDao()
    private val recipeDao = database.recipeDao()

    /** Live list of every ingredient, A-Z. Updates by itself when the table changes. */
    fun observeIngredients(): Flow<List<Ingredient>> =
        ingredientDao.observeAll().combine(language) { list, lang -> list.map { it.toDomain().inLanguage(lang) } }
            .flowOn(worker)

    /** Live list of every recipe with its ingredients and steps. */
    fun observeRecipes(): Flow<List<Recipe>> =
        recipeDao.observeAllWithDetails().combine(language) { list, lang -> list.map { it.toDomain().inLanguage(lang) } }
            .flowOn(worker)

    /** Live list of the ♡ saved recipes, A-Z. Feeds the Saved tab. */
    fun observeFavorites(): Flow<List<Recipe>> =
        recipeDao.observeFavoritesWithDetails().combine(language) { list, lang -> list.map { it.toDomain().inLanguage(lang) } }
            .flowOn(worker)

    fun observeRecipe(id: String): Flow<Recipe?> =
        recipeDao.observeWithDetails(id).combine(language) { row, lang -> row?.toDomain()?.inLanguage(lang) }
            .flowOn(worker)

    /** Live "how many ingredients, how many recipes" (shown on the Kitchen screen). */
    fun observeCounts(): Flow<DataCounts> =
        combine(ingredientDao.observeCount(), recipeDao.observeCount()) { ingredients, recipes ->
            DataCounts(ingredients, recipes)
        }

    suspend fun setFavorite(recipeId: String, favorite: Boolean) =
        recipeDao.setFavorite(recipeId, favorite)

    // ---- Recipe Studio (Day 5) ---------------------------------------------------------
    // IMPORTANT: everything below works on the ENGLISH recipe with its `translations` kept
    // separately. The Flows above give screens an already-translated copy; saving such a
    // copy would write Hindi into the English fields. So Studio only uses these functions.

    /** Every recipe in English (untranslated), A-Z. For the Studio list. */
    fun observeRecipesForStudio(): Flow<List<Recipe>> =
        recipeDao.observeAllWithDetails().map { list -> list.map { it.toDomain() } }.flowOn(worker)

    /** One recipe exactly as stored: English text + its Hindi/Gujarati `translations`. */
    suspend fun getRecipeForEditing(id: String): Recipe? = recipeDao.getWithDetails(id)?.toDomain()

    /** A fresh id for a new recipe called [name], e.g. "Masala Khichdi" -> "masala-khichdi". */
    suspend fun newRecipeId(name: String): String = RecipeIds.newId(name, recipeDao.getAllIds().toSet())

    /**
     * Saves a recipe from the Studio editor (new or edited) in one transaction.
     * The repository, not the editor, decides the protection flags:
     *  - a NEW recipe            -> isUserCreated = true  ("Mine")
     *  - an edited BUILT-IN one  -> isUserModified = true ("Edited"): re-seeding from
     *                               recipes.json will never overwrite it again
     *  - your own recipe         -> stays isUserCreated
     * The ♡ is always taken from the database, so the editor can't accidentally un-♡ a dish.
     * Blank steps are dropped; text is trimmed.
     */
    suspend fun saveRecipe(recipe: Recipe) = database.withTransaction {
        val existing = recipeDao.getById(recipe.id)
        val toStore = recipe.copy(
            isUserCreated = existing?.isUserCreated ?: true,
            isUserModified = existing != null && !existing.isUserCreated,
            isFavorite = existing?.isFavorite ?: false,
        )
        recipeDao.saveRecipe(toStore.toEntity(), toStore.toLinks(), toStore.toSteps())
    }

    // ---- Delete + Undo -----------------------------------------------------------------

    private val _recentlyDeleted = MutableStateFlow<DeletedRecipe?>(null)

    /** The recipe you deleted last (null = nothing to undo). The Undo snackbar watches this. */
    val recentlyDeleted: StateFlow<DeletedRecipe?> = _recentlyDeleted.asStateFlow()

    /**
     * Deletes a recipe with its ingredient list and steps (the database's CASCADE rule removes
     * those rows by itself). Its ♡ goes with it, so it also leaves the Saved tab.
     * A BUILT-IN recipe is also written on the "deleted" list, so recipes.json never brings it
     * back (decision O8). Returns false if there was no such recipe.
     */
    suspend fun deleteRecipe(id: String): Boolean {
        // A full copy (English + translations + ♡ + Mine/Edited flags) for Undo.
        val copy = recipeDao.getWithDetails(id)?.toDomain() ?: return false
        val builtIn = !copy.isUserCreated
        if (builtIn) deletedRecipes.markDeleted(id)   // first: the seeder must never re-add it
        try {
            recipeDao.deleteRecipe(id)
        } catch (e: Exception) {
            if (builtIn) deletedRecipes.unmarkDeleted(id)   // nothing was deleted: undo the mark
            throw e
        }
        _recentlyDeleted.value = DeletedRecipe(copy, displayName = copy.inLanguage(language.first()).name)
        return true
    }

    /**
     * "Undo": puts the last deleted recipe back exactly as it was (same id, ♡, flags).
     * Never throws (it runs from a snackbar button): returns false if it didn't work.
     */
    suspend fun undoDelete(): Boolean {
        val deleted = _recentlyDeleted.value ?: return false
        val recipe = deleted.recipe
        val ok = runCatching {
            // Not saveRecipe(): that one decides the flags itself. Here we want the old ones back.
            recipeDao.saveRecipe(recipe.toEntity(), recipe.toLinks(), recipe.toSteps())
            deletedRecipes.unmarkDeleted(recipe.id)
        }.isSuccess
        _recentlyDeleted.value = null
        return ok
    }

    /** The snackbar went away without Undo: the deletion is final. */
    fun forgetRecentlyDeleted() {
        _recentlyDeleted.value = null
    }

    // ---- Ingredient manager (Day 5) ------------------------------------------------------
    // Same idea as the recipe part: Studio works on the ENGLISH ingredient + its translations.

    /** Every ingredient in English (with Hindi/Gujarati kept separately), A-Z. */
    fun observeIngredientsForStudio(): Flow<List<Ingredient>> =
        ingredientDao.observeAll().map { list -> list.map { it.toDomain() } }.flowOn(worker)

    suspend fun getIngredientForEditing(id: String): Ingredient? = ingredientDao.getById(id)?.toDomain()

    /** A fresh id for a new ingredient, e.g. "Kokum" -> "kokum" (or "kokum-2" if taken). */
    suspend fun newIngredientId(name: String): String =
        RecipeIds.newId(name, ingredientDao.getAll().map { it.id }.toSet(), fallback = "my-ingredient")

    /**
     * Saves an ingredient from the ingredient editor (new or edited). Like saveRecipe():
     * a new one becomes "Mine", a changed built-in one "Edited" (app updates leave it alone).
     */
    suspend fun saveIngredient(ingredient: Ingredient) = database.withTransaction {
        val existing = ingredientDao.getById(ingredient.id)
        ingredientDao.upsert(
            ingredient.copy(
                isUserCreated = existing?.isUserCreated ?: true,
                isUserModified = existing != null && !existing.isUserCreated,
            ).toEntity(),
        )
    }

    /**
     * Deletes one of YOUR ingredients. Built-in ones can't be deleted (recipes.json would bring
     * them back), and one that a recipe still uses can't either (the recipe would point at nothing).
     */
    suspend fun deleteIngredient(id: String): IngredientDeleteResult = database.withTransaction {
        val existing = ingredientDao.getById(id) ?: return@withTransaction IngredientDeleteResult.NotFound
        if (!existing.isUserCreated) return@withTransaction IngredientDeleteResult.BuiltIn
        val used = ingredientDao.countRecipesUsing(id)
        if (used > 0) return@withTransaction IngredientDeleteResult.UsedBy(used)
        ingredientDao.delete(id)
        IngredientDeleteResult.Deleted
    }
}

/** What happened when you tried to delete an ingredient. */
sealed interface IngredientDeleteResult {
    data object Deleted : IngredientDeleteResult
    data object NotFound : IngredientDeleteResult
    data object BuiltIn : IngredientDeleteResult
    /** [recipes] recipes still use it: remove it from them first. */
    data class UsedBy(val recipes: Int) : IngredientDeleteResult
}

data class DataCounts(val ingredients: Int, val recipes: Int)

/** A just-deleted recipe: the full English copy (for Undo) + its name in the app's language. */
data class DeletedRecipe(val recipe: Recipe, val displayName: String)

// ---- converters: plain domain recipe  ->  database rows (used by saveRecipe) ------------

internal fun Recipe.toEntity() = RecipeEntity(
    id = id,
    name = name.trim(),
    description = description?.trim()?.ifEmpty { null },
    cookTimeMinutes = cookTimeMinutes,
    servings = servings,
    isVeg = isVeg,
    verified = verified,
    tags = tags.map { it.trim() }.filter { it.isNotEmpty() }.joinToString("|"),
    isUserCreated = isUserCreated,
    isUserModified = isUserModified,
    isFavorite = isFavorite,
    translations = TranslationsJson.encodeRecipe(translations),
    aliases = joinList(aliases),
    regions = joinList(regions),
    mealTypes = joinList(mealTypes),
    source = source?.trim().orEmpty(),
)

internal fun Recipe.toLinks() = ingredients.mapIndexed { index, line ->
    RecipeIngredientCrossRef(id, line.ingredientId, line.quantity.trim(), line.isOptional, sortOrder = index)
}

internal fun Recipe.toSteps() = steps.map { it.trim() }.filter { it.isNotEmpty() }
    .mapIndexed { index, text -> RecipeStepEntity(id, stepNumber = index + 1, text = text) }

internal fun Ingredient.toEntity() = IngredientEntity(
    id = id,
    name = name.trim(),
    category = category,
    emoji = emoji?.trim()?.ifEmpty { null },
    aliases = IngredientEntity.joinAliases(aliases),
    isStaple = isStaple,
    isUserCreated = isUserCreated,
    isUserModified = isUserModified,
    translations = TranslationsJson.encodeIngredient(translations),
)

// ---- converters: database row  ->  plain domain object -----------------------------------

internal fun IngredientEntity.toDomain() = Ingredient(
    id = id,
    name = name,
    category = category,
    emoji = emoji,
    aliases = aliasList(),
    isStaple = isStaple,
    translations = TranslationsJson.decodeIngredient(translations),
    isUserCreated = isUserCreated,
    isUserModified = isUserModified,
)

internal fun RecipeWithDetails.toDomain() = Recipe(
    id = recipe.id,
    name = recipe.name,
    description = recipe.description,
    cookTimeMinutes = recipe.cookTimeMinutes,
    servings = recipe.servings,
    isVeg = recipe.isVeg,
    verified = recipe.verified,
    tags = recipe.tags.split("|").filter { it.isNotBlank() },
    ingredients = ingredientLinks.sortedBy { it.sortOrder }.map {
        RecipeIngredient(it.ingredientId, it.quantity, it.isOptional)
    },
    steps = steps.sortedBy { it.stepNumber }.map { it.text },
    isUserCreated = recipe.isUserCreated,
    isUserModified = recipe.isUserModified,
    isFavorite = recipe.isFavorite,
    translations = TranslationsJson.decodeRecipe(recipe.translations),
    aliases = splitList(recipe.aliases),
    regions = splitList(recipe.regions),
    mealTypes = splitList(recipe.mealTypes),
    source = recipe.source.ifBlank { null },
)
