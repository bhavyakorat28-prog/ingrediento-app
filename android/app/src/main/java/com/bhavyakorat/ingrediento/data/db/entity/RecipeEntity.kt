package com.bhavyakorat.ingrediento.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** The `recipes` table: one row per dish. Its ingredients and steps live in two other tables. */
@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String? = null,
    /** `Int?` = may be empty (null). We never guess a cooking time. */
    val cookTimeMinutes: Int? = null,
    val servings: Int? = null,
    val isVeg: Boolean = true,
    /** false until a human (Bhavya) has checked the recipe. */
    val verified: Boolean = false,
    /** Free words like "sabzi|everyday", joined by "|" (same trick as ingredient aliases). */
    val tags: String = "",
    /** true = created in Recipe Studio. Re-seeding must never touch it. */
    val isUserCreated: Boolean = false,
    /** true = a built-in recipe that was edited in Studio. Re-seeding must skip it. */
    val isUserModified: Boolean = false,
    val isFavorite: Boolean = false,
    /**
     * Hindi / Gujarati name, description, quantities and steps as JSON text
     * ({"hi":{...},"gu":{...}}, see domain/model/Translations.kt). "" = none. Added in version 2.
     */
    @ColumnInfo(defaultValue = "") val translations: String = "",
    // The next four were added in version 3. The lists are joined by "|", like tags.
    /** Other names of the dish: "Dudhi nu Shaak|Bottle Gourd Curry". */
    @ColumnInfo(defaultValue = "") val aliases: String = "",
    /** "Gujarat|West India" */
    @ColumnInfo(defaultValue = "") val regions: String = "",
    /** "breakfast|snack" (see MealType in Models.kt) */
    @ColumnInfo(defaultValue = "") val mealTypes: String = "",
    /** Where the amounts come from. "" = not written down. */
    @ColumnInfo(defaultValue = "") val source: String = "",
)

/** ["a", " b ", ""]  ->  "a|b" (how lists are stored in one column). */
fun joinList(items: List<String>): String =
    items.map { it.replace('|', ' ').trim() }.filter { it.isNotEmpty() }.joinToString("|")

/** "a|b"  ->  ["a", "b"] */
fun splitList(text: String): List<String> = text.split("|").filter { it.isNotBlank() }
