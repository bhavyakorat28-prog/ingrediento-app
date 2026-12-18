package com.bhavyakorat.ingrediento.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/*
 * ENTITY = a Kotlin class that Room turns into a database TABLE.
 * This one is the `ingredients` table. One object = one row. One property = one column.
 * See Vault/07 Database and Backend Guide.md for the picture version.
 */
@Entity(tableName = "ingredients")
data class IngredientEntity(
    /** Primary key = the unique "roll number" of this row, e.g. "potato". Never changes. */
    @PrimaryKey val id: String,
    val name: String,
    /** One of the categories in recipes.json, e.g. "Vegetables". */
    val category: String,
    /** One emoji, or null (then the UI shows the first letter). */
    val emoji: String? = null,
    /**
     * Other names used for searching ("aloo", "bataka"). A database cell holds one value,
     * so we store the list as ONE text joined by "|" -> "aloo|bataka". See [ALIAS_SEPARATOR].
     */
    val aliases: String = "",
    /** true = assumed to be in every kitchen (salt, oil...) when the staples toggle is on. */
    val isStaple: Boolean = false,
    /** true = made by Bhavya in Recipe Studio (never touched by re-seeding). */
    val isUserCreated: Boolean = false,
    /** true = a built-in ingredient that Bhavya edited (protected from re-seeding). */
    val isUserModified: Boolean = false,
    /**
     * Hindi / Gujarati names as JSON text, e.g. {"hi":{"name":"आलू"},"gu":{"name":"બટાકા"}}.
     * "" = no translations. Added in database version 2 (see AppDatabase).
     */
    @ColumnInfo(defaultValue = "") val translations: String = "",
) {
    /** The aliases as a proper list again. */
    fun aliasList(): List<String> =
        aliases.split(ALIAS_SEPARATOR).map { it.trim() }.filter { it.isNotEmpty() }

    companion object {
        const val ALIAS_SEPARATOR = "|"
        fun joinAliases(list: List<String>): String =
            list.map { it.trim() }.filter { it.isNotEmpty() }.joinToString(ALIAS_SEPARATOR)
    }
}
