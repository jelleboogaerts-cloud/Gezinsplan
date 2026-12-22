package com.example.data

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class DayOfWeekNl(
    val index: Int,
    val fullName: String,
    val shortName: String,
    val javaDayOfWeek: Int
) {
    MONDAY(0, "Maandag", "Ma", java.util.Calendar.MONDAY),
    TUESDAY(1, "Dinsdag", "Di", java.util.Calendar.TUESDAY),
    WEDNESDAY(2, "Woensdag", "Wo", java.util.Calendar.WEDNESDAY),
    THURSDAY(3, "Donderdag", "Do", java.util.Calendar.THURSDAY),
    FRIDAY(4, "Vrijdag", "Vr", java.util.Calendar.FRIDAY),
    SATURDAY(5, "Zaterdag", "Za", java.util.Calendar.SATURDAY),
    SUNDAY(6, "Zondag", "Zo", java.util.Calendar.SUNDAY);

    companion object {
        fun fromIndex(index: Int): DayOfWeekNl =
            entries.firstOrNull { it.index == index } ?: MONDAY
    }
}

enum class MealMode(val label: String, val shortLabel: String) {
    QUICK("Snel (< 20 min)", "Snel"),
    ELABORATE("Uitgebreid koken", "Uitgebreid");

    companion object {
        fun fromString(value: String): MealMode =
            entries.firstOrNull { it.name == value } ?: QUICK
    }
}

/**
 * Volgorde = logische looproute in de Nederlandse supermarkt.
 */
enum class AisleCategory(val order: Int, val label: String, val subtitle: String) {
    PRODUCE(0, "Groente & Fruit", "Versafdeling"),
    DAIRY(1, "Koeling & Zuivel", "Melk, kaas & eieren"),
    PROTEIN(2, "Vlees, Vis & Vega", "Gekoelde eiwitten"),
    PANTRY(3, "Houdbaar & Kruiden", "Pasta, blik & olie"),
    BAKERY(4, "Bakkerij", "Brood & wraps"),
    FROZEN(5, "Diepvries", "Diepvriesvak");

    companion object {
        fun fromString(value: String): AisleCategory =
            entries.firstOrNull { it.name == value } ?: PANTRY
    }
}

enum class FamilyPortionTarget(val servings: Double, val label: String, val description: String) {
    FAMILY_3_5(3.5, "3,5 porties", "2 volwassenen + 2 kids (7 & 9)"),
    FAMILY_4(4.0, "4 porties", "Ruime gezinsportie")
}

data class IngredientItem(
    val id: Long = 0L,
    val name: String,
    val amount: Double,
    val unit: String,
    val category: AisleCategory
)

data class RecipeModel(
    val id: Long,
    val title: String,
    val prepMinutes: Int,
    val baseServings: Double,
    val sourceUrl: String,
    val notes: String,
    val instructions: String = "",
    val ingredients: List<IngredientItem>
) {
    val isQuick: Boolean get() = prepMinutes <= 20
}

data class DayPlanModel(
    val day: DayOfWeekNl,
    val mode: MealMode,
    val recipe: RecipeModel?
)

data class GroceryItemUi(
    val key: String,
    val name: String,
    val displayQuantity: String,
    val category: AisleCategory,
    val isChecked: Boolean,
    val isCustom: Boolean = false,
    val customId: Long? = null,
    val recipeSources: List<String> = emptyList()
)

data class SportEventModel(
    val id: Long,
    val who: String,
    val sport: String,
    val day: DayOfWeekNl,
    val timeText: String,
    val durationMinutes: Int,
    val location: String,
    val reminderMinutesBefore: Int,
    val isCompleted: Boolean
)

object QuantityFormatter {
    fun formatScaledAmount(amount: Double, unit: String): String {
        if (amount <= 0.0) return unit.trim()
        val normalizedUnit = unit.trim().lowercase(Locale("nl", "NL"))
        val converted = when {
            normalizedUnit == "g" && amount >= 1000.0 -> (amount / 1000.0) to "kg"
            normalizedUnit == "ml" && amount >= 1000.0 -> (amount / 1000.0) to "l"
            else -> amount to unit.trim()
        }
        val (value, displayUnit) = converted
        val numStr = formatDutchNumber(value, displayUnit)
        return if (displayUnit.isBlank()) numStr else "$numStr $displayUnit"
    }

    private fun formatDutchNumber(value: Double, unit: String): String {
        val u = unit.lowercase(Locale("nl", "NL"))
        return when (u) {
            "g", "gr", "ml" -> {
                val rounded = if (value >= 100) {
                    ((value / 5.0).roundToInt() * 5).toDouble()
                } else {
                    value.roundToInt().toDouble()
                }
                rounded.roundToInt().toString()
            }
            "kg", "l" -> {
                val r = (value * 100.0).roundToInt() / 100.0
                if (abs(r - r.roundToInt()) < 0.01) r.roundToInt().toString()
                else String.format(Locale("nl", "NL"), "%.2f", r).trimEnd('0').trimEnd(',')
            }
            else -> {
                val r = (value * 2.0).roundToInt() / 2.0
                when {
                    abs(r - r.roundToInt()) < 0.01 -> r.roundToInt().toString()
                    abs((r % 1.0) - 0.5) < 0.01 -> {
                        val whole = r.toInt()
                        if (whole == 0) "½" else "$whole½"
                    }
                    else -> String.format(Locale("nl", "NL"), "%.1f", r)
                }
            }
        }
    }
}
