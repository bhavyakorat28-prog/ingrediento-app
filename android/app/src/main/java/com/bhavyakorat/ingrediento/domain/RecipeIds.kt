package com.bhavyakorat.ingrediento.domain

/*
 * RecipeIds: makes the id for a NEW recipe (or ingredient) created in Recipe Studio.
 *
 * An id is the permanent "name tag" the database uses (e.g. "aloo-baingan"). It never
 * changes, even if you rename the dish later, so favourites and links keep working.
 * Rules (the same as in recipes.json):
 *   - small letters a-z, digits 0-9 and "-" only
 *   - made from the English name:  "Methi Thepla (Gujarati)"  ->  "methi-thepla-gujarati"
 *   - must not already exist:      "aloo-baingan" taken       ->  "aloo-baingan-2"
 *   - a name with no English letters (e.g. typed in Hindi) -> "my-recipe"
 * Pure Kotlin, no Android: tested in RecipeIdsTest.
 */
object RecipeIds {

    fun newId(name: String, taken: Set<String>, fallback: String = "my-recipe"): String {
        val base = name.lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")   // anything else (spaces, brackets, Hindi letters) -> "-"
            .trim('-')
            .ifEmpty { fallback }
        if (base !in taken) return base
        var n = 2
        while ("$base-$n" in taken) n++
        return "$base-$n"
    }
}
