package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import kotlin.math.max

sealed class ImageImportResult {
    data class Success(
        val draft: ParsedRecipeDraft,
        val notes: String,
        val stepCount: Int
    ) : ImageImportResult()

    data class Error(val message: String) : ImageImportResult()
}

/**
 * Extracts structured Dutch recipe data from a screenshot or photo via Firebase AI Logic.
 */
object RecipeImageExtractor {
    private const val TAG = "RecipeImageExtractor"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L
    private const val MAX_IMAGE_EDGE_PX = 1600
    private const val MAX_JPEG_BYTES = 4 * 1024 * 1024 // well under the 20MB inline limit

    private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
        "unavailable",
        "overloaded",
        "high demand",
        "resource exhausted",
        "resource_exhausted",
        "quota",
        "rate limit",
        "too many requests",
        "deadline exceeded"
    )

    private val recipeExtractionSchema: Schema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Nederlandse titel van het recept"),
            "prepMinutes" to Schema.integer(description = "Totale bereidingstijd in minuten, of 25 als onbekend"),
            "servings" to Schema.double(description = "Aantal personen/porties, bijv. 4.0"),
            "notes" to Schema.string(description = "Korte Nederlandse tip of omschrijving, of lege string"),
            "ingredients" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Ingrediëntnaam zonder hoeveelheid, bijv. Kipfilet"),
                        "amount" to Schema.double(description = "Numerieke hoeveelheid (bijv. 400, 0.5, 2)"),
                        "unit" to Schema.string(description = "Nederlandse eenheid zoals g, kg, ml, l, el, tl, stuk, stuks, teen, blik, zakje"),
                        "category" to Schema.enumeration(
                            values = listOf("PRODUCE", "DAIRY", "PROTEIN", "PANTRY", "BAKERY", "FROZEN"),
                            description = "Supermarktafdeling: PRODUCE=Groente&Fruit, DAIRY=Zuivel&Eieren, PROTEIN=Vlees/Vis/Vega, PANTRY=Houdbaar/Kruiden, BAKERY=Bakkerij/Wraps, FROZEN=Diepvries"
                        )
                    )
                ),
                description = "Alle zichtbare ingrediënten uit het recept"
            ),
            "steps" to Schema.array(
                items = Schema.string(description = "Een korte, duidelijke bereidingsstap in het Nederlands"),
                description = "Bereidingswijze op volgorde"
            )
        ),
        optionalProperties = listOf("notes")
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = recipeExtractionSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400; LOW minimizes latency safely.
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun decodePreviewBitmap(context: Context, uri: Uri): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching { decodeScaledRotatedBitmap(context, uri, maxEdge = 1024) }.getOrNull()
        }

    suspend fun extractFromUri(context: Context, uri: Uri): ImageImportResult {
        val bitmap = withContext(Dispatchers.IO) {
            try {
                decodeScaledRotatedBitmap(context, uri, maxEdge = MAX_IMAGE_EDGE_PX)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decode recipe image", e)
                null
            }
        } ?: return ImageImportResult.Error(
            "Kon de afbeelding niet openen. Probeer een andere screenshot of foto."
        )

        val promptBitmap = withContext(Dispatchers.IO) {
            compressWithinLimit(bitmap)
        }

        val instruction = """
            Lees dit screenshot of deze foto van een recept zo nauwkeurig mogelijk uit en geef alles in het Nederlands terug.
            - Negeer app-knoppen, telefoontijd, advertenties, cookiebanners en navigatiemenu's.
            - Haal de echte recepttitel, bereidingstijd in minuten, aantal porties, alle ingrediënten met hoeveelheid en eenheid, en de volledige bereidingswijze op volgorde eruit.
            - Zet breuken zoals ½ om naar 0.5, ¼ naar 0.25 en ¾ naar 0.75.
            - Als een ingrediënt geen hoeveelheid heeft (bijv. "peper en zout"), gebruik amount=1 en unit="snuf".
            - Deel elk ingrediënt in bij de juiste Nederlandse supermarktafdeling:
              PRODUCE (groente, fruit, verse kruiden),
              DAIRY (melk, kaas, eieren, yoghurt, boter, room),
              PROTEIN (kip, vlees, vis, gehakt, tofu, vega),
              PANTRY (pasta, rijst, blik, sauzen, olie, kruiden, bouillon),
              BAKERY (brood, wraps, pita, tortilla, stokbrood),
              FROZEN (diepvriesproducten).
            - Laat "notes" leeg als er geen korte tip of ondertitel zichtbaar is.
            - Nummer de bereidingsstappen zelf niet (alleen de tekst van elke stap).
        """.trimIndent()

        return try {
            val contentPayload = content {
                image(promptBitmap)
                text(instruction)
            }

            val jsonString = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(contentPayload).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return ImageImportResult.Error(
                    "Er kon geen recepttekst uit deze afbeelding worden gehaald."
                )
            }

            parseStructuredRecipeJson(jsonString)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Recipe image extraction timed out after fallback", e)
            ImageImportResult.Error(
                "Het uitlezen duurde te lang. Probeer een scherpere screenshot of probeer het opnieuw."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Recipe image extraction failed", e)
            val detail = e.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Onbekende fout bij het uitlezen."
            ImageImportResult.Error("Uitlezen mislukt: $detail")
        }
    }

    private fun parseStructuredRecipeJson(jsonString: String): ImageImportResult {
        val json = JSONObject(jsonString)
        val title = json.optString("title").trim().ifBlank { "Gescand recept" }
        val prepMinutes = json.optInt("prepMinutes", 25).coerceIn(5, 240)
        val servings = json.optDouble("servings", 4.0).let {
            if (it.isNaN() || it <= 0.0) 4.0 else it.coerceIn(1.0, 12.0)
        }
        val notes = json.optString("notes").trim()

        val ingredientsArray = json.optJSONArray("ingredients")
        val ingredients = buildList {
            if (ingredientsArray != null) {
                for (i in 0 until ingredientsArray.length()) {
                    val obj = ingredientsArray.optJSONObject(i) ?: continue
                    val name = obj.optString("name").trim()
                    if (name.isBlank()) continue
                    val amount = obj.optDouble("amount", 1.0).let {
                        if (it.isNaN() || it <= 0.0) 1.0 else it
                    }
                    val unit = obj.optString("unit").trim().ifBlank { "stuks" }
                    val rawCat = obj.optString("category").trim()
                    val category = if (rawCat.isNotBlank() && AisleCategory.entries.any { it.name == rawCat }) {
                        AisleCategory.fromString(rawCat)
                    } else {
                        DutchRecipeParser.categorizeIngredient(name)
                    }
                    add(
                        IngredientItem(
                            name = name,
                            amount = amount,
                            unit = unit,
                            category = category
                        )
                    )
                }
            }
        }

        val stepsArray = json.optJSONArray("steps")
        val steps = buildList {
            if (stepsArray != null) {
                for (i in 0 until stepsArray.length()) {
                    val step = stepsArray.optString(i).trim()
                    if (step.isNotBlank()) add(step)
                }
            }
        }

        val instructions = steps.mapIndexed { idx, step ->
            if (step.matches(Regex("^\\d+[.)]\\s+.*"))) step else "${idx + 1}. $step"
        }.joinToString("\n")

        if (ingredients.isEmpty() && instructions.isBlank() && title == "Gescand recept") {
            return ImageImportResult.Error(
                "Er staat te weinig receptinformatie op deze afbeelding. Probeer een duidelijkere foto."
            )
        }

        return ImageImportResult.Success(
            draft = ParsedRecipeDraft(
                title = title,
                prepMinutes = prepMinutes,
                baseServings = servings,
                sourceUrl = "",
                instructions = instructions,
                ingredients = ingredients
            ),
            notes = notes,
            stepCount = steps.size
        )
    }

    private fun decodeScaledRotatedBitmap(context: Context, uri: Uri, maxEdge: Int): Bitmap? {
        val resolver = context.contentResolver

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: return null

        val srcWidth = bounds.outWidth
        val srcHeight = bounds.outHeight
        if (srcWidth <= 0 || srcHeight <= 0) return null

        var sampleSize = 1
        while (max(srcWidth / sampleSize, srcHeight / sampleSize) > maxEdge) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return null

        val rotationDegrees = resolver.openInputStream(uri)?.use { stream ->
            runCatching {
                when (ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            }.getOrDefault(0f)
        } ?: 0f

        val rotated = if (rotationDegrees != 0f) {
            val matrix = Matrix().apply { postRotate(rotationDegrees) }
            val result = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            if (result != decoded) decoded.recycle()
            result
        } else {
            decoded
        }

        val longest = max(rotated.width, rotated.height)
        if (longest <= maxEdge) return rotated

        val scale = maxEdge.toFloat() / longest.toFloat()
        val targetW = (rotated.width * scale).toInt().coerceAtLeast(1)
        val targetH = (rotated.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(rotated, targetW, targetH, true)
        if (scaled != rotated) rotated.recycle()
        return scaled
    }

    private fun compressWithinLimit(bitmap: Bitmap): Bitmap {
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, baos)
        val bytes = baos.toByteArray()
        if (bytes.size <= MAX_JPEG_BYTES) {
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: bitmap
        }
        baos.reset()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 65, baos)
        val smaller = baos.toByteArray()
        return BitmapFactory.decodeByteArray(smaller, 0, smaller.size) ?: bitmap
    }
}
