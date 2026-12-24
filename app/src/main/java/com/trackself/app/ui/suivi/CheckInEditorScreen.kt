package com.trackself.app.ui.suivi

import com.trackself.app.ui.components.TrackSelfIcons
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.trackself.app.data.db.BodyCheckInEntity
import com.trackself.app.data.repository.TrackSelfRepository
import com.trackself.app.ui.components.PillFilterChip
import com.trackself.app.ui.components.ScreenTitleHeader
import com.trackself.app.ui.components.SectionLabel
import com.trackself.app.ui.components.TrackSelfCard
import com.trackself.app.ui.components.TrackSelfNumericField
import com.trackself.app.ui.components.TrackSelfNumericKeypadOverlay
import com.trackself.app.ui.components.applyNumericKeypadBackspace
import com.trackself.app.ui.components.applyNumericKeypadInput
import com.trackself.app.ui.components.applyNumericKeypadStep
import com.trackself.app.ui.theme.TrackSelfThemeTokens
import com.trackself.app.util.FormatUtils
import com.trackself.app.util.PhotoStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

private enum class PhotoSlot(val tag: String, val label: String) {
    FRONT("front", "Face"),
    SIDE("side", "Profil"),
    BACK("back", "Dos")
}

private data class MoodOption(
    val label: String,
    val storedValue: String,
    val legacyAliases: Set<String>,
    val icon: ImageVector
)

private val moodOptions = listOf(
    MoodOption("Au top", "Au top", setOf("Au top", "Au top 🔥"), TrackSelfIcons.LocalFireDepartment),
    MoodOption("Bien", "Bien", setOf("Bien", "Bien 😊"), TrackSelfIcons.SentimentSatisfiedAlt),
    MoodOption("Moyen", "Moyen", setOf("Moyen", "Moyen 😐"), TrackSelfIcons.SentimentNeutral),
    MoodOption("Fatigué", "Fatigué", setOf("Fatigué", "Fatigué 😴"), TrackSelfIcons.Bedtime),
    MoodOption("Sous pression", "Sous pression", setOf("Sous pression", "Sous pression 😮‍💨"), TrackSelfIcons.Bolt)
)

private fun normalizeMoodTag(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return "Bien"
    return moodOptions.firstOrNull { trimmed in it.legacyAliases }?.storedValue ?: trimmed
}

/** A blank field means "no weight": the grey placeholder is only a hint, never saved. */
internal fun parseCheckInWeight(input: String): Double? = input.trim().replace(",", ".").toDoubleOrNull()

/** Saving while a photo is still being copied would drop it from the check-in. */
internal fun canSaveCheckIn(isLoaded: Boolean, isSaving: Boolean, pendingPhotoCopies: Int): Boolean =
    isLoaded && !isSaving && pendingPhotoCopies <= 0

/** Pending count once a copy has settled, whether it succeeded, failed or was cancelled. */
internal fun pendingPhotoCopiesAfterSettled(pendingPhotoCopies: Int): Int =
    (pendingPhotoCopies - 1).coerceAtLeast(0)

