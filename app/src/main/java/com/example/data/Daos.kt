package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RecipeDao {
    @Transaction
    @Query("SELECT * FROM recipes ORDER BY createdAt DESC, id DESC")
    fun observeAllRecipesWithIngredients(): Flow<List<RecipeWithIngredientsEntity>>

    @Transaction
    @Query("SELECT * FROM recipes ORDER BY id ASC")
    suspend fun getAllRecipesOnce(): List<RecipeWithIngredientsEntity>

    @Query("SELECT COUNT(*) FROM recipes")
    suspend fun getRecipeCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipe(recipe: RecipeEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIngredients(ingredients: List<IngredientEntity>)

    @Transaction
    suspend fun insertRecipeWithIngredients(
        recipe: RecipeEntity,
        ingredients: List<IngredientItem>
    ): Long {
        val recipeId = insertRecipe(recipe)
        val entities = ingredients.map {
            IngredientEntity(
                recipeId = recipeId,
                name = it.name.trim(),
                amount = it.amount,
                unit = it.unit.trim(),
                category = it.category.name
            )
        }
        if (entities.isNotEmpty()) insertIngredients(entities)
        return recipeId
    }

    @Query("DELETE FROM recipes WHERE id = :id")
    suspend fun deleteRecipeById(id: Long)
}

@Dao
interface WeekPlanDao {
    @Query("SELECT * FROM week_plan ORDER BY dayIndex ASC")
    fun observeWeekPlan(): Flow<List<WeekPlanEntity>>

    @Query("SELECT * FROM week_plan ORDER BY dayIndex ASC")
    suspend fun getWeekPlanOnce(): List<WeekPlanEntity>

    @Query("SELECT COUNT(*) FROM week_plan")
    suspend fun getWeekPlanCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDayPlan(plan: WeekPlanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(plans: List<WeekPlanEntity>)

    @Query("UPDATE week_plan SET recipeId = NULL WHERE recipeId = :recipeId")
    suspend fun clearRecipeFromPlan(recipeId: Long)
}

@Dao
interface GroceryDao {
    @Query("SELECT * FROM checked_groceries")
    fun observeCheckedGroceries(): Flow<List<CheckedGroceryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setChecked(entry: CheckedGroceryEntity)

    @Query("DELETE FROM checked_groceries")
    suspend fun clearAllChecked()

    @Query("SELECT * FROM custom_groceries ORDER BY id DESC")
    fun observeCustomGroceries(): Flow<List<CustomGroceryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomItem(item: CustomGroceryEntity)

    @Query("UPDATE custom_groceries SET isChecked = :checked WHERE id = :id")
    suspend fun setCustomChecked(id: Long, checked: Boolean)

    @Query("DELETE FROM custom_groceries WHERE id = :id")
    suspend fun deleteCustomItem(id: Long)

    @Query("DELETE FROM custom_groceries WHERE isChecked = 1")
    suspend fun deleteCheckedCustomItems()
}

@Dao
interface SportEventDao {
    @Query("SELECT * FROM sport_events ORDER BY dayIndex ASC, timeText ASC, id ASC")
    fun observeSportEvents(): Flow<List<SportEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSportEvent(event: SportEventEntity): Long

    @Update
    suspend fun updateSportEvent(event: SportEventEntity)

    @Query("UPDATE sport_events SET isCompleted = :completed WHERE id = :id")
    suspend fun setCompleted(id: Long, completed: Boolean)

    @Query("DELETE FROM sport_events WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE sport_events SET isCompleted = 0")
    suspend fun resetAllCompleted()
}
