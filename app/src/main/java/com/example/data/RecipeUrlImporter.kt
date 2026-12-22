package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

sealed class UrlImportResult {
    data class Success(val draft: ParsedRecipeDraft) : UrlImportResult()
    data class Error(val message: String) : UrlImportResult()
}

object RecipeUrlImporter {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val ldJsonRegex = Regex(
        """<script[^>]*type\s*=\s*["']application/ld\+json["'][^>]*>(.*?)</script>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    suspend fun importFromUrl(rawUrl: String): UrlImportResult = withContext(Dispatchers.IO) {
        val normalizedUrl = normalizeUrl(rawUrl)
            ?: return@withContext UrlImportResult.Error("Vul een geldige website-link in (bijv. https://...)")

        val html = fetchViaAllOrigins(normalizedUrl)
            ?: fetchDirectly(normalizedUrl)
            ?: return@withContext UrlImportResult.Error(
                "Kon de pagina niet ophalen. Plak de recepttekst hieronder als fallback."
            )

        val recipeJson = extractRecipeJsonLd(html)
        if (recipeJson != null) {
            val draft = mapJsonLdToDraft(recipeJson, normalizedUrl)
            return@withContext UrlImportResult.Success(draft)
        }

        // Fallback: gebruik titel uit URL-slug indien geen JSON-LD aanwezig
        val fallbackDraft = DutchRecipeParser.parse(normalizedUrl)
        if (fallbackDraft.ingredients.isEmpty()) {
            UrlImportResult.Error(
                "Geen Schema.org receptdata gevonden op deze pagina. Plak de ingrediënten hieronder."
            )
        } else {
            UrlImportResult.Success(fallbackDraft)
        }
    }

    private fun normalizeUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        val withScheme = when {
            trimmed.startsWith("http://", ignoreCase = true) -> trimmed
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.contains(".") -> "https://$trimmed"
            else -> return null
        }
        return withScheme
    }

    private fun fetchViaAllOrigins(url: String): String? {
        return try {
            val encoded = URLEncoder.encode(url, "UTF-8")
            val proxyUrl = "https://api.allorigins.win/get?url=$encoded"
            val req = Request.Builder()
                .url(proxyUrl)
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return null
                val body = res.body?.string() ?: return null
                val obj = JSONObject(body)
                obj.optString("contents").takeIf { it.isNotBlank() }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchDirectly(url: String): String? {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0 Mobile Safari/537.36")
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return null
                res.body?.string()?.takeIf { it.isNotBlank() }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractRecipeJsonLd(html: String): JSONObject? {
        val matches = ldJsonRegex.findAll(html)
        for (match in matches) {
            val jsonText = match.groupValues[1].trim()
            if (jsonText.isBlank()) continue
            val parsed = parseJsonLdBlock(jsonText)
            if (parsed != null) return parsed
        }
        return null
    }

    private fun parseJsonLdBlock(rawJson: String): JSONObject? {
        return try {
            val trimmed = rawJson.trim()
            when {
                trimmed.startsWith("[") -> findRecipeInArray(JSONArray(trimmed))
                trimmed.startsWith("{") -> findRecipeInObject(JSONObject(trimmed))
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun findRecipeInObject(obj: JSONObject): JSONObject? {
        if (isRecipeType(obj.opt("@type"))) return obj
        obj.optJSONArray("@graph")?.let { graph ->
            findRecipeInArray(graph)?.let { return it }
        }
        obj.optJSONObject("mainEntity")?.let { entity ->
            findRecipeInObject(entity)?.let { return it }
        }
        return null
    }

    private fun findRecipeInArray(arr: JSONArray): JSONObject? {
        for (i in 0 until arr.length()) {
            val item = arr.opt(i)
            when (item) {
                is JSONObject -> findRecipeInObject(item)?.let { return it }
                is JSONArray -> findRecipeInArray(item)?.let { return it }
            }
        }
        return null
    }

    private fun isRecipeType(typeValue: Any?): Boolean {
        return when (typeValue) {
            is String -> typeValue.equals("Recipe", ignoreCase = true) ||
                typeValue.endsWith("/Recipe", ignoreCase = true)
            is JSONArray -> (0 until typeValue.length()).any { idx ->
                val s = typeValue.optString(idx)
                s.equals("Recipe", ignoreCase = true) || s.endsWith("/Recipe", ignoreCase = true)
            }
            else -> false
        }
    }

    private fun mapJsonLdToDraft(json: JSONObject, sourceUrl: String): ParsedRecipeDraft {
        val title = decodeHtmlEntities(json.optString("name")).ifBlank { "Geïmporteerd recept" }
        val prepMinutes = extractMinutes(json)
        val baseServings = extractServings(json.opt("recipeYield"))
        val ingredients = parseIngredientArray(json.optJSONArray("recipeIngredient"))
        val instructions = parseInstructions(json.opt("recipeInstructions"))

        return ParsedRecipeDraft(
            title = title,
            prepMinutes = prepMinutes,
            baseServings = baseServings,
            sourceUrl = sourceUrl,
            instructions = instructions,
            ingredients = ingredients
        )
    }

    private fun extractMinutes(json: JSONObject): Int {
        parseIsoDurationMinutes(json.optString("totalTime"))?.let { return it }
        val prep = parseIsoDurationMinutes(json.optString("prepTime")) ?: 0
        val cook = parseIsoDurationMinutes(json.optString("cookTime")) ?: 0
        val sum = prep + cook
        return if (sum > 0) sum.coerceIn(5, 240) else 25
    }

    private fun parseIsoDurationMinutes(raw: String): Int? {
        if (raw.isBlank()) return null
        val match = Regex("""P(?:(\d+)D)?T?(?:(\d+)H)?(?:(\d+)M)?""", RegexOption.IGNORE_CASE).find(raw)
            ?: return null
        val days = match.groupValues[1].toIntOrNull() ?: 0
        val hours = match.groupValues[2].toIntOrNull() ?: 0
        val mins = match.groupValues[3].toIntOrNull() ?: 0
        val total = days * 1440 + hours * 60 + mins
        return if (total > 0) total else null
    }

    private fun extractServings(raw: Any?): Double {
        val text = when (raw) {
            is Number -> return raw.toDouble().coerceIn(1.0, 12.0)
            is String -> raw
            is JSONArray -> (0 until raw.length()).joinToString(" ") { raw.optString(it) }
            else -> ""
        }
        val num = Regex("""(\d+(?:[.,]\d+)?)""").find(text)?.groupValues?.getOrNull(1)
            ?.replace(',', '.')?.toDoubleOrNull()
        return num?.coerceIn(1.0, 12.0) ?: 4.0
    }

    private fun parseIngredientArray(arr: JSONArray?): List<IngredientItem> {
        if (arr == null) return emptyList()
        val result = mutableListOf<IngredientItem>()
        for (i in 0 until arr.length()) {
            val line = decodeHtmlEntities(arr.optString(i)).trim()
            if (line.isBlank()) continue
            val parsed = DutchRecipeParser.tryParseIngredientLine(line)
            if (parsed != null) {
                result.add(parsed)
            } else {
                result.add(
                    IngredientItem(
                        name = line.replaceFirstChar { it.titlecase(Locale("nl", "NL")) },
                        amount = 1.0,
                        unit = "stuk",
                        category = DutchRecipeParser.categorizeIngredient(line)
                    )
                )
            }
        }
        return result
    }

    private fun parseInstructions(raw: Any?): String {
        val steps = mutableListOf<String>()
        fun collect(node: Any?) {
            when (node) {
                is String -> {
                    val clean = decodeHtmlEntities(node).trim()
                    if (clean.isNotBlank()) steps.add(clean)
                }
                is JSONObject -> {
                    val text = decodeHtmlEntities(node.optString("text")).trim()
                    val name = decodeHtmlEntities(node.optString("name")).trim()
                    if (text.isNotBlank()) {
                        steps.add(text)
                    } else if (node.has("itemListElement")) {
                        if (name.isNotBlank()) steps.add(name)
                        collect(node.opt("itemListElement"))
                    }
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) collect(node.opt(i))
                }
            }
        }
        collect(raw)
        return steps.mapIndexed { idx, step ->
            if (step.matches(Regex("""^\d+[.)]\s.*"""))) step else "${idx + 1}. $step"
        }.joinToString("\n")
    }

    private fun decodeHtmlEntities(input: String): String {
        return input
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace(Regex("""<[^>]+>"""), "")
            .trim()
    }
}
