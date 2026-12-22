package com.example.data

import android.net.Uri
import java.util.Locale

data class ParsedRecipeDraft(
    val title: String,
    val prepMinutes: Int,
    val baseServings: Double,
    val sourceUrl: String,
    val instructions: String = "",
    val ingredients: List<IngredientItem>
)

object DutchRecipeParser {
    private val knownUnits = setOf(
        "g", "gr", "gram", "kg", "kilo",
        "ml", "cl", "dl", "l", "liter",
        "el", "eetlepel", "eetlepels",
        "tl", "theelepel", "theelepels",
        "stuk", "stuks", "st",
        "teen", "tenen",
        "blik", "blikken", "blikje", "blikjes",
        "pot", "potje", "zak", "zakje", "bak", "bakje",
        "bos", "bosje", "takje", "takjes",
        "snuf", "snufje", "plak", "plakken", "plakje", "plakjes",
        "hand", "handje", "handvol", "krop", "bol", "pak", "pakje", "fles", "snede", "sneden"
    )

    private val prepTimeRegex = Regex("""(\d{1,3})\s*(?:minuten|min\.?|m\b)""", RegexOption.IGNORE_CASE)
    private val hourTimeRegex = Regex("""(\d{1,2})\s*(?:uur|u\b)""", RegexOption.IGNORE_CASE)
    private val servingsRegex = Regex("""(\d+(?:[.,]\d+)?)\s*(?:personen|pers\.?|porties|portie)""", RegexOption.IGNORE_CASE)
    private val amountLineRegex = Regex(
        """^\s*[-•*☐✓]?\s*(\d+(?:[.,]\d+)?|\d+/\d+|½|¼|¾)\s*([a-zA-Zéëïöü]+)?\s+(.+)$"""
    )

    fun parse(rawInput: String): ParsedRecipeDraft {
        val cleanedLines = rawInput
            .replace("\r\n", "\n")
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotBlank() }

        if (cleanedLines.isEmpty()) {
            return ParsedRecipeDraft(
                title = "Nieuw gezinsrecept",
                prepMinutes = 25,
                baseServings = 4.0,
                sourceUrl = "",
                instructions = "",
                ingredients = emptyList()
            )
        }

        val urlLine = cleanedLines.firstOrNull { isUrl(it) } ?: ""
        val nonUrlLines = cleanedLines.filterNot { isUrl(it) }

        val fullText = cleanedLines.joinToString("\n")
        val prepMinutes = extractPrepMinutes(fullText)
        val baseServings = extractServings(fullText)

        var title = ""
        val ingredients = mutableListOf<IngredientItem>()
        val instructionLines = mutableListOf<String>()
        var inInstructionsSection = false

        for (line in nonUrlLines) {
            val lower = line.lowercase(Locale("nl", "NL"))
            if (lower.startsWith("bereiding") || lower.startsWith("werkwijze") || lower.startsWith("instructies")) {
                inInstructionsSection = true
                continue
            }
            if (isMetadataHeader(lower)) continue

            if (inInstructionsSection || lower.matches(Regex("""^\d+[.)]\s+.*"""))) {
                instructionLines.add(line)
                continue
            }

            val parsedIngredient = tryParseIngredientLine(line)
            if (parsedIngredient != null) {
                ingredients.add(parsedIngredient)
            } else if (title.isBlank()) {
                title = line
                    .removePrefix("#")
                    .trim()
                    .trimEnd(':')
                    .replaceFirstChar { it.titlecase(Locale("nl", "NL")) }
            } else if (line.length in 2..65 && !lower.startsWith("stap")) {
                val cleanedName = line.removePrefix("-").removePrefix("•").removePrefix("*").trim()
                if (cleanedName.isNotBlank()) {
                    ingredients.add(
                        IngredientItem(
                            name = cleanedName.replaceFirstChar { it.titlecase(Locale("nl", "NL")) },
                            amount = 1.0,
                            unit = "stuk",
                            category = categorizeIngredient(cleanedName)
                        )
                    )
                }
            } else if (line.length > 65) {
                instructionLines.add(line)
            }
        }

        if (title.isBlank() && urlLine.isNotBlank()) {
            title = titleFromUrl(urlLine)
        }
        if (title.isBlank()) {
            title = "Nieuw gezinsrecept"
        }

