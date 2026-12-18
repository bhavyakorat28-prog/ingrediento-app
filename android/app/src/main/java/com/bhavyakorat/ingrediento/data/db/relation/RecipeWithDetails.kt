package com.bhavyakorat.ingrediento.data.db.relation

import androidx.room.Embedded
import androidx.room.Relation
import com.bhavyakorat.ingrediento.data.db.entity.RecipeEntity
import com.bhavyakorat.ingrediento.data.db.entity.RecipeIngredientCrossRef
import com.bhavyakorat.ingrediento.data.db.entity.RecipeStepEntity

/**
 * A recipe together with its link rows and steps, fetched in one go.
 * `@Relation` tells Room: "also load the rows whose recipeId equals this recipe's id".
 * (Ingredient names are looked up separately from the ingredients list; see RecipeRepository.)
 */
data class RecipeWithDetails(
    @Embedded val recipe: RecipeEntity,
    @Relation(parentColumn = "id", entityColumn = "recipeId")
    val ingredientLinks: List<RecipeIngredientCrossRef>,
    @Relation(parentColumn = "id", entityColumn = "recipeId")
    val steps: List<RecipeStepEntity>,
)
