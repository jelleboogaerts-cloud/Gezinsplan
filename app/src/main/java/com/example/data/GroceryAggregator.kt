package com.example.data

import java.util.Locale

object GroceryAggregator {

    private data class AggregateBucket(
        val key: String,
        val displayName: String,
        var totalAmount: Double,
        val unit: String,
        val category: AisleCategory,
        val sources: MutableSet<String>
    )

    fun buildGroceryList(
        weekPlan: List<DayPlanModel>,
        targetPortions: FamilyPortionTarget,
        checkedKeys: Set<String>,
        customItems: List<CustomGroceryEntity>
    ): List<GroceryItemUi> {
        val buckets = linkedMapOf<String, AggregateBucket>()

        for (dayPlan in weekPlan) {
            val recipe = dayPlan.recipe ?: continue
            val base = if (recipe.baseServings > 0.0) recipe.baseServings else 4.0
            val scaleFactor = targetPortions.servings / base

            for (ingredient in recipe.ingredients) {
                val (normAmount, normUnit) = normalizeForSum(ingredient.amount * scaleFactor, ingredient.unit)
                val normName = ingredient.name.trim().lowercase(Locale("nl", "NL"))
                val bucketKey = "$normName|$normUnit"

                val existing = buckets[bucketKey]
                if (existing != null) {
                    existing.totalAmount += normAmount
                    existing.sources.add(dayPlan.day.shortName)
                } else {
                    buckets[bucketKey] = AggregateBucket(
                        key = bucketKey,
                        displayName = ingredient.name.trim().replaceFirstChar { it.titlecase(Locale("nl", "NL")) },
                        totalAmount = normAmount,
                        unit = normUnit,
                        category = ingredient.category,
                        sources = mutableSetOf(dayPlan.day.shortName)
                    )
                }
            }
        }

        val plannedItems = buckets.values.map { bucket ->
            GroceryItemUi(
                key = bucket.key,
                name = bucket.displayName,
                displayQuantity = QuantityFormatter.formatScaledAmount(bucket.totalAmount, bucket.unit),
                category = bucket.category,
                isChecked = bucket.key in checkedKeys,
                isCustom = false,
                recipeSources = bucket.sources.toList()
            )
        }

        val looseItems = customItems.map { custom ->
            GroceryItemUi(
                key = "custom_${custom.id}",
                name = custom.name,
                displayQuantity = custom.quantityText.ifBlank { "1x" },
                category = AisleCategory.fromString(custom.category),
                isChecked = custom.isChecked,
                isCustom = true,
                customId = custom.id
            )
        }

        return (plannedItems + looseItems).sortedWith(
            compareBy<GroceryItemUi> { it.category.order }
                .thenBy { it.isChecked }
                .thenBy { it.name.lowercase(Locale("nl", "NL")) }
        )
    }

    private fun normalizeForSum(amount: Double, rawUnit: String): Pair<Double, String> {
        val u = rawUnit.trim().lowercase(Locale("nl", "NL"))
        return when (u) {
            "kg", "kilo" -> (amount * 1000.0) to "g"
            "gr", "gram" -> amount to "g"
            "l", "liter" -> (amount * 1000.0) to "ml"
            "dl" -> (amount * 100.0) to "ml"
            "cl" -> (amount * 10.0) to "ml"
            "stuk", "st" -> amount to "stuks"
            else -> amount to u
        }
    }
}
