package com.trackself.app.data.health

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.trackself.app.data.repository.TrackSelfRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import java.util.zip.ZipInputStream

internal const val MAX_CSV_ENTRY_BYTES = 16 * 1024 * 1024

internal fun readBoundedUtf8Text(
    input: InputStream,
    maxBytes: Int = MAX_CSV_ENTRY_BYTES
): String {
    val buffer = ByteArray(8192)
    val output = ByteArrayOutputStream()
    var totalRead = 0
    while (true) {
        val read = input.read(buffer)
        if (read == -1) break
        totalRead += read
        if (totalRead > maxBytes) {
            val limitMb = (maxBytes / (1024 * 1024)).coerceAtLeast(1)
            throw IllegalArgumentException(
                "Fichier trop volumineux (limite : $limitMb Mo)."
            )
        }
        output.write(buffer, 0, read)
    }
    return output.toString(Charsets.UTF_8.name())
}

data class SamsungStepsImportPayload(
    val stepsByDay: Map<LocalDate, Int>,
    val matchedFileNames: List<String>
)

internal fun isSamsungStepsCsvFilename(fileName: String): Boolean {
    val lower = fileName.lowercase(Locale.ROOT)
    return lower.endsWith(".csv") &&
        (lower.contains("pedometer_day_summary") || lower.contains("step_daily_trend"))
}

private fun parseValidSteps(raw: String): Int? {
    val parsed = raw.trim().toDoubleOrNull() ?: return null
    if (!parsed.isFinite() || parsed < 1.0 || parsed > 200_000.0) return null
    return parsed.toInt()
}

internal fun parseSamsungStepsCsv(fileName: String, content: String): Map<LocalDate, Int> {
    val lines = content
        .lineSequence()
        .map { it.trimEnd('\r') }
        .filter { it.isNotBlank() }
        .toList()
    if (lines.isEmpty()) return emptyMap()

    // Locate header row within first 5 lines (Samsung Health prepends a metadata line on line 0)
    var headerIndex = -1
    var headers: List<String> = emptyList()
    val maxProbe = minOf(5, lines.size)
    for (i in 0 until maxProbe) {
        val cells = splitCsvLine(lines[i]).map { it.trim().lowercase(Locale.ROOT) }
        val hasTimeCol = cells.any { it == "day_time" || it == "create_time" }
        val hasStepsCol = cells.any { it == "step_count" || it == "count" }
        if (hasTimeCol && hasStepsCol) {
            headerIndex = i
            headers = cells
            break
        }
    }
    if (headerIndex < 0) return emptyMap()

    val dayTimeIdx = headers.indexOf("day_time").takeIf { it >= 0 }
        ?: headers.indexOf("create_time")
    val stepIdx = headers.indexOf("step_count").takeIf { it >= 0 }
        ?: headers.indexOf("count")
    val sourceTypeIdx = headers.indexOf("source_type")
    if (dayTimeIdx < 0 || stepIdx < 0) return emptyMap()

    val isTrendFile = fileName.lowercase(Locale.ROOT).contains("step_daily_trend") || sourceTypeIdx >= 0

    if (isTrendFile && sourceTypeIdx >= 0) {
        val mergedByDay = linkedMapOf<LocalDate, Int>()
        val fallbackMaxByDay = linkedMapOf<LocalDate, Int>()

        for (i in (headerIndex + 1) until lines.size) {
            val cells = splitCsvLine(lines[i])
            if (dayTimeIdx >= cells.size || stepIdx >= cells.size) continue
            val day = parseSamsungDayTime(cells[dayTimeIdx]) ?: continue
            val steps = parseValidSteps(cells[stepIdx]) ?: continue

            val sourceType = cells.getOrNull(sourceTypeIdx)?.trim()?.toIntOrNull()
            if (sourceType == -2) {
                mergedByDay[day] = maxOf(mergedByDay[day] ?: 0, steps)
            } else {
                fallbackMaxByDay[day] = maxOf(fallbackMaxByDay[day] ?: 0, steps)
            }
        }

        val combined = linkedMapOf<LocalDate, Int>()
        fallbackMaxByDay.forEach { (day, steps) -> combined[day] = steps }
        mergedByDay.forEach { (day, steps) -> combined[day] = steps }
        return combined
    } else {
        val result = linkedMapOf<LocalDate, Int>()
        for (i in (headerIndex + 1) until lines.size) {
            val cells = splitCsvLine(lines[i])
            if (dayTimeIdx >= cells.size || stepIdx >= cells.size) continue
            val day = parseSamsungDayTime(cells[dayTimeIdx]) ?: continue
            val steps = parseValidSteps(cells[stepIdx]) ?: continue
            result[day] = maxOf(result[day] ?: 0, steps)
        }
        return result
    }
}