@Composable
fun CheckInEditorScreen(
    checkInId: Long?,
    repository: TrackSelfRepository,
    onDone: () -> Unit,
    latestWeight: Double? = null
) {
    val colors = TrackSelfThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var epochDay by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var existingCheckIn by remember { mutableStateOf<BodyCheckInEntity?>(null) }
    var weight by rememberSaveable { mutableStateOf("") }
    var existingWeightValue by remember { mutableStateOf<Double?>(null) }
    var isWeightKeypadOpen by remember { mutableStateOf(false) }

    BackHandler(enabled = isWeightKeypadOpen) {
        isWeightKeypadOpen = false
    }

    var photoFront by rememberSaveable { mutableStateOf<String?>(null) }
    var photoSide by rememberSaveable { mutableStateOf<String?>(null) }
    var photoBack by rememberSaveable { mutableStateOf<String?>(null) }

    var energy by rememberSaveable { mutableIntStateOf(4) }
    var sleepQuality by rememberSaveable { mutableIntStateOf(4) }
    var recovery by rememberSaveable { mutableIntStateOf(4) }
    var stress by rememberSaveable { mutableIntStateOf(2) }
    var moodTag by rememberSaveable { mutableStateOf("Bien") }
    var feelingsNote by rememberSaveable { mutableStateOf("") }

    var activePhotoSlotName by rememberSaveable { mutableStateOf<String?>(null) }
    val activePhotoSlot: PhotoSlot? = activePhotoSlotName?.let { name ->
        PhotoSlot.entries.firstOrNull { it.name == name }
    }
    var showPhotoSourceDialog by remember { mutableStateOf(false) }
    var pendingCameraPath by rememberSaveable { mutableStateOf<String?>(null) }

    var hasHydratedFromDb by rememberSaveable(checkInId) { mutableStateOf(false) }
    var isLoaded by remember(checkInId) { mutableStateOf(checkInId == null || checkInId <= 0L) }
    var isSaving by remember { mutableStateOf(false) }
    var pendingPhotoCopies by remember { mutableIntStateOf(0) }

    LaunchedEffect(checkInId) {
        if (checkInId != null && checkInId > 0L) {
            isLoaded = false
            try {
                repository.getCheckIn(checkInId)?.let { c ->
                    existingCheckIn = c
                    existingWeightValue = c.weightKg
                    if (!hasHydratedFromDb) {
                        epochDay = c.dateEpochDay
                        // Real value, not a hint: a blank field would erase it on save
                        weight = c.weightKg?.let { FormatUtils.formatWeightInput(it) }.orEmpty()
                        photoFront = c.photoFrontPath
                        photoSide = c.photoSidePath
                        photoBack = c.photoBackPath
                        energy = c.energyScore ?: 4
                        sleepQuality = c.sleepQualityScore ?: 4
                        recovery = c.recoveryScore ?: 4
                        stress = c.stressScore ?: 2
                        moodTag = normalizeMoodTag(c.moodTag)
                        feelingsNote = c.feelingsNote
                        hasHydratedFromDb = true
                    }
                }
            } finally {
                isLoaded = true
            }
        } else {
            isLoaded = true
        }
    }

    val weightPlaceholder = remember(existingWeightValue, latestWeight) {
        (existingWeightValue ?: latestWeight)?.let { FormatUtils.formatWeightInput(it) } ?: ""
    }

    fun assignPhoto(slot: PhotoSlot, fileName: String?) {
        when (slot) {
            PhotoSlot.FRONT -> photoFront = fileName
            PhotoSlot.SIDE -> photoSide = fileName
            PhotoSlot.BACK -> photoBack = fileName
        }
    }

    fun importPhoto(slot: PhotoSlot, copyToStorage: () -> String?) {
        pendingPhotoCopies++
        scope.launch {
            try {
                val saved = withContext(Dispatchers.IO) { copyToStorage() }
                if (saved != null) assignPhoto(slot, saved)
            } finally {
                pendingPhotoCopies = pendingPhotoCopiesAfterSettled(pendingPhotoCopies)
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        val slot = activePhotoSlot
        if (uri != null && slot != null) {
            val appContext = context.applicationContext
            importPhoto(slot) { PhotoStorage.copyUriToInternalStorage(appContext, uri, slot.tag) }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val slot = activePhotoSlot
        val tempPath = pendingCameraPath
        pendingCameraPath = null
        if (success && slot != null && tempPath != null) {
            val appContext = context.applicationContext
            importPhoto(slot) { PhotoStorage.moveTempFileToInternal(appContext, File(tempPath), slot.tag) }
        }
    }

    Scaffold(
        modifier = Modifier.imePadding(),
        containerColor = colors.background,
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.background)
            ) {
                TrackSelfNumericKeypadOverlay(
                    visible = isWeightKeypadOpen,
                    allowDecimal = true,
                    stepDelta = 0.1,
                    onDigit = { key ->
                        weight = applyNumericKeypadInput(weight, key, allowDecimal = true)
                    },
                    onBackspace = {
                        weight = applyNumericKeypadBackspace(weight)
                    },
                    onStep = { delta ->
                        weight = applyNumericKeypadStep(
                            current = weight,
                            fallbackHint = weightPlaceholder,
                            delta = delta,
                            allowDecimal = true,
                            minValue = 20.0,
                            maxValue = 300.0
                        )
                    },
                    onConfirm = { isWeightKeypadOpen = false },
                    onDismiss = { isWeightKeypadOpen = false }
                )

                AnimatedVisibility(
                    visible = !isWeightKeypadOpen,
                    enter = expandVertically(
                        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                        expandFrom = Alignment.Bottom
                    ) + fadeIn(animationSpec = tween(durationMillis = 180)),
                    exit = shrinkVertically(
                        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                        shrinkTowards = Alignment.Bottom
                    ) + fadeOut(animationSpec = tween(durationMillis = 140))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp)
                    ) {
                        Button(
                            enabled = canSaveCheckIn(isLoaded, isSaving, pendingPhotoCopies),
                            onClick = {
                                if (!canSaveCheckIn(isLoaded, isSaving, pendingPhotoCopies)) return@Button
                                isSaving = true
                                scope.launch {
                                    try {
                                        val base = existingCheckIn
                                        val entity = (base ?: BodyCheckInEntity(
                                            id = checkInId ?: 0L,
                                            dateEpochDay = epochDay,
                                            createdAt = System.currentTimeMillis(),
                                            isFullBilan = true
                                        )).copy(
                                            dateEpochDay = epochDay,
                                            createdAt = System.currentTimeMillis(),
                                            isFullBilan = true,
                                            weightKg = parseCheckInWeight(weight),
                                            photoFrontPath = photoFront,
                                            photoSidePath = photoSide,
                                            photoBackPath = photoBack,
                                            energyScore = energy,
                                            sleepQualityScore = sleepQuality,
                                            stressScore = stress,
                                            recoveryScore = recovery,
                                            moodTag = moodTag,
                                            feelingsNote = feelingsNote.trim()
                                        )
                                        repository.saveCheckIn(entity)
                                        onDone()
                                    } catch (e: Exception) {
                                        isSaving = false
                                        throw e
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.onAccent,
                                disabledContainerColor = colors.cardElevated,
                                disabledContentColor = colors.textSecondary
                            )
                        ) {
                            // Icon and text follow the button content color, enabled or not
                            if (pendingPhotoCopies > 0) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = colors.textSecondary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("TRAITEMENT DE LA PHOTO…", fontWeight = FontWeight.Black)
                            } else {
                                Icon(Icons.Rounded.Check, null)
                                Spacer(Modifier.width(8.dp))
                                Text("ENREGISTRER MON BILAN", fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                ScreenTitleHeader(
                    title = if (checkInId == null || checkInId <= 0L) "NOUVEAU BILAN" else "MODIFIER BILAN",
                    subtitle = FormatUtils.formatNumericDate(epochDay),
                    onBack = onDone
                )
            }

            // Photos (Face / Profil / Dos)
            item {
                Column {
                    SectionLabel("PHOTOS DE PROGRESSION")
                    val density = LocalDensity.current
                    val slotWidthPx = remember(density) { with(density) { 180.dp.roundToPx() } }
                    val slotHeightPx = remember(density) { with(density) { 240.dp.roundToPx() } }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf(
                            PhotoSlot.FRONT to photoFront,
                            PhotoSlot.SIDE to photoSide,
                            PhotoSlot.BACK to photoBack
                        ).forEach { (slot, path) ->
                            val file = remember(path) { PhotoStorage.resolvePhotoFile(context, path) }
                            val request = remember(file, slotWidthPx, slotHeightPx) {
                                file?.let {
                                    ImageRequest.Builder(context)
                                        .data(it)
                                        .size(slotWidthPx, slotHeightPx)
                                        .build()
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(0.75f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.card)
                                    .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                                    .clickable {
                                        activePhotoSlotName = slot.name
                                        showPhotoSourceDialog = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (request != null) {
                                    AsyncImage(
                                        model = request,
                                        contentDescription = slot.label,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.65f))
                                            .clickable { assignPhoto(slot, null) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Close, "Retirer", tint = Color.White, modifier = Modifier.size(16.dp))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .background(Color.Black.copy(alpha = 0.55f))
                                            .padding(vertical = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(slot.label, style = MaterialTheme.typography.labelSmall, color = Color.White)
                                    }
                                } else {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(TrackSelfIcons.AddAPhoto, null, tint = colors.accent, modifier = Modifier.size(26.dp))
                                        Spacer(Modifier.height(6.dp))
                                        Text(slot.label, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Poids (sans mensurations dans le bilan complet)
            item {
                Column {
                    SectionLabel("POIDS")
                    TrackSelfCard(contentPadding = PaddingValues(16.dp)) {
                        TrackSelfNumericField(
                            label = "Poids (kg)",
                            value = weight,
                            placeholder = weightPlaceholder,
                            isSelected = isWeightKeypadOpen,
                            onClick = {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                isWeightKeypadOpen = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Ressentis & Notes
            item {
                Column {
                    SectionLabel("RESSENTIS & FORME")
                    TrackSelfCard(contentPadding = PaddingValues(16.dp)) {
                        Text("Humeur globale", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(moodOptions) { mood ->
                                PillFilterChip(
                                    label = mood.label,
                                    selected = moodTag in mood.legacyAliases,
                                    leadingIcon = mood.icon,
                                    onClick = { moodTag = mood.storedValue }
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        RatingRow("Énergie", energy) { energy = it }
                        Spacer(Modifier.height(12.dp))
                        RatingRow("Qualité du sommeil", sleepQuality) { sleepQuality = it }
                        Spacer(Modifier.height(12.dp))
                        RatingRow("Récupération / Forme", recovery) { recovery = it }
                        Spacer(Modifier.height(12.dp))
                        RatingRow("Niveau de stress", stress) { stress = it }

                        Spacer(Modifier.height(16.dp))
                        OutlinedTextField(
                            value = feelingsNote,
                            onValueChange = { feelingsNote = it },
                            label = { Text("Mes ressentis, points positifs, axes d'amélioration...") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { if (it.isFocused) isWeightKeypadOpen = false },
                            minLines = 3,
                            maxLines = 6,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = colors.accent,
                                unfocusedBorderColor = colors.border,
                                focusedContainerColor = colors.cardElevated,
                                unfocusedContainerColor = colors.cardElevated,
                                focusedTextColor = colors.textPrimary,
                                unfocusedTextColor = colors.textPrimary
                            )
                        )
                    }
                }
            }
        }
    }

    if (showPhotoSourceDialog && activePhotoSlot != null) {
        val slot = activePhotoSlot!!
        AlertDialog(
            onDismissRequest = { showPhotoSourceDialog = false },
            containerColor = colors.card,
            title = { Text("Photo · ${slot.label}", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TrackSelfCard(
                        onClick = {
                            showPhotoSourceDialog = false
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(TrackSelfIcons.PhotoLibrary, null, tint = colors.accent)
                            Spacer(Modifier.width(12.dp))
                            Text("Choisir depuis la galerie", color = colors.textPrimary, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                    TrackSelfCard(
                        onClick = {
                            showPhotoSourceDialog = false
                            val (uri, file) = PhotoStorage.createTempCameraUri(context, slot.tag)
                            pendingCameraPath = file.absolutePath
                            runCatching {
                                cameraLauncher.launch(uri)
                            }.onFailure {
                                pendingCameraPath = null
                                Toast.makeText(
                                    context,
                                    "Aucune application appareil photo disponible.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        },
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(TrackSelfIcons.AddAPhoto, null, tint = colors.emerald)
                            Spacer(Modifier.width(12.dp))
                            Text("Prendre une photo", color = colors.textPrimary, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPhotoSourceDialog = false }) {
                    Text("Annuler", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun RatingRow(
    label: String,
    value: Int,
    onSelect: (Int) -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..5).forEach { score ->
                val selected = score <= value
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) colors.accent else colors.cardElevated)
                        .clickable { onSelect(score) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$score",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) colors.onAccent else colors.textSecondary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
