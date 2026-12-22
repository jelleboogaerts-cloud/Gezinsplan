package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

class GezinsplanRepository(
    context: Context,
    private val db: AppDatabase = AppDatabase.getInstance(context)
) {
    private val prefs = context.applicationContext.getSharedPreferences("gezinsplan_prefs", Context.MODE_PRIVATE)
    private val recipeDao = db.recipeDao()
    private val weekPlanDao = db.weekPlanDao()
    private val groceryDao = db.groceryDao()
    private val sportEventDao = db.sportEventDao()

    private val _portionTarget = MutableStateFlow(loadSavedPortionTarget())
    val portionTarget: StateFlow<FamilyPortionTarget> = _portionTarget.asStateFlow()

    val recipes: Flow<List<RecipeModel>> = recipeDao.observeAllRecipesWithIngredients()
        .map { list -> list.map { it.toDomain() } }

    val weekPlanEntities: Flow<List<WeekPlanEntity>> = weekPlanDao.observeWeekPlan()

    val checkedGroceries: Flow<Set<String>> = groceryDao.observeCheckedGroceries()
        .map { list -> list.filter { it.isChecked }.map { it.itemKey }.toSet() }

    val customGroceries: Flow<List<CustomGroceryEntity>> = groceryDao.observeCustomGroceries()

    val sportEvents: Flow<List<SportEventModel>> = sportEventDao.observeSportEvents()
        .map { list -> list.map { it.toDomain() } }

    private fun loadSavedPortionTarget(): FamilyPortionTarget {
        val saved = prefs.getString("portion_target", FamilyPortionTarget.FAMILY_3_5.name)
        return FamilyPortionTarget.entries.firstOrNull { it.name == saved }
            ?: FamilyPortionTarget.FAMILY_3_5
    }

    fun setPortionTarget(target: FamilyPortionTarget) {
        _portionTarget.value = target
        prefs.edit().putString("portion_target", target.name).apply()
    }

    suspend fun ensureSeeded() {
        val recipeCount = recipeDao.getRecipeCount()
        if (recipeCount == 0) {
            for (seed in SeedData.starterRecipes) {
                recipeDao.insertRecipeWithIngredients(
                    recipe = RecipeEntity(
                        title = seed.title,
                        prepMinutes = seed.prepMinutes,
                        baseServings = 4.0,
                        notes = seed.notes,
                        instructions = seed.instructions
                    ),
                    ingredients = seed.ingredients
                )
            }
            prefs.edit().putInt("seed_version", 2).apply()
        }

        if (weekPlanDao.getWeekPlanCount() < 7) {
            val allRecipes = recipeDao.getAllRecipesOnce().map { it.toDomain() }
            val defaultModes = mapOf(
                0 to MealMode.QUICK,      // Maandag
                1 to MealMode.QUICK,      // Dinsdag (sportdag)
                2 to MealMode.ELABORATE,  // Woensdag
                3 to MealMode.QUICK,      // Donderdag (sportdag)
                4 to MealMode.QUICK,      // Vrijdag
                5 to MealMode.ELABORATE,  // Zaterdag
                6 to MealMode.ELABORATE   // Zondag
            )
            val plans = OverlapOptimizer.optimizeWeekPlan(allRecipes, defaultModes)
            weekPlanDao.upsertAll(plans)
        }
    }

    suspend fun toggleDayMode(dayIndex: Int, newMode: MealMode) {
        val weekNow = weekPlanDao.getWeekPlanOnce()
        val current = weekNow.firstOrNull { it.dayIndex == dayIndex }
        val recipes = recipeDao.getAllRecipesOnce().map { it.toDomain() }
        val byId = recipes.associateBy { it.id }
        val currentRecipe = current?.recipeId?.let { byId[it] }

        val updatedRecipeId = if (currentRecipe != null && currentRecipe.isQuick == (newMode == MealMode.QUICK)) {
            currentRecipe.id
        } else {
            val others = weekNow.filter { it.dayIndex != dayIndex }.mapNotNull { it.recipeId?.let { id -> byId[id] } }
            OverlapOptimizer.pickSmartDayCandidate(recipes, newMode, current?.recipeId, others)?.id ?: current?.recipeId
        }
        weekPlanDao.upsertDayPlan(
            WeekPlanEntity(dayIndex = dayIndex, mode = newMode.name, recipeId = updatedRecipeId)
        )
    }

    suspend fun assignRecipeToDay(dayIndex: Int, recipe: RecipeModel) {
        val mode = if (recipe.isQuick) MealMode.QUICK else MealMode.ELABORATE
        weekPlanDao.upsertDayPlan(
            WeekPlanEntity(dayIndex = dayIndex, mode = mode.name, recipeId = recipe.id)
        )
    }

    suspend fun spinFullWeek() {
        val allRecipes = recipeDao.getAllRecipesOnce().map { it.toDomain() }
        if (allRecipes.isEmpty()) return

        val existing = weekPlanDao.getWeekPlanOnce().associateBy { it.dayIndex }
        val modes = DayOfWeekNl.entries.associate { day ->
            day.index to MealMode.fromString(existing[day.index]?.mode ?: MealMode.QUICK.name)
        }
        val optimizedPlans = OverlapOptimizer.optimizeWeekPlan(allRecipes, modes)
        weekPlanDao.upsertAll(optimizedPlans)
    }

    suspend fun spinSingleDay(dayIndex: Int): RecipeModel? {
        val allRecipes = recipeDao.getAllRecipesOnce().map { it.toDomain() }
        if (allRecipes.isEmpty()) return null
        val byId = allRecipes.associateBy { it.id }
        val weekNow = weekPlanDao.getWeekPlanOnce()
        val current = weekNow.firstOrNull { it.dayIndex == dayIndex }
        val mode = MealMode.fromString(current?.mode ?: MealMode.QUICK.name)
        val others = weekNow.filter { it.dayIndex != dayIndex }.mapNotNull { it.recipeId?.let { id -> byId[id] } }

        val chosen = OverlapOptimizer.pickSmartDayCandidate(
            allRecipes = allRecipes,
            mode = mode,
            excludeId = current?.recipeId,
            otherRecipesInWeek = others
        ) ?: return null

        weekPlanDao.upsertDayPlan(
            WeekPlanEntity(dayIndex = dayIndex, mode = mode.name, recipeId = chosen.id)
        )
        return chosen
    }

    suspend fun addRecipe(
        title: String,
        prepMinutes: Int,
        baseServings: Double,
        sourceUrl: String,
        notes: String,
        instructions: String,
        ingredients: List<IngredientItem>
    ): Long {
        return recipeDao.insertRecipeWithIngredients(
            recipe = RecipeEntity(
                title = title.trim(),
                prepMinutes = prepMinutes.coerceIn(5, 240),
                baseServings = baseServings.coerceIn(1.0, 12.0),
                sourceUrl = sourceUrl.trim(),
                notes = notes.trim(),
                instructions = instructions.trim()
            ),
            ingredients = ingredients
        )
    }

    suspend fun deleteRecipe(recipeId: Long) {
        weekPlanDao.clearRecipeFromPlan(recipeId)
        recipeDao.deleteRecipeById(recipeId)
    }

    suspend fun toggleGroceryChecked(item: GroceryItemUi) {
        if (item.isCustom && item.customId != null) {
            groceryDao.setCustomChecked(item.customId, !item.isChecked)
        } else {
            groceryDao.setChecked(CheckedGroceryEntity(item.key, !item.isChecked))
        }
    }

    suspend fun addCustomGrocery(name: String, quantity: String, category: AisleCategory) {
        if (name.isBlank()) return
        groceryDao.insertCustomItem(
            CustomGroceryEntity(
                name = name.trim(),
                quantityText = quantity.trim(),
                category = category.name,
                isChecked = false
            )
        )
    }

    suspend fun deleteCustomGrocery(id: Long) {
        groceryDao.deleteCustomItem(id)
    }

    suspend fun clearCheckedGroceries() {
        groceryDao.clearAllChecked()
        groceryDao.deleteCheckedCustomItems()
    }

    suspend fun saveSportEvent(
        id: Long,
        who: String,
        sport: String,
        day: DayOfWeekNl,
        timeText: String,
        durationMinutes: Int,
        location: String,
        reminderMinutesBefore: Int
    ) {
        val entity = SportEventEntity(
            id = id,
            who = who.trim(),
            sport = sport.trim(),
            dayIndex = day.index,
            timeText = timeText.trim(),
            durationMinutes = durationMinutes.coerceIn(15, 240),
            location = location.trim(),
            reminderMinutesBefore = reminderMinutesBefore.coerceIn(0, 120),
            isCompleted = false
        )
        if (id == 0L) sportEventDao.insertSportEvent(entity) else sportEventDao.updateSportEvent(entity)
    }

    suspend fun toggleSportCompleted(id: Long, currentCompleted: Boolean) {
        sportEventDao.setCompleted(id, !currentCompleted)
    }

    suspend fun deleteSportEvent(id: Long) {
        sportEventDao.deleteById(id)
    }

    suspend fun resetWeeklySports() {
        sportEventDao.resetAllCompleted()
    }

    private fun RecipeWithIngredientsEntity.toDomain(): RecipeModel = RecipeModel(
        id = recipe.id,
        title = recipe.title,
        prepMinutes = recipe.prepMinutes,
        baseServings = recipe.baseServings,
        sourceUrl = recipe.sourceUrl,
        notes = recipe.notes,
        instructions = recipe.instructions,
        ingredients = ingredients.map {
            IngredientItem(
                id = it.id,
                name = it.name,
                amount = it.amount,
                unit = it.unit,
                category = AisleCategory.fromString(it.category)
            )
        }
    )

    private fun SportEventEntity.toDomain(): SportEventModel = SportEventModel(
        id = id,
        who = who,
        sport = sport,
        day = DayOfWeekNl.fromIndex(dayIndex),
        timeText = timeText,
        durationMinutes = durationMinutes,
        location = location,
        reminderMinutesBefore = reminderMinutesBefore,
        isCompleted = isCompleted
    )
}
