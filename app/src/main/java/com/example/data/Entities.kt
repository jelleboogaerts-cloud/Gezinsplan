package com.example.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val prepMinutes: Int,
    val baseServings: Double = 4.0,
    val sourceUrl: String = "",
    val notes: String = "",
    val instructions: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "ingredients",
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("recipeId")]
)
data class IngredientEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val recipeId: Long,
    val name: String,
    val amount: Double,
    val unit: String,
    val category: String
)

data class RecipeWithIngredientsEntity(
    @Embedded val recipe: RecipeEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "recipeId"
    )
    val ingredients: List<IngredientEntity>
)

@Entity(tableName = "week_plan")
data class WeekPlanEntity(
    @PrimaryKey val dayIndex: Int,
    val mode: String,
    val recipeId: Long? = null
)

@Entity(tableName = "checked_groceries")
data class CheckedGroceryEntity(
    @PrimaryKey val itemKey: String,
    val isChecked: Boolean
)

@Entity(tableName = "custom_groceries")
data class CustomGroceryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val quantityText: String,
    val category: String,
    val isChecked: Boolean = false
)

@Entity(tableName = "sport_events")
data class SportEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val who: String,
    val sport: String,
    val dayIndex: Int,
    val timeText: String,
    val durationMinutes: Int = 60,
    val location: String = "",
    val reminderMinutesBefore: Int = 30,
    val isCompleted: Boolean = false
)
