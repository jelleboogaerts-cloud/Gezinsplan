package com.example.data

import java.util.Locale
import kotlin.random.Random

/**
 * Optimaliseert het weekmenu zacht op gedeelde verse groente & zuivel
 * (zodat minder overblijft, zonder dat de variatie verdwijnt).
 */
object OverlapOptimizer {

    private val canonicalAliases = listOf(
        "paprika" to "paprika",
        "bloemkool" to "bloemkool",
        "broccoli" to "broccoli",
        "courgette" to "courgette",
        "cherrytomaten" to "cherrytomaten",
        "cherrytomaat" to "cherrytomaten",
        "tomaat" to "tomaat",
        "wortel" to "wortel",
        "ui" to "ui",
        "knoflook" to "knoflook",
        "kookroom" to "kookroom",
        "crème fraîche" to "crème fraîche",
        "creme fraiche" to "crème fraîche",
        "geraspte kaas" to "geraspte kaas",
        "yoghurt" to "yoghurt",
        "mozzarella" to "mozzarella",
        "spinazie" to "spinazie",
        "champignon" to "champignons",
        "prei" to "prei",
        "komkommer" to "komkommer",
        "avocado" to "avocado",
        "melk" to "melk"
    )

    private fun shareableFreshKeys(recipe: RecipeModel): Set<String> {
        return recipe.ingredients
            .filter { it.category == AisleCategory.PRODUCE || it.category == AisleCategory.DAIRY }
            .mapNotNull { canonicalFreshKey(it.name) }
            .toSet()
    }

    fun canonicalFreshKey(rawName: String): String? {
        val lower = rawName.trim().lowercase(Locale("nl", "NL"))
        // Sla generieke basisproducten over die zelden een 'overschot' zijn
        if (lower.contains("aardappel") || lower.contains("krieltje")) return null
        if (lower.contains("parmezaan") || lower.contains("roomboter")) return null

        canonicalAliases.firstOrNull { (token, _) -> lower.contains(token) }?.let {
            return it.second
        }
        // Fallback voor overige verse groente/zuivel
        return lower
            .replace(Regex("""\b(verse|vers|kleine|grote|biologische|bio|voorgesneden)\b"""), "")
            .trim()
            .takeIf { it.length in 3..22 }
    }

    /**
     * Geeft per dagindex de verse ingrediënten terug die ook op minstens
     * één andere dag van dezelfde week worden gebruikt (max 3 labels).
     */
    fun computeSharedFreshByDay(weekPlan: List<DayPlanModel>): Map<Int, List<String>> {
        val daySets = weekPlan.mapNotNull { plan ->
            plan.recipe?.let { plan.day.index to shareableFreshKeys(it) }
        }
        val globalCounts = mutableMapOf<String, Int>()
        daySets.forEach { (_, set) ->
            set.forEach { key -> globalCounts[key] = (globalCounts[key] ?: 0) + 1 }
        }

        return daySets.associate { (dayIndex, set) ->
            val shared = set
                .filter { (globalCounts[it] ?: 0) >= 2 }
                .sortedWith(compareByDescending<String> { globalCounts[it] ?: 0 }.thenBy { it })
                .take(3)
            dayIndex to shared
        }
    }

