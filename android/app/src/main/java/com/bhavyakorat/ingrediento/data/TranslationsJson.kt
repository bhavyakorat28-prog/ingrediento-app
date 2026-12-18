package com.bhavyakorat.ingrediento.data

/*
 * TranslationsJson: turns the Hindi/Gujarati text into one piece of text for the database
 * (a database cell holds ONE value, the same trick as "aloo|bataka" for aliases) and back.
 *
 *   {"hi": {"name": "आलू"}, "gu": {"name": "બટાકા"}}   <->   Map<"hi" -> IngredientText(...)>
 *
 * A broken value never crashes the app: it is read as "no translations" (English shows).
 */

import com.bhavyakorat.ingrediento.domain.model.IngredientText
import com.bhavyakorat.ingrediento.domain.model.RecipeText
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

internal object TranslationsJson {

    private val json = Json { ignoreUnknownKeys = true }
    private val ingredientMap = MapSerializer(String.serializer(), IngredientText.serializer())
    private val recipeMap = MapSerializer(String.serializer(), RecipeText.serializer())

    fun encodeIngredient(map: Map<String, IngredientText>): String =
        if (map.isEmpty()) "" else json.encodeToString(ingredientMap, map)

    fun decodeIngredient(text: String): Map<String, IngredientText> =
        if (text.isBlank()) emptyMap() else runCatching { json.decodeFromString(ingredientMap, text) }.getOrDefault(emptyMap())

    fun encodeRecipe(map: Map<String, RecipeText>): String =
        if (map.isEmpty()) "" else json.encodeToString(recipeMap, map)

    fun decodeRecipe(text: String): Map<String, RecipeText> =
        if (text.isBlank()) emptyMap() else runCatching { json.decodeFromString(recipeMap, text) }.getOrDefault(emptyMap())
}
