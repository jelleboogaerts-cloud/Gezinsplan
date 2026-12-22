package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.DayOfWeekNl
import com.example.data.DutchRecipeParser
import com.example.data.FamilyPortionTarget
import com.example.data.ImageImportResult
import com.example.data.IngredientItem
import com.example.data.QuantityFormatter
import com.example.data.RecipeImageExtractor
import com.example.data.RecipeModel
import com.example.data.UrlImportResult
import com.example.ui.components.AisleBadgeDot
import com.example.ui.components.PrepTimeBadge
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddRecipeSheet(
    portionTarget: FamilyPortionTarget,
    onImportFromUrl: suspend (String) -> UrlImportResult,
    onImportFromImage: suspend (Uri) -> ImageImportResult,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        prepMinutes: Int,
        baseServings: Double,
        sourceUrl: String,
        notes: String,
        instructions: String,
        ingredients: List<IngredientItem>
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isScanningImage by remember { mutableStateOf(false) }
    var imageStatusMessage by remember { mutableStateOf<String?>(null) }
    var imageIsError by remember { mutableStateOf(false) }

    var urlInput by remember { mutableStateOf("") }
    var isFetchingUrl by remember { mutableStateOf(false) }
    var importStatusMessage by remember { mutableStateOf<String?>(null) }
    var importIsError by remember { mutableStateOf(false) }

    var rawText by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var prepMinutesText by remember { mutableStateOf("20") }
    var baseServingsText by remember { mutableStateOf("4") }
    var sourceUrl by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var instructions by remember { mutableStateOf("") }
    var parsedIngredients by remember { mutableStateOf<List<IngredientItem>>(emptyList()) }
    var hasParsed by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isScanningImage = true
                imageStatusMessage = null
                imageIsError = false
                previewBitmap = RecipeImageExtractor.decodePreviewBitmap(context, uri)
                when (val result = onImportFromImage(uri)) {
                    is ImageImportResult.Success -> {
                        val draft = result.draft
                        title = draft.title
                        prepMinutesText = draft.prepMinutes.toString()
                        baseServingsText = if (draft.baseServings % 1.0 == 0.0) {
                            draft.baseServings.toInt().toString()
                        } else draft.baseServings.toString()
                        instructions = draft.instructions
                        if (result.notes.isNotBlank()) notes = result.notes
                        parsedIngredients = draft.ingredients
                        hasParsed = true
                        val stepLabel = if (result.stepCount == 1) "1 stap" else "${result.stepCount} stappen"
                        imageStatusMessage = "Recept uitgelezen (${draft.ingredients.size} ingrediënten, $stepLabel). Controleer hieronder en sla op."
                    }
                    is ImageImportResult.Error -> {
                        imageIsError = true
                        imageStatusMessage = result.message
                    }
                }
                isScanningImage = false
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Nieuw recept",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Kies een screenshot/foto, plak een link of losse tekst.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close)
                    )
                }
            }

            // 1. Screenshot / Photo Extraction via zero-permission Android Photo Picker
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.recipe_photo_section_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Text(
                        text = stringResource(R.string.recipe_photo_section_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    previewBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = stringResource(R.string.cd_recipe_photo_preview),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                    Button(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isScanningImage && !isFetchingUrl,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pick_recipe_photo_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isScanningImage) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onSecondary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.recipe_photo_scanning))
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(
                                    if (previewBitmap == null) R.string.recipe_photo_pick_button
                                    else R.string.recipe_photo_replace_button
                                )
                            )
                        }
                    }
                    imageStatusMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (imageIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // 2. Website URL Import via CORS proxies
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Website-link importeren (URL)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("recipe_url_input"),
                        placeholder = { Text("https://www.ah.nl/allerhande/recept/...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    Button(
                        onClick = {
                            scope.launch {
                                isFetchingUrl = true
                                importStatusMessage = null
                                importIsError = false
                                when (val result = onImportFromUrl(urlInput)) {
                                    is UrlImportResult.Success -> {
                                        val draft = result.draft
                                        title = draft.title
                                        prepMinutesText = draft.prepMinutes.toString()
                                        baseServingsText = if (draft.baseServings % 1.0 == 0.0) {
                                            draft.baseServings.toInt().toString()
                                        } else draft.baseServings.toString()
                                        sourceUrl = draft.sourceUrl
                                        instructions = draft.instructions
                                        parsedIngredients = draft.ingredients
                                        hasParsed = true
                                        importStatusMessage = "Recept uitgelezen (${draft.ingredients.size} ingrediënten)."
                                    }
                                    is UrlImportResult.Error -> {
                                        importIsError = true
                                        importStatusMessage = result.message
                                    }
                                }
                                isFetchingUrl = false
                            }
                        },
                        enabled = urlInput.isNotBlank() && !isFetchingUrl,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("fetch_url_recipe_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isFetchingUrl) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Recept ophalen...")
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.CloudDownload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Haal recept op")
                        }
                    }
                    importStatusMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (importIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // 2. Fallback: paste loose text / ingredients
            OutlinedTextField(
                value = rawText,
                onValueChange = { rawText = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 104.dp, max = 180.dp)
                    .testTag("paste_recipe_input"),
                label = { Text("Fallback: plak losse tekst of ingrediënten") },
                placeholder = {
                    Text("Bijv.\nRomige courgettesoep\n20 min · 4 personen\n2 courgettes\n1 ui\n500 ml bouillon\n125 g crème fraîche")
                },
                shape = RoundedCornerShape(16.dp)
            )

            OutlinedButton(
                onClick = {
                    val draft = DutchRecipeParser.parse(rawText)
                    title = draft.title
                    prepMinutesText = draft.prepMinutes.toString()
                    baseServingsText = if (draft.baseServings % 1.0 == 0.0) {
                        draft.baseServings.toInt().toString()
                    } else {
                        draft.baseServings.toString()
                    }
                    if (draft.sourceUrl.isNotBlank()) sourceUrl = draft.sourceUrl
                    if (draft.instructions.isNotBlank()) instructions = draft.instructions
                    parsedIngredients = draft.ingredients
                    hasParsed = true
                },
                enabled = rawText.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("convert_recipe_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(imageVector = Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Zet tekst om naar receptkaart")
            }

            if (hasParsed || title.isNotBlank()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "Receptkaart controleren",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("recipe_title_input"),
                label = { Text("Titel") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = prepMinutesText,
                    onValueChange = { prepMinutesText = it.filter { ch -> ch.isDigit() } },
                    modifier = Modifier.weight(1f),
                    label = { Text("Bereidingstijd (min)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                OutlinedTextField(
                    value = baseServingsText,
                    onValueChange = { baseServingsText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                    modifier = Modifier.weight(1f),
                    label = { Text("Bronporties") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            }

            OutlinedTextField(
                value = instructions,
                onValueChange = { instructions = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 84.dp, max = 180.dp),
                label = { Text("Bereidingswijze (optioneel)") },
                placeholder = { Text("1. Snijd de groente...\n2. Kook de pasta...") },
                shape = RoundedCornerShape(14.dp)
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Notitie (optioneel)") },
                placeholder = { Text("Bijv. Extra lekker met geraspte kaas voor de kids") },
                maxLines = 2,
                shape = RoundedCornerShape(14.dp)
            )

            if (parsedIngredients.isNotEmpty()) {
                val baseServings = baseServingsText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(1.0) ?: 4.0
                val factor = portionTarget.servings / baseServings

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Ingrediënten voor ${portionTarget.label} (${parsedIngredients.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        parsedIngredients.forEachIndexed { idx, ing ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AisleBadgeDot(category = ing.category)
                                Text(
                                    text = QuantityFormatter.formatScaledAmount(ing.amount * factor, ing.unit),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.width(68.dp)
                                )
                                Text(
                                    text = ing.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        parsedIngredients = parsedIngredients.toMutableList().apply { removeAt(idx) }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Verwijder ingrediënt",
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val fallback = if (rawText.isNotBlank()) DutchRecipeParser.parse(rawText) else null
                    val finalTitle = title.ifBlank { fallback?.title ?: "Nieuw recept" }
                    val prep = prepMinutesText.toIntOrNull()?.coerceIn(5, 240) ?: 20
                    val servings = baseServingsText.replace(',', '.').toDoubleOrNull()?.coerceIn(1.0, 12.0) ?: 4.0
                    val finalIngredients = if (parsedIngredients.isNotEmpty()) {
                        parsedIngredients
                    } else {
                        fallback?.ingredients.orEmpty()
                    }
                    val finalInstructions = instructions.ifBlank { fallback?.instructions.orEmpty() }
                    onSave(finalTitle, prep, servings, sourceUrl, notes, finalInstructions, finalIngredients)
                },
                enabled = title.isNotBlank() || rawText.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_recipe_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(imageVector = Icons.Rounded.Check, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Recept opslaan",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun RecipeDetailDialog(
    recipe: RecipeModel,
    portionTarget: FamilyPortionTarget,
    onDismiss: () -> Unit,
    onAssignToDay: (DayOfWeekNl) -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val baseServings = if (recipe.baseServings > 0.0) recipe.baseServings else 4.0
    val scaleFactor = portionTarget.servings / baseServings

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        PrepTimeBadge(minutes = recipe.prepMinutes, isQuick = recipe.isQuick)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = recipe.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close)
                        )
                    }
                }

                if (recipe.notes.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = recipe.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (recipe.sourceUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            val safeUrl = if (recipe.sourceUrl.startsWith("http")) {
                                recipe.sourceUrl
                            } else {
                                "https://${recipe.sourceUrl}"
                            }
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)))
                            }
                        },
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open bronrecept")
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Ingrediënten (${portionTarget.label})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (recipe.ingredients.isEmpty()) {
                        Text(
                            text = "Geen ingrediënten opgeslagen.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                recipe.ingredients.forEachIndexed { idx, ing ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        AisleBadgeDot(category = ing.category)
                                        Text(
                                            text = ing.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = QuantityFormatter.formatScaledAmount(
                                                ing.amount * scaleFactor,
                                                ing.unit
                                            ),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (idx < recipe.ingredients.lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                    }
                                }
                            }
                        }
                    }
                }

                if (recipe.instructions.isNotBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Bereidingswijze",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                recipe.instructions.lines()
                                    .map { it.trim() }
                                    .filter { it.isNotBlank() }
                                    .forEach { step ->
                                        Text(
                                            text = step,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Inplannen op:",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DayOfWeekNl.entries.forEach { day ->
                            Surface(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onAssignToDay(day)
                                        onDismiss()
                                    },
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = day.shortName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            onDelete()
                            onDismiss()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Verwijder", color = MaterialTheme.colorScheme.error)
                    }
                    Button(onClick = onDismiss, shape = RoundedCornerShape(14.dp)) {
                        Text("Sluiten")
                    }
                }
            }
        }
    }
}

@Composable
fun RecipePickerDialog(
    day: DayOfWeekNl,
    recipes: List<RecipeModel>,
    onDismiss: () -> Unit,
    onSelect: (RecipeModel) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 32.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Kies voor ${day.fullName}",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close)
                        )
                    }
                }
                recipes.forEach { recipe ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelect(recipe) },
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = recipe.title,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "${recipe.ingredients.size} ingrediënten",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            PrepTimeBadge(minutes = recipe.prepMinutes, isQuick = recipe.isQuick)
                        }
                    }
                }
            }
        }
    }
}
