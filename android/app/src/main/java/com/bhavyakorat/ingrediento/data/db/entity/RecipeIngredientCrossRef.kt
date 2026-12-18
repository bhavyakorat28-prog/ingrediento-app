package com.bhavyakorat.ingrediento.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/*
 * The "link" table `recipe_ingredients`: one row says "this recipe uses this ingredient".
 * A recipe has many ingredients and an ingredient (onion!) is in many recipes, so we link them
 * by id instead of copying names around (a "many-to-many" relationship).
 *
 * Primary key = the PAIR (recipeId + ingredientId): the same ingredient can't appear twice
 * in one recipe.
 *
 * ForeignKey = a safety rule: recipeId must exist in `recipes`, ingredientId must exist in
 * `ingredients`. CASCADE on the recipe means deleting a recipe also deletes its link rows.
 * Deleting an ingredient that a recipe still uses is blocked (RESTRICT), so a recipe can
 * never point at nothing.
 */
@Entity(
    tableName = "recipe_ingredients",
    primaryKeys = ["recipeId", "ingredientId"],
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipeId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = IngredientEntity::class,
            parentColumns = ["id"],
            childColumns = ["ingredientId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    // An index makes "find everything for ingredient X" fast. Room also warns without it.
    indices = [Index("ingredientId")],
)
data class RecipeIngredientCrossRef(
    val recipeId: String,
    val ingredientId: String,
    /** Free text like "2 medium, cubed" or "to taste". */
    val quantity: String = "",
    /** true = nice to have. Optional ingredients never count as "missing". */
    val isOptional: Boolean = false,
    /** Keeps the ingredients in the order written in the recipe. */
    val sortOrder: Int = 0,
)