    /**
     * Stelt een gevarieerd weekmenu op waarbij gerechten subtiel verse groente & zuivel delen.
     * Niet overheersend: max 2 punten overlap-bonus + willekeurige spreiding.
     */
    fun optimizeWeekPlan(
        allRecipes: List<RecipeModel>,
        dayModes: Map<Int, MealMode>,
        random: Random = Random.Default
    ): List<WeekPlanEntity> {
        if (allRecipes.isEmpty()) return emptyList()

        val chosenRecipes = mutableListOf<RecipeModel>()
        val result = mutableListOf<WeekPlanEntity>()
        val ingredientCounts = mutableMapOf<String, Int>()

        // Kies eerst in natuurlijke volgorde Ma..Zo zodat elke dag rekening houdt met eerdere dagen
        for (day in DayOfWeekNl.entries) {
            val mode = dayModes[day.index] ?: MealMode.QUICK
            val modePool = allRecipes.filter {
                if (mode == MealMode.QUICK) it.isQuick else !it.isQuick
            }.ifEmpty { allRecipes }

            val chosen = if (chosenRecipes.isEmpty()) {
                modePool.random(random)
            } else {
                val lastId = chosenRecipes.last().id
                val usageCount = chosenRecipes.groupingBy { it.id }.eachCount()

                // Scoor elke kandidaat zachtjes:
                // + gematigde bonus voor 1-2 gedeelde verse ingrediënten
                // - straf voor te vaak hetzelfde recept of terugkeren op opeenvolgende dag
                val scored = modePool.map { candidate ->
                    val keys = shareableFreshKeys(candidate)
                    val sharedCount = keys.count { (ingredientCounts[it] ?: 0) in 1..2 }
                    val overlapBonus = when {
                        sharedCount == 0 -> 0.0
                        sharedCount == 1 -> 1.8
                        sharedCount == 2 -> 2.4
                        else -> 2.1 // licht afvlakken zodat overlap niet overheerst
                    }
                    val repeatPenalty = when {
                        candidate.id == lastId -> -5.0
                        (usageCount[candidate.id] ?: 0) >= 1 -> -3.2 * (usageCount[candidate.id] ?: 1)
                        else -> 0.0
                    }
                    val varietyJitter = random.nextDouble(0.0, 2.6)
                    candidate to (overlapBonus + repeatPenalty + varietyJitter)
                }.sortedByDescending { it.second }

                // Kies willekeurig uit de top-2 om het resultaat levendig en verrassend te houden
                val topSlice = scored.take(2.coerceAtMost(scored.size))
                if (topSlice.size == 2 && random.nextFloat() < 0.35f) topSlice[1].first else topSlice.first().first
            }

            chosenRecipes.add(chosen)
            shareableFreshKeys(chosen).forEach { key ->
                ingredientCounts[key] = (ingredientCounts[key] ?: 0) + 1
            }
            result.add(WeekPlanEntity(dayIndex = day.index, mode = mode.name, recipeId = chosen.id))
        }
        return result
    }

    /**
     * Spint één enkele dag met zachte voorkeur voor verse overlap met de rest van de week.
     */
    fun pickSmartDayCandidate(
        allRecipes: List<RecipeModel>,
        mode: MealMode,
        excludeId: Long?,
        otherRecipesInWeek: List<RecipeModel>,
        random: Random = Random.Default
    ): RecipeModel? {
        if (allRecipes.isEmpty()) return null
        val modePool = allRecipes.filter {
            if (mode == MealMode.QUICK) it.isQuick else !it.isQuick
        }.ifEmpty { allRecipes }
        val pool = modePool.filterNot { it.id == excludeId }.ifEmpty { modePool }

        val weekCounts = mutableMapOf<String, Int>()
        val usedRecipeIds = otherRecipesInWeek.groupingBy { it.id }.eachCount()
        otherRecipesInWeek.forEach { recipe ->
            shareableFreshKeys(recipe).forEach { key ->
                weekCounts[key] = (weekCounts[key] ?: 0) + 1
            }
        }

        val scored = pool.map { candidate ->
            val keys = shareableFreshKeys(candidate)
            val sharedCount = keys.count { (weekCounts[it] ?: 0) >= 1 }
            val bonus = sharedCount.coerceAtMost(2) * 1.4
            val dupPenalty = (usedRecipeIds[candidate.id] ?: 0) * -2.2
            candidate to (bonus + dupPenalty + random.nextDouble(0.0, 2.5))
        }.sortedByDescending { it.second }

        val top = scored.take(2.coerceAtMost(scored.size))
        return if (top.size == 2 && random.nextFloat() < 0.4f) top[1].first else top.first().first
    }
}
