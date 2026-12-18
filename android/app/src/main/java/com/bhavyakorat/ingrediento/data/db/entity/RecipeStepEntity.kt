package com.bhavyakorat.ingrediento.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey

/** The `recipe_steps` table: "Step 3 of aloo-baingan is: ...". Deleted together with its recipe. */
@Entity(
    tableName = "recipe_steps",
    primaryKeys = ["recipeId", "stepNumber"],
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class RecipeStepEntity(
    val recipeId: String,
    /** 1, 2, 3... */
    val stepNumber: Int,
    val text: String,
)