        return ParsedRecipeDraft(
            title = title,
            prepMinutes = prepMinutes,
            baseServings = baseServings,
            sourceUrl = urlLine,
            instructions = instructionLines.joinToString("\n"),
            ingredients = ingredients
        )
    }

    private fun isUrl(line: String): Boolean {
        val lower = line.lowercase(Locale.ROOT)
        return lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("www.")
    }

    private fun titleFromUrl(url: String): String {
        return try {
            val uri = Uri.parse(if (url.startsWith("www.")) "https://$url" else url)
            val segments = uri.pathSegments.filter { it.isNotBlank() }
            val best = segments.lastOrNull { seg ->
                seg.contains("-") && seg.length > 5 && !seg.all { it.isDigit() }
            } ?: segments.lastOrNull() ?: "Geïmporteerd recept"
            best
                .replace(Regex("""\.(html?|php)$"""), "")
                .replace(Regex("""^[rR]-?[a-zA-Z0-9]{4,}-"""), "")
                .replace('-', ' ')
                .replace('_', ' ')
                .trim()
                .replaceFirstChar { it.titlecase(Locale("nl", "NL")) }
        } catch (_: Exception) {
            "Geïmporteerd recept"
        }
    }

    private fun extractPrepMinutes(text: String): Int {
        prepTimeRegex.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let {
            return it.coerceIn(5, 240)
        }
        hourTimeRegex.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let {
            return (it * 60).coerceIn(15, 240)
        }
        return 25
    }

    private fun extractServings(text: String): Double {
        servingsRegex.find(text)?.groupValues?.getOrNull(1)?.let { raw ->
            val parsed = raw.replace(',', '.').toDoubleOrNull()
            if (parsed != null && parsed in 1.0..12.0) return parsed
        }
        return 4.0
    }

    private fun isMetadataHeader(lower: String): Boolean {
        return lower == "ingrediënten" ||
            lower == "ingredienten" ||
            lower == "ingrediënten:" ||
            lower == "ingredienten:" ||
            lower == "bereiding" ||
            lower == "bereidingswijze" ||
            lower == "bereiding:" ||
            lower.startsWith("bereidingstijd") ||
            lower.startsWith("tijd:") ||
            lower.startsWith("aantal personen") ||
            lower.startsWith("porties:")
    }

    fun tryParseIngredientLine(rawLine: String): IngredientItem? {
        val match = amountLineRegex.find(rawLine) ?: return null
        val amountToken = match.groupValues[1]
        val secondWord = match.groupValues[2].trim()
        val remainder = match.groupValues[3].trim()

        val amount = parseFractionOrDouble(amountToken) ?: return null
        val secondLower = secondWord.lowercase(Locale("nl", "NL"))

        val (unit, name) = if (secondWord.isNotBlank() && secondLower in knownUnits) {
            normalizeUnit(secondLower) to remainder
        } else {
            "stuks" to listOf(secondWord, remainder).filter { it.isNotBlank() }.joinToString(" ")
        }

        val cleanName = name
            .trim()
            .trimEnd('.', ',', ';')
            .replaceFirstChar { it.titlecase(Locale("nl", "NL")) }
        if (cleanName.isBlank()) return null

        return IngredientItem(
            name = cleanName,
            amount = amount,
            unit = if (unit == "stuks" && amount == 1.0) "stuk" else unit,
            category = categorizeIngredient(cleanName)
        )
    }

    private fun parseFractionOrDouble(token: String): Double? {
        return when (token) {
            "½" -> 0.5
            "¼" -> 0.25
            "¾" -> 0.75
            else -> {
                if (token.contains("/")) {
                    val parts = token.split("/")
                    val num = parts.getOrNull(0)?.toDoubleOrNull()
                    val den = parts.getOrNull(1)?.toDoubleOrNull()
                    if (num != null && den != null && den != 0.0) num / den else null
                } else {
                    token.replace(',', '.').toDoubleOrNull()
                }
            }
        }
    }

    private fun normalizeUnit(raw: String): String = when (raw) {
        "gr", "gram" -> "g"
        "kilo" -> "kg"
        "liter" -> "l"
        "eetlepel", "eetlepels" -> "el"
        "theelepel", "theelepels" -> "tl"
        "st" -> "stuks"
        else -> raw
    }

    fun categorizeIngredient(name: String): AisleCategory {
        val n = name.lowercase(Locale("nl", "NL"))
        return when {
            listOf("diepvries", "ijs ", "ijsje", "frambozen", "bosbessen", "doperwten", "spinazie a la").any { n.contains(it) } ->
                AisleCategory.FROZEN
            listOf(
                "tomaat", "tomaten", "paprika", "ui", "uien", "knoflook", "wortel", "broccoli",
                "bloemkool", "courgette", "aubergine", "avocado", "komkommer", "sla", "spinazie",
                "champignon", "aardappel", "krieltje", "prei", "appel", "banaan", "citroen",
                "limoen", "basilicum", "peterselie", "bieslook", "gember", "boontjes", "sperziebon",
                "witlof", "andijvie", "boerenkool", "rucola", "radijs", "selderij", "groente"
            ).any { n.contains(it) } -> AisleCategory.PRODUCE
            listOf(
                "kip", "gehakt", "vlees", "bacon", "spek", "worst", "ham", "biefstuk",
                "zalm", "vis", "tonijn", "garnaal", "garnalen", "kabeljauw", "makreel",
                "tofu", "tempeh", "vega", "falafel", "burger", "balletje", "shoarma"
            ).any { n.contains(it) } -> AisleCategory.PROTEIN
            listOf(
                "melk", "kaas", "parmezaan", "mozzarella", "yoghurt", "kwark", "boter",
                "room", "crème fraîche", "creme fraiche", "ei", "eieren", "zuivel", "feta", "ricotta", "hummus"
            ).any { n.contains(it) } -> AisleCategory.DAIRY
            listOf(
                "brood", "wrap", "wraps", "tortilla", "pita", "baguette", "stokbrood",
                "bolletje", "croissant", "paneermeel", "focaccia", "naan", "cracker", "beschuit"
            ).any { n.contains(it) } -> AisleCategory.BAKERY
            else -> AisleCategory.PANTRY
        }
    }
}
