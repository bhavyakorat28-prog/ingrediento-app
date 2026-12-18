package com.bhavyakorat.ingrediento.ui.ingredients

/*
 * IngredientDraft: the ingredient editor's form, while you are still typing.
 * Pure Kotlin (no Android), so every rule is checked by IngredientDraftTest.
 *
 *  - from(ingredient)    -> fill the form from a saved ingredient
 *  - problems(others)    -> what stops Save (no name, name already used, emoji too long)
 *  - toIngredient(id)    -> the finished Ingredient to save
 *
 * "Other names" (aliases) are typed as one line: "aloo, bataka". Kitchen search finds the
 * ingredient by any of them. Extra Hindi/Gujarati search words from recipes.json are not shown
 * here, but they are KEPT when you save (keptTranslations), so editing never loses data.
 */

import androidx.compose.runtime.Immutable
import com.bhavyakorat.ingrediento.domain.IngredientSearch
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.IngredientText

enum class IngredientProblem { NO_NAME, NAME_TAKEN, EMOJI_TOO_LONG }

@Immutable
data class IngredientDraft(
    /** null = a new ingredient (it gets an id when you save). */
    val id: String? = null,
    val name: String = "",
    val nameHi: String = "",
    val nameGu: String = "",
    val category: String = IngredientSearch.CATEGORY_ORDER.first(),
    val emoji: String = "",
    /** Other names, comma-separated: "aloo, bataka". */
    val aliases: String = "",
    val isStaple: Boolean = false,
    val keptTranslations: Map<String, IngredientText> = emptyMap(),
) {

    /**
     * What is wrong with the form. Empty = ready to save.
     * [others] = every ingredient (the one being edited is skipped by id).
     */
    fun problems(others: List<Ingredient>): Set<IngredientProblem> = buildSet {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) add(IngredientProblem.NO_NAME)
        else if (others.any { it.id != id && it.name.trim().equals(cleanName, ignoreCase = true) }) {
            add(IngredientProblem.NAME_TAKEN)   // two "Potato"s would be confusing everywhere
        }
        // One emoji can be several "characters" inside (👨‍🍳 is 5), so allow a little room.
        if (emoji.trim().length > MAX_EMOJI_LENGTH) add(IngredientProblem.EMOJI_TOO_LONG)
    }

    /** The other names as a clean list ("aloo, bataka" -> ["aloo", "bataka"]). */
    fun aliasList(): List<String> =
        aliases.split(',', '|').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    fun toIngredient(id: String): Ingredient = Ingredient(
        id = id,
        name = name.trim(),
        category = category,
        emoji = emoji.trim().ifEmpty { null },
        aliases = aliasList(),
        isStaple = isStaple,
        translations = buildMap {
            for ((lang, typed) in listOf("hi" to nameHi, "gu" to nameGu)) {
                val kept = keptTranslations[lang] ?: IngredientText()
                val text = kept.copy(name = typed.trim().ifEmpty { null })
                if (text.name != null || text.aliases.isNotEmpty()) put(lang, text)
            }
            // Any other language someone added to recipes.json by hand: keep it as it was.
            keptTranslations.filterKeys { it != "hi" && it != "gu" }.forEach { (k, v) -> put(k, v) }
        },
    )

    /** Same text as [other]? (Used for "Discard changes?") */
    fun sameContentAs(other: IngredientDraft): Boolean = this == other

    companion object {
        const val MAX_EMOJI_LENGTH = 10

        fun from(ingredient: Ingredient) = IngredientDraft(
            id = ingredient.id,
            name = ingredient.name,
            nameHi = ingredient.translations["hi"]?.name.orEmpty(),
            nameGu = ingredient.translations["gu"]?.name.orEmpty(),
            category = ingredient.category,
            emoji = ingredient.emoji.orEmpty(),
            aliases = ingredient.aliases.joinToString(", "),
            isStaple = ingredient.isStaple,
            keptTranslations = ingredient.translations,
        )
    }
}
