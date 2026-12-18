package com.bhavyakorat.ingrediento.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.bhavyakorat.ingrediento.data.db.entity.IngredientEntity
import kotlinx.coroutines.flow.Flow

/*
 * DAO (Data Access Object) = the list of questions the app may ask about ingredients.
 * We only write the question (SQL); Room writes the code that runs it.
 *  - Flow<...>  = a live answer: it re-sends the list whenever the table changes.
 *  - suspend    = runs in the background so the screen never freezes.
 *  - @Upsert    = insert, or update if that id already exists.
 */
@Dao
interface IngredientDao {

    @Query("SELECT * FROM ingredients ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<IngredientEntity>>

    @Query("SELECT * FROM ingredients")
    suspend fun getAll(): List<IngredientEntity>

    @Query("SELECT COUNT(*) FROM ingredients")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM ingredients")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM ingredients WHERE id = :id")
    suspend fun getById(id: String): IngredientEntity?

    @Upsert
    suspend fun upsert(ingredient: IngredientEntity)

    @Upsert
    suspend fun upsertAll(ingredients: List<IngredientEntity>)

    @Query("DELETE FROM ingredients WHERE id = :id")
    suspend fun delete(id: String)

    /** How many recipes use this ingredient (so Studio can warn before deleting it). */
    @Query("SELECT COUNT(*) FROM recipe_ingredients WHERE ingredientId = :id")
    suspend fun countRecipesUsing(id: String): Int
}
