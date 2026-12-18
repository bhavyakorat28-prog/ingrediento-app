package com.bhavyakorat.ingrediento.data

/*
 * DeletedRecipesStore: remembers the ids of BUILT-IN recipes (the ones from recipes.json)
 * that you deleted in Recipe Studio.
 *
 * Why do we need this? Deleting a row from the database is not enough: the next time the app
 * loads a newer recipes.json (a higher dataVersion), SeedLoader would see "aloo-baingan is
 * missing" and add it again. So SeedLoader asks this list first and skips those ids.
 * (Decision O8 in Vault/02 Decisions.md: a deleted built-in recipe STAYS deleted.)
 *
 * Your OWN recipes ("Mine") are not listed here: recipes.json doesn't know them, so nothing
 * could bring them back anyway.
 *
 * In the app, SettingsRepository (DataStore) keeps this list on the phone.
 * Tests use [InMemoryDeletedRecipes], which forgets everything when the test ends.
 */
interface DeletedRecipesStore {
    suspend fun deletedBuiltInIds(): Set<String>
    suspend fun markDeleted(recipeId: String)
    suspend fun unmarkDeleted(recipeId: String)
    /** Forget every deleted id (Settings -> Reset to built-in data). */
    suspend fun clearDeleted()
}

/** A simple in-memory version (for tests, and as a safe default). */
class InMemoryDeletedRecipes : DeletedRecipesStore {
    private val ids = mutableSetOf<String>()
    override suspend fun deletedBuiltInIds(): Set<String> = ids.toSet()
    override suspend fun markDeleted(recipeId: String) { ids += recipeId }
    override suspend fun unmarkDeleted(recipeId: String) { ids -= recipeId }
    override suspend fun clearDeleted() = ids.clear()
}
