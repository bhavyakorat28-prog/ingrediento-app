package com.bhavyakorat.ingrediento.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.bhavyakorat.ingrediento.data.db.dao.IngredientDao
import com.bhavyakorat.ingrediento.data.db.dao.RecipeDao
import com.bhavyakorat.ingrediento.data.db.entity.IngredientEntity
import com.bhavyakorat.ingrediento.data.db.entity.RecipeEntity
import com.bhavyakorat.ingrediento.data.db.entity.RecipeIngredientCrossRef
import com.bhavyakorat.ingrediento.data.db.entity.RecipeStepEntity

/**
 * The database itself: lists every table (entity) and gives out the DAOs.
 * Room generates the real class at build time. The file on the phone is called `recipes.db`.
 *
 * `version` must go UP whenever a table's columns change, with a Migration that tells Room
 * how to change the OLD file on people's phones (so nobody loses favourites or their recipes).
 *
 * Version history:
 *   1 (Day 2)  the four tables.
 *   2 (Day 4)  + `translations` column on ingredients and recipes (Hindi / Gujarati).
 *              An AutoMigration: Room compares schemas/1.json with schemas/2.json and adds
 *              the new columns itself ("ALTER TABLE ... ADD COLUMN"). Existing rows keep
 *              everything, including ♡ favourites; the new column starts empty ("").
 *   3 (Day 6)  + `aliases`, `regions`, `mealTypes`, `source` columns on recipes (the big
 *              recipe catalogue). Also an AutoMigration; nothing is lost.
 */
@Database(
    entities = [
        IngredientEntity::class,
        RecipeEntity::class,
        RecipeIngredientCrossRef::class,
        RecipeStepEntity::class,
    ],
    version = 3,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun ingredientDao(): IngredientDao
    abstract fun recipeDao(): RecipeDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "recipes.db")
                .build()
    }
}
