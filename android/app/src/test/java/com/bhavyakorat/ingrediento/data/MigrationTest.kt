package com.bhavyakorat.ingrediento.data

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.bhavyakorat.ingrediento.data.db.AppDatabase
import java.io.File
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The database upgrades must keep people's data:
 *   1 -> 2  the new `translations` columns,
 *   2 -> 3  the new `aliases`, `regions`, `mealTypes`, `source` columns on recipes.
 *
 * How: build a REAL old database file exactly as the old app made it (the SQL comes
 * from schemas/1.json or 2.json, which Room saved when that version was built), put a ♡ favourite and a
 * user recipe in it, then open it with TODAY's AppDatabase. Room runs the upgrade, then
 * checks every table matches the newest version; if anything were wrong, opening would throw.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class MigrationTest {

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val dbFile = context.getDatabasePath("migration-test.db")
    private var database: AppDatabase? = null

    @After
    fun tearDown() {
        database?.close()
        context.deleteDatabase(dbFile.name)
    }

    /** Creates a database file of an old [version] from schemas/[version].json. */
    private fun createVersion(version: Int, fill: (SQLiteDatabase) -> Unit) {
        val schema = Json.parseToJsonElement(
            File("schemas/com.bhavyakorat.ingrediento.data.db.AppDatabase/$version.json").readText(),
        ).jsonObject.getValue("database").jsonObject
        dbFile.parentFile?.mkdirs()
        val db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        for (entity in schema.getValue("entities").jsonArray) {
            val table = entity.jsonObject.getValue("tableName").jsonPrimitive.content
            fun sql(raw: String) = raw.replace("\${TABLE_NAME}", table)
            db.execSQL(sql(entity.jsonObject.getValue("createSql").jsonPrimitive.content))
            entity.jsonObject["indices"]?.jsonArray?.forEach {
                db.execSQL(sql(it.jsonObject.getValue("createSql").jsonPrimitive.content))
            }
        }
        schema.getValue("setupQueries").jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
        db.version = version
        fill(db)
        db.close()
    }

    @Test
    fun upgrade_from_1_keeps_favourites_and_user_recipes() = runTest {
        createVersion(1) { db ->
            db.execSQL(
                "INSERT INTO ingredients (id, name, category, emoji, aliases, isStaple, isUserCreated, isUserModified) " +
                    "VALUES ('potato', 'Potato', 'Vegetables', '🥔', 'aloo', 0, 0, 0)",
            )
            db.execSQL(
                "INSERT INTO recipes (id, name, description, cookTimeMinutes, servings, isVeg, verified, tags, " +
                    "isUserCreated, isUserModified, isFavorite) " +
                    "VALUES ('mummy-aloo', 'Mummy''s Aloo', NULL, NULL, NULL, 1, 1, '', 1, 0, 1)",
            )
        }

        // Opening with today's code = the upgrade runs (AutoMigrations 1 -> 2 -> 3) and is checked.
        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.name)
            .allowMainThreadQueries()
            .build()
            .also { database = it }

        val recipe = db.recipeDao().getAll().single()
        assertEquals("Mummy's Aloo", recipe.name)
        assertTrue("♡ must survive the upgrade", recipe.isFavorite)
        assertTrue("still Bhavya's own recipe", recipe.isUserCreated)
        assertEquals("", recipe.translations) // new column starts empty = English only

        val potato = db.ingredientDao().getAll().single()
        assertEquals("aloo", potato.aliases)
        assertEquals("", potato.translations)
    }

    @Test
    fun upgrade_from_2_keeps_everything_and_adds_empty_columns() = runTest {
        createVersion(2) { db ->
            db.execSQL(
                "INSERT INTO recipes (id, name, description, cookTimeMinutes, servings, isVeg, verified, tags, " +
                    "isUserCreated, isUserModified, isFavorite, translations) " +
                    "VALUES ('jeera-aloo', 'My Jeera Aloo', NULL, 20, 2, 1, 1, 'sabzi', 0, 1, 1, '{\"hi\":{\"name\":\"जीरा आलू\"}}')",
            )
        }

        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.name)
            .allowMainThreadQueries()
            .build()
            .also { database = it }

        val recipe = db.recipeDao().getAll().single()
        assertEquals("My Jeera Aloo", recipe.name)
        assertTrue(recipe.isFavorite && recipe.isUserModified)
        assertTrue("translations stay", "जीरा आलू" in recipe.translations)
        assertEquals(listOf("", "", "", ""), listOf(recipe.aliases, recipe.regions, recipe.mealTypes, recipe.source))
    }
}