internal fun mergeSamsungStepsFiles(
    parsedFiles: List<Pair<String, Map<LocalDate, Int>>>
): Map<LocalDate, Int> {
    val result = linkedMapOf<LocalDate, Int>()

    // Priority 1: pedometer_day_summary
    parsedFiles
        .filter { (name, _) -> name.lowercase(Locale.ROOT).contains("pedometer_day_summary") }
        .forEach { (_, map) ->
            map.forEach { (day, steps) ->
                if (steps > 0) {
                    result[day] = maxOf(result[day] ?: 0, steps)
                }
            }
        }

    // Priority 2: step_daily_trend (fill only days missing from Priority 1)
    parsedFiles
        .filter { (name, _) -> !name.lowercase(Locale.ROOT).contains("pedometer_day_summary") }
        .forEach { (_, map) ->
            map.forEach { (day, steps) ->
                if (steps > 0 && day !in result) {
                    result[day] = steps
                }
            }
        }

    return result
}

private fun parseSamsungDayTime(raw: String): LocalDate? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null

    // ISO date e.g. 2026-12-18 or 2026-12-18 00:00:00
    if (trimmed.length >= 10 && trimmed[4] == '-' && trimmed[7] == '-') {
        runCatching { return LocalDate.parse(trimmed.substring(0, 10)) }
    }

    val numeric = trimmed.toDoubleOrNull()?.toLong() ?: return null
    if (numeric <= 0L) return null
    return try {
        val millis = if (numeric < 10_000_000_000L) numeric * 1000L else numeric
        Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
    } catch (_: Exception) {
        null
    }
}

private fun splitCsvLine(line: String): List<String> {
    val result = mutableListOf<String>()
    val current = StringBuilder()
    var inQuotes = false
    var i = 0
    while (i < line.length) {
        val ch = line[i]
        when {
            ch == '"' -> {
                if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                    current.append('"')
                    i++
                } else {
                    inQuotes = !inQuotes
                }
            }
            ch == ',' && !inQuotes -> {
                result.add(current.toString())
                current.clear()
            }
            else -> current.append(ch)
        }
        i++
    }
    result.add(current.toString())
    return result
}

object SamsungHealthStepsImporter {

    private val importMutex = Mutex()
    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    fun launchFolderImport(
        appScope: CoroutineScope,
        appContext: Context,
        repository: TrackSelfRepository,
        treeUri: Uri,
        onDone: (Result<Int>) -> Unit
    ) {
        appScope.launch {
            if (!importMutex.tryLock()) {
                withContext(Dispatchers.Main) {
                    onDone(Result.failure(IllegalStateException("Un import Samsung Health est déjà en cours.")))
                }
                return@launch
            }
            val result = try {
                _isImporting.value = true
                importFromFolderTreeUri(appContext, treeUri).mapCatching { payload ->
                    repository.importSamsungHealthSteps(payload.stepsByDay)
                }
            } finally {
                _isImporting.value = false
                importMutex.unlock()
            }
            withContext(Dispatchers.Main) {
                onDone(result)
            }
        }
    }

    fun launchFileImport(
        appScope: CoroutineScope,
        appContext: Context,
        repository: TrackSelfRepository,
        fileUri: Uri,
        onDone: (Result<Int>) -> Unit
    ) {
        appScope.launch {
            if (!importMutex.tryLock()) {
                withContext(Dispatchers.Main) {
                    onDone(Result.failure(IllegalStateException("Un import Samsung Health est déjà en cours.")))
                }
                return@launch
            }
            val result = try {
                _isImporting.value = true
                importFromFileUri(appContext, fileUri).mapCatching { payload ->
                    repository.importSamsungHealthSteps(payload.stepsByDay)
                }
            } finally {
                _isImporting.value = false
                importMutex.unlock()
            }
            withContext(Dispatchers.Main) {
                onDone(result)
            }
        }
    }

