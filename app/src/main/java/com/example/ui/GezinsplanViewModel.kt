package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AisleCategory
import com.example.data.DayOfWeekNl
import com.example.data.DayPlanModel
import com.example.data.FamilyPortionTarget
import com.example.data.GezinsplanRepository
import com.example.data.GroceryAggregator
import com.example.data.GroceryItemUi
import com.example.data.ImageImportResult
import com.example.data.IngredientItem
import com.example.data.MealMode
import com.example.data.OverlapOptimizer
import com.example.data.RecipeImageExtractor
import com.example.data.RecipeModel
import com.example.data.RecipeUrlImporter
import com.example.data.SportEventModel
import com.example.data.UrlImportResult
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GezinsplanUiState(
    val isLoading: Boolean = true,
    val portionTarget: FamilyPortionTarget = FamilyPortionTarget.FAMILY_3_5,
    val weekPlan: List<DayPlanModel> = emptyList(),
    val sharedFreshByDay: Map<Int, List<String>> = emptyMap(),
    val recipes: List<RecipeModel> = emptyList(),
    val groceries: List<GroceryItemUi> = emptyList(),
    val sportEvents: List<SportEventModel> = emptyList(),
    val spinningDayIndex: Int? = null,
    val isSpinningAll: Boolean = false
) {
    val totalGroceryCount: Int get() = groceries.size
    val checkedGroceryCount: Int get() = groceries.count { it.isChecked }
    val completedSportsCount: Int get() = sportEvents.count { it.isCompleted }
    val quickDayCount: Int get() = weekPlan.count { it.mode == MealMode.QUICK }
    val sharedDaysCount: Int get() = sharedFreshByDay.values.count { it.isNotEmpty() }
}

class GezinsplanViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = GezinsplanRepository(application)

    private val _spinningDayIndex = MutableStateFlow<Int?>(null)
    private val _isSpinningAll = MutableStateFlow(false)
    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    val uiState: StateFlow<GezinsplanUiState> = combine(
        repository.recipes,
        repository.weekPlanEntities,
        repository.checkedGroceries,
        repository.customGroceries,
        repository.sportEvents,
        repository.portionTarget,
        _spinningDayIndex,
        _isSpinningAll
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val recipes = values[0] as List<RecipeModel>
        @Suppress("UNCHECKED_CAST")
        val weekEntities = values[1] as List<com.example.data.WeekPlanEntity>
        @Suppress("UNCHECKED_CAST")
        val checkedKeys = values[2] as Set<String>
        @Suppress("UNCHECKED_CAST")
        val customItems = values[3] as List<com.example.data.CustomGroceryEntity>
        @Suppress("UNCHECKED_CAST")
        val sports = values[4] as List<SportEventModel>
        val portionTarget = values[5] as FamilyPortionTarget
        val spinningDay = values[6] as Int?
        val spinningAll = values[7] as Boolean

        val recipesById = recipes.associateBy { it.id }
        val entitiesByDay = weekEntities.associateBy { it.dayIndex }

        val weekPlan = DayOfWeekNl.entries.map { day ->
            val entity = entitiesByDay[day.index]
            DayPlanModel(
                day = day,
                mode = MealMode.fromString(entity?.mode ?: MealMode.QUICK.name),
                recipe = entity?.recipeId?.let { recipesById[it] }
            )
        }

        val sharedFreshByDay = OverlapOptimizer.computeSharedFreshByDay(weekPlan)

        val groceries = GroceryAggregator.buildGroceryList(
            weekPlan = weekPlan,
            targetPortions = portionTarget,
            checkedKeys = checkedKeys,
            customItems = customItems
        )

        GezinsplanUiState(
            isLoading = false,
            portionTarget = portionTarget,
            weekPlan = weekPlan,
            sharedFreshByDay = sharedFreshByDay,
            recipes = recipes,
            groceries = groceries,
            sportEvents = sports,
            spinningDayIndex = spinningDay,
            isSpinningAll = spinningAll
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = GezinsplanUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    fun setPortionTarget(target: FamilyPortionTarget) {
        repository.setPortionTarget(target)
        _snackbarMessages.tryEmit("Hoeveelheden omgerekend naar ${target.label}")
    }

    fun toggleDayMode(day: DayOfWeekNl, newMode: MealMode) {
        viewModelScope.launch {
            repository.toggleDayMode(day.index, newMode)
        }
    }

    fun assignRecipeToDay(day: DayOfWeekNl, recipe: RecipeModel) {
        viewModelScope.launch {
            repository.assignRecipeToDay(day.index, recipe)
            _snackbarMessages.tryEmit("${recipe.title} gepland op ${day.fullName.lowercase()}")
        }
    }

    fun spinFullWeek() {
        viewModelScope.launch {
            _isSpinningAll.value = true
            kotlinx.coroutines.delay(380)
            repository.spinFullWeek()
            _isSpinningAll.value = false
            _snackbarMessages.tryEmit("Slim weekmenu opgesteld met gedeelde verse ingrediënten!")
        }
    }

    fun spinSingleDay(day: DayOfWeekNl) {
        viewModelScope.launch {
            _spinningDayIndex.value = day.index
            kotlinx.coroutines.delay(260)
            val chosen = repository.spinSingleDay(day.index)
            _spinningDayIndex.value = null
            if (chosen != null) {
                _snackbarMessages.tryEmit("${day.fullName}: ${chosen.title}")
            }
        }
    }

    suspend fun importRecipeFromUrl(url: String): UrlImportResult {
        return RecipeUrlImporter.importFromUrl(url)
    }

    suspend fun importRecipeFromImage(uri: Uri): ImageImportResult {
        return RecipeImageExtractor.extractFromUri(getApplication(), uri)
    }

    fun addRecipe(
        title: String,
        prepMinutes: Int,
        baseServings: Double,
        sourceUrl: String,
        notes: String,
        instructions: String,
        ingredients: List<IngredientItem>
    ) {
        viewModelScope.launch {
            repository.addRecipe(title, prepMinutes, baseServings, sourceUrl, notes, instructions, ingredients)
            _snackbarMessages.tryEmit("Recept opgeslagen in je lijst")
        }
    }

    fun deleteRecipe(recipe: RecipeModel) {
        viewModelScope.launch {
            repository.deleteRecipe(recipe.id)
            _snackbarMessages.tryEmit("${recipe.title} verwijderd")
        }
    }

    fun toggleGrocery(item: GroceryItemUi) {
        viewModelScope.launch {
            repository.toggleGroceryChecked(item)
        }
    }

    fun addCustomGrocery(name: String, quantity: String, category: AisleCategory) {
        viewModelScope.launch {
            repository.addCustomGrocery(name, quantity, category)
            _snackbarMessages.tryEmit("$name toegevoegd aan ${category.label}")
        }
    }

    fun deleteCustomGrocery(id: Long) {
        viewModelScope.launch {
            repository.deleteCustomGrocery(id)
        }
    }

    fun clearCheckedGroceries() {
        viewModelScope.launch {
            repository.clearCheckedGroceries()
            _snackbarMessages.tryEmit("Alle vinkjes gewist")
        }
    }

    fun saveSportEvent(
        id: Long = 0L,
        who: String,
        sport: String,
        day: DayOfWeekNl,
        timeText: String,
        durationMinutes: Int,
        location: String,
        reminderMinutesBefore: Int
    ) {
        viewModelScope.launch {
            repository.saveSportEvent(
                id = id,
                who = who,
                sport = sport,
                day = day,
                timeText = timeText,
                durationMinutes = durationMinutes,
                location = location,
                reminderMinutesBefore = reminderMinutesBefore
            )
            _snackbarMessages.tryEmit(
                if (id == 0L) "Sportmoment opgeslagen" else "Sportmoment bijgewerkt"
            )
        }
    }

    fun toggleSportCompleted(event: SportEventModel) {
        viewModelScope.launch {
            repository.toggleSportCompleted(event.id, event.isCompleted)
        }
    }

    fun deleteSportEvent(event: SportEventModel) {
        viewModelScope.launch {
            repository.deleteSportEvent(event.id)
            _snackbarMessages.tryEmit("${event.sport} verwijderd")
        }
    }

    fun resetWeeklySports() {
        viewModelScope.launch {
            repository.resetWeeklySports()
            _snackbarMessages.tryEmit("Alle sportvinkjes gereset voor de nieuwe week")
        }
    }

    fun showMessage(msg: String) {
        _snackbarMessages.tryEmit(msg)
    }
}
