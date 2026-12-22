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
        .connectTimeout(9, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val ldJsonRegex = Regex(
        """<script[^>]*type\s*=\s*["']application/ld\+json["'][^>]*>(.*?)</script>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val ogTitleRegex = Regex(
        """<meta[^>]*property\s*=\s*["']og:title["'][^>]*content\s*=\s*["']([^"']+)["']""",
        RegexOption.IGNORE_CASE
    )

    private val titleTagRegex = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

    suspend fun importFromUrl(rawUrl: String): UrlImportResult = withContext(Dispatchers.IO) {
        val normalizedUrl = normalizeUrl(rawUrl)
            ?: return@withContext UrlImportResult.Error("Vul een geldige website-link in (bijv. https://...)")

        val encoded = URLEncoder.encode(normalizedUrl, "UTF-8")
        val html = fetchDirectly(normalizedUrl)
            ?: fetchRawUrl("https://api.allorigins.win/raw?url=$encoded")
            ?: fetchRawUrl("https://api.codetabs.com/v1/proxy?quest=$encoded")
            ?: fetchRawUrl("https://corsproxy.io/?url=$encoded")
            ?: fetchViaAllOriginsJson(encoded)

        if (html == null) {
            return@withContext UrlImportResult.Error(
                "Deze website blokkeert automatisch ophalen. Kopieer de recepttekst en plak hem hieronder in het fallback-veld."
            )
        }

        val recipeJson = extractRecipeJsonLd(html)
        if (recipeJson != null) {
            val draft = mapJsonLdToDraft(recipeJson, normalizedUrl)
            return@withContext UrlImportResult.Success(draft)
        }

        val ogTitle = ogTitleRegex.find(html)?.groupValues?.getOrNull(1)
            ?: titleTagRegex.find(html)?.groupValues?.getOrNull(1)
        val cleanTitle = ogTitle?.let { decodeHtmlEntities(it) }?.takeIf { it.isNotBlank() }

        if (cleanTitle != null) {
            return@withContext UrlImportResult.Success(
                ParsedRecipeDraft(
                    title = cleanTitle.substringBefore(" | ").substringBefore(" - ").trim(),
                    prepMinutes = 25,
                    baseServings = 4.0,
                    sourceUrl = normalizedUrl,
                    instructions = "",
                    ingredients = emptyList()
                )
            )
        }

        UrlImportResult.Error(
            "Geen Schema.org receptdata gevonden op deze pagina. Kopieer en plak de ingrediënten hieronder."
        )
    }

    private fun normalizeUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        return when {
            trimmed.startsWith("http://", ignoreCase = true) -> trimmed
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.contains(".") -> "https://$trimmed"
            else -> null
        }
    }

    private fun fetchDirectly(url: String): String? {
        return try {
            val req = Request.Builder()
                .url(url)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                )
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "nl-NL,nl;q=0.9,en;q=0.7")
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return null
                val body = res.body?.string() ?: return null
                body.takeIf { isValidRecipeHtml(it) }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchRawUrl(proxyUrl: String): String? {
        return try {
            val req = Request.Builder()
                .url(proxyUrl)
                .header("Accept", "text/html,application/xhtml+xml,*/*")
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return null
                val body = res.body?.string() ?: return null
                body.takeIf { isValidRecipeHtml(it) }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchViaAllOriginsJson(encodedUrl: String): String? {
        return try {
            val req = Request.Builder()
                .url("https://api.allorigins.win/get?url=$encodedUrl")
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return null
                val body = res.body?.string() ?: return null
                val contents = JSONObject(body).optString("contents")
                contents.takeIf { isValidRecipeHtml(it) }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun isValidRecipeHtml(body: String): Boolean {
        if (body.length < 200) return false
        val lower = body.lowercase(Locale.ROOT)
        // Blokkeer typische bot/challenge-pagina's zonder receptdata
        if (!lower.contains("ld+json") && (lower.contains("just a moment") || lower.contains("cf-browser-verification"))) {
            return false
        }
        return lower.contains("<html") || lower.contains("ld+json")
    }

    private fun extractRecipeJsonLd(html: String): JSONObject? {
        for (match in ldJsonRegex.findAll(html)) {
            val sanitized = match.groupValues[1]
                .trim()
                .replace(Regex("""[\u0000-\u0008\u000B\u000C\u000E-\u001F]"""), "")
            if (sanitized.isBlank()) continue
            parseJsonLdBlock(sanitized)?.let { return it }
        }
        return null
    }

    private fun parseJsonLdBlock(rawJson: String): JSONObject? {
        return try {
            when {
                rawJson.startsWith("[") -> findRecipeInArray(JSONArray(rawJson))
                rawJson.startsWith("{") -> findRecipeInObject(JSONObject(rawJson))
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
            when (val item = arr.opt(i)) {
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