    suspend fun importFromFileUri(
        context: Context,
        uri: Uri
    ): Result<SamsungStepsImportPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = resolveDisplayName(context, uri) ?: "import"
            val parsedFiles = mutableListOf<Pair<String, Map<LocalDate, Int>>>()

            context.contentResolver.openInputStream(uri)?.use { rawInput ->
                val buffered = BufferedInputStream(rawInput)
                buffered.mark(4)
                val b0 = buffered.read()
                val b1 = buffered.read()
                buffered.reset()

                val isZip = fileName.lowercase(Locale.ROOT).endsWith(".zip") ||
                    (b0 == 'P'.code && b1 == 'K'.code)

                if (isZip) {
                    parseZipStream(buffered, parsedFiles)
                } else {
                    val text = readBoundedUtf8Text(buffered)
                    val parsed = parseSamsungStepsCsv(fileName, text)
                    if (parsed.isNotEmpty()) {
                        parsedFiles.add(fileName to parsed)
                    }
                }
            } ?: error("Impossible de lire le fichier sélectionné.")

            buildPayloadOrThrow(parsedFiles)
        }
    }

    suspend fun importFromFolderTreeUri(
        context: Context,
        treeUri: Uri
    ): Result<SamsungStepsImportPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val csvEntries = mutableListOf<Pair<String, Uri>>()
            val zipEntries = mutableListOf<Pair<String, Uri>>()

            collectFolderDocuments(
                context = context,
                treeUri = treeUri,
                parentDocId = rootDocId,
                depth = 0,
                csvEntries = csvEntries,
                zipEntries = zipEntries
            )

            val parsedFiles = mutableListOf<Pair<String, Map<LocalDate, Int>>>()
            csvEntries.forEach { (name, docUri) ->
                val text = context.contentResolver.openInputStream(docUri)
                    ?.use { readBoundedUtf8Text(it) }
                    ?: return@forEach
                val parsed = parseSamsungStepsCsv(name, text)
                if (parsed.isNotEmpty()) {
                    parsedFiles.add(name to parsed)
                }
            }

            if (parsedFiles.isEmpty() && zipEntries.isNotEmpty()) {
                zipEntries.forEach { (_, zipUri) ->
                    context.contentResolver.openInputStream(zipUri)?.use { input ->
                        parseZipStream(input, parsedFiles)
                    }
                }
            }

            buildPayloadOrThrow(parsedFiles)
        }
    }

    private fun buildPayloadOrThrow(
        parsedFiles: List<Pair<String, Map<LocalDate, Int>>>
    ): SamsungStepsImportPayload {
        val merged = mergeSamsungStepsFiles(parsedFiles)
        if (merged.isEmpty()) {
            error(
                "Aucun fichier de pas Samsung Health (pedometer_day_summary ou step_daily_trend) trouvé."
            )
        }
        return SamsungStepsImportPayload(
            stepsByDay = merged,
            matchedFileNames = parsedFiles.map { it.first }.distinct()
        )
    }

    internal fun parseZipStream(
        input: InputStream,
        parsedFiles: MutableList<Pair<String, Map<LocalDate, Int>>>,
        maxEntryBytes: Int = MAX_CSV_ENTRY_BYTES
    ) {
        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && isSamsungStepsCsvFilename(entry.name)) {
                    val text = readBoundedUtf8Text(zis, maxEntryBytes)
                    val simpleName = entry.name.substringAfterLast('/')
                    val parsed = parseSamsungStepsCsv(simpleName, text)
                    if (parsed.isNotEmpty()) {
                        parsedFiles.add(simpleName to parsed)
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }

    private fun collectFolderDocuments(
        context: Context,
        treeUri: Uri,
        parentDocId: String,
        depth: Int,
        csvEntries: MutableList<Pair<String, Uri>>,
        zipEntries: MutableList<Pair<String, Uri>>
    ) {
        if (depth > 4) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
            while (cursor.moveToNext()) {
                val docId = cursor.getString(idCol) ?: continue
                val name = cursor.getString(nameCol) ?: continue
                val mime = cursor.getString(mimeCol) ?: ""
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    collectFolderDocuments(context, treeUri, docId, depth + 1, csvEntries, zipEntries)
                } else {
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    when {
                        isSamsungStepsCsvFilename(name) -> csvEntries.add(name to docUri)
                        name.lowercase(Locale.ROOT).endsWith(".zip") -> zipEntries.add(name to docUri)
                    }
                }
            }
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: uri.lastPathSegment
    }
}
