@file:OptIn(ExperimentalSerializationApi::class)

package com.bhavyakorat.ingrediento.data.seed

import com.bhavyakorat.ingrediento.domain.model.IngredientText
import com.bhavyakorat.ingrediento.domain.model.RecipeText
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

/*
 * These classes mirror the shape of recipes.json (see Vault/09 Recipe Data Format.md).
 * @Serializable lets the kotlinx.serialization library turn JSON text into these objects
 * (reading recipes.json, Import) and back into JSON text (Settings -> Export).
 * Fields with "= default" may be left out of the JSON file.
 *
 * WRITING (Export): a field that still has its default value is left out, EXCEPT the ones
 * marked @EncodeDefault (always written, e.g. "imageAsset": null). That copies the exact
 * style of recipes.json, so an export of untouched data is the same file, line for line
 * (BackupTest checks this).
 */

@Serializable
data class SeedFile(
    val dataVersion: Int,
    val categories: List<String>,
    val ingredients: List<SeedIngredient>,
    val recipes: List<SeedRecipe>,
)

@Serializable
data class SeedIngredient(
    val id: String,
    val name: String,
    val category: String,
    @EncodeDefault val emoji: String? = null,
    val aliases: List<String> = emptyList(),
    @EncodeDefault val isStaple: Boolean = false,
    @EncodeDefault val imageAsset: String? = null,
    /** Optional: {"hi": {"name": "आलू"}, "gu": {"name": "બટાકા"}} */
    val translations: Map<String, IngredientText> = emptyMap(),
)

@Serializable
data class SeedRecipeIngredient(
    val id: String,
    @EncodeDefault val quantity: String = "",
    val optional: Boolean = false,
)

@Serializable
data class SeedRecipe(
    val id: String,
    val name: String,
    /** Optional: other names of the dish. */
    val aliases: List<String> = emptyList(),
    val description: String? = null,
    val cookTimeMinutes: Int? = null,
    val servings: Int? = null,
    val isVeg: Boolean,
    val verified: Boolean,
    /** Optional: ["Gujarat", "West India"]. */
    val regions: List<String> = emptyList(),
    /** Optional: any of "breakfast", "main", "snack", "sweet", "side". */
    val mealTypes: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    /** Optional: where the amounts come from. */
    val source: String? = null,
    val ingredients: List<SeedRecipeIngredient>,
    val steps: List<String>,
    @EncodeDefault val imageAsset: String? = null,
    /** Optional: {"hi": {name, description, quantities, steps}, "gu": {...}} */
    val translations: Map<String, RecipeText> = emptyMap(),
)
