package com.bhavyakorat.ingrediento.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.bhavyakorat.ingrediento.data.db.entity.RecipeEntity
import com.bhavyakorat.ingrediento.data.db.entity.RecipeIngredientCrossRef
import com.bhavyakorat.ingrediento.data.db.entity.RecipeStepEntity
import com.bhavyakorat.ingrediento.data.db.relation.RecipeWithDetails
import kotlinx.coroutines.flow.Flow

/** Questions the app may ask about recipes, their ingredient links and their steps. */
@Dao
interface RecipeDao {

    // @Transaction = "do all of this as one unit": the data is never half-loaded.
    @Transaction
    @Query("SELECT * FROM recipes ORDER BY name COLLATE NOCASE")
    fun observeAllWithDetails(): Flow<List<RecipeWithDetails>>

    @Transaction
    @Query("SELECT * FROM recipes WHERE id = :id")
    fun observeWithDetails(id: String): Flow<RecipeWithDetails?>

    @Transaction
    @Query("SELECT * FROM recipes WHERE id = :id")
    suspend fun getWithDetails(id: String): RecipeWithDetails?

    /** Every recipe with its ingredients and steps, read once (Settings -> Export / Import). */
    @Transaction
    @Query("SELECT * FROM recipes")
    suspend fun getAllWithDetails(): List<RecipeWithDetails>

    @Query("SELECT * FROM recipes")
    suspend fun getAll(): List<RecipeEntity>

    /** Just the recipe row (no ingredients/steps). null = no recipe with this id. */
    @Query("SELECT * FROM recipes WHERE id = :id")
    suspend fun getById(id: String): RecipeEntity?

    /** Every recipe id, so Studio can pick a new id that isn't taken yet. */
    @Query("SELECT id FROM recipes")
    suspend fun getAllIds(): List<String>

    @Query("SELECT COUNT(*) FROM recipes")
    fun observeCount(): Flow<Int>

    /** The ♡ saved recipes (with ingredients + steps), A-Z. Used by the Saved tab. */
    @Transaction
    @Query("SELECT * FROM recipes WHERE isFavorite = 1 ORDER BY name COLLATE NOCASE")
    fun observeFavoritesWithDetails(): Flow<List<RecipeWithDetails>>

    @Query("UPDATE recipes SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Upsert
    suspend fun upsertRecipe(recipe: RecipeEntity)

    @Upsert
    suspend fun upsertIngredientLinks(links: List<RecipeIngredientCrossRef>)

    @Upsert
    suspend fun upsertSteps(steps: List<RecipeStepEntity>)

    // When a recipe is re-saved we wipe its old links/steps first, then write the new ones.
    @Query("DELETE FROM recipe_ingredients WHERE recipeId = :recipeId")
    suspend fun deleteIngredientLinks(recipeId: String)

    @Query("DELETE FROM recipe_steps WHERE recipeId = :recipeId")
    suspend fun deleteSteps(recipeId: String)

    @Query("DELETE FROM recipes WHERE id = :id")
    suspend fun deleteRecipe(id: String)

    /**
     * Saves a whole recipe (row + ingredient links + steps) in one safe transaction.
     * Used by the seed loader now and by Recipe Studio on Day 5.
     * Note: a re-save keeps `isFavorite` because the caller passes the entity it wants stored.
     */
    @Transaction
    suspend fun saveRecipe(
        recipe: RecipeEntity,
        links: List<RecipeIngredientCrossRef>,
        steps: List<RecipeStepEntity>,
    ) {
        upsertRecipe(recipe)
        deleteIngredientLinks(recipe.id)
        deleteSteps(recipe.id)
        upsertIngredientLinks(links)
        upsertSteps(steps)
    }
}
