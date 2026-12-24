package com.trackself.app.data.health

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Mass
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import java.time.ZoneOffset

enum class HealthConnectAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE
}

data class SyncedDayHealth(
    val date: LocalDate,
    val steps: Int,
    val sleepMinutes: Int,
    val deepSleepMinutes: Int,
    val remSleepMinutes: Int,
    val lightSleepMinutes: Int
)

data class SyncedWeightEntry(
    val date: LocalDate,
    val weightKg: Double,
    val recordedAt: Long
)

data class StepsHistoryResult(
    val stepsByDay: Map<LocalDate, Int>,
    val earliestDate: LocalDate?,
    val rawRecordsFound: Int,
    val historyPermissionGranted: Boolean,
    val isTruncated: Boolean = false
)

data class HealthPermissionsSnapshot(
    val canReadSteps: Boolean,
    val canReadSleep: Boolean,
    val canReadWeight: Boolean,
    val hasHistoryPermission: Boolean
) {
    val hasAnyRead: Boolean
        get() = canReadSteps || canReadSleep || canReadWeight
}

/**
 * Drops what this very app wrote to Health Connect. [ownPackageName] must be the runtime package:
 * Release and Debug share Health Connect on the same phone.
 */
internal fun <T> excludeOwnRecords(
    records: List<T>,
    ownPackageName: String,
    originOf: (T) -> String
): List<T> = records.filterNot { originOf(it) == ownPackageName }

internal fun mergeIntervalsMinutes(intervals: List<Pair<Long, Long>>): Long {
    val valid = intervals
        .filter { (start, end) -> end > start }
        .sortedBy { it.first }
    if (valid.isEmpty()) return 0L

    var mergedStart = valid[0].first
    var mergedEnd = valid[0].second
    var totalMillis = 0L

    for (i in 1 until valid.size) {
        val (start, end) = valid[i]
        if (start <= mergedEnd) {
            if (end > mergedEnd) mergedEnd = end
        } else {
            totalMillis += (mergedEnd - mergedStart)
            mergedStart = start
            mergedEnd = end
        }
    }
    totalMillis += (mergedEnd - mergedStart)
    return (totalMillis / 60_000L).coerceAtLeast(0L)
}

/**
 * Official Android Health Connect 1.1.0 bridge.
 * Samsung Health automatically syncs Steps, Sleep (including stages), and Weight
 * into Health Connect on Samsung Galaxy devices (One UI 5/6/7+).
 */
class HealthConnectManager(private val context: Context) {

    val requiredPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(WeightRecord::class),
        HealthPermission.getWritePermission(WeightRecord::class)
    )

    val readOnlyPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(WeightRecord::class)
    )

    fun checkAvailability(): HealthConnectAvailability {
        return when (HealthConnectClient.getSdkStatus(context)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectAvailability.UPDATE_REQUIRED
            else -> HealthConnectAvailability.UNAVAILABLE
        }
    }

    private fun getClientOrNull(): HealthConnectClient? {
        return if (checkAvailability() == HealthConnectAvailability.AVAILABLE) {
            HealthConnectClient.getOrCreate(context)
        } else {
            null
        }
    }

    private suspend fun getGrantedPermissionsSafe(): Set<String> {
        val client = getClientOrNull() ?: return emptySet()
        return try {
            client.permissionController.getGrantedPermissions()
        } catch (_: Exception) {
            emptySet()
        }
    }

    suspend fun getPermissionsSnapshot(): HealthPermissionsSnapshot {
        val granted = getGrantedPermissionsSafe()
        return HealthPermissionsSnapshot(
            canReadSteps = HealthPermission.getReadPermission(StepsRecord::class) in granted,
            canReadSleep = HealthPermission.getReadPermission(SleepSessionRecord::class) in granted,
            canReadWeight = HealthPermission.getReadPermission(WeightRecord::class) in granted,
            hasHistoryPermission = HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY in granted
        )
    }

    suspend fun hasStepsReadPermission(): Boolean {
        return HealthPermission.getReadPermission(StepsRecord::class) in getGrantedPermissionsSafe()
    }

    suspend fun hasSleepReadPermission(): Boolean {
        return HealthPermission.getReadPermission(SleepSessionRecord::class) in getGrantedPermissionsSafe()
    }

    suspend fun hasWeightReadPermission(): Boolean {
        return HealthPermission.getReadPermission(WeightRecord::class) in getGrantedPermissionsSafe()
    }

    suspend fun hasAnyReadPermission(): Boolean {
        val granted = getGrantedPermissionsSafe()
        return readOnlyPermissions.any { it in granted }
    }

    suspend fun hasReadPermissions(): Boolean = hasAnyReadPermission()

    suspend fun hasAllPermissions(): Boolean {
        val client = getClientOrNull() ?: return false
        return try {
            val granted = client.permissionController.getGrantedPermissions()
            requiredPermissions.all { it in granted }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun supportsHistoryPermission(): Boolean {
        val client = getClientOrNull() ?: return false
        return try {
            client.features.getFeatureStatus(
                HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_HISTORY
            ) == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
        } catch (_: Exception) {
            false
        }
    }

    suspend fun hasHistoryPermission(): Boolean {
        val client = getClientOrNull() ?: return false
        return try {
            val granted = client.permissionController.getGrantedPermissions()
            HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY in granted
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    suspend fun getPermissionsToRequest(): Set<String> {
        return if (supportsHistoryPermission()) {
            requiredPermissions + HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY
        } else {
            requiredPermissions
        }
    }

    /**
     * Reads daily step counts over the past [days] days (default 365) using 14-day chunks
     * of daily period aggregation, followed by a paginated raw StepsRecord safety net
     * so no day present in Health Connect is missed. Runs off the main thread.
     */
    suspend fun readDailyStepsHistoryDetailed(
        days: Int = 365,
        historyGrantedOverride: Boolean? = null
    ): StepsHistoryResult = withContext(Dispatchers.Default) {
        loadDailyStepsHistory(days, historyGrantedOverride)
    }

    private suspend fun loadDailyStepsHistory(
        days: Int,
        historyGrantedOverride: Boolean?
    ): StepsHistoryResult {
        val client = getClientOrNull()
            ?: return StepsHistoryResult(emptyMap(), null, 0, false)
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val historyGranted = historyGrantedOverride ?: hasHistoryPermission()
        val clampedDays = days.coerceIn(1, 3650)
        val effectiveDays = if (historyGranted) clampedDays else clampedDays.coerceAtMost(60)
        val earliestDay = today.minusDays((effectiveDays - 1).toLong())
        val result = linkedMapOf<LocalDate, Int>()
        var hadChunkError = false

        // Step A: 14-day chunked aggregateGroupByPeriod
        var chunkEndDay = today
        while (!chunkEndDay.isBefore(earliestDay)) {
            val candidateStart = chunkEndDay.minusDays(13)
            val chunkStartDay = if (candidateStart.isBefore(earliestDay)) earliestDay else candidateStart

            val chunkStartLdt = chunkStartDay.atStartOfDay()
            val chunkEndLdt = chunkEndDay.plusDays(1).atStartOfDay()

            var needsDayFallback = false
            try {
                val buckets = client.aggregateGroupByPeriod(
                    AggregateGroupByPeriodRequest(
                        metrics = setOf(StepsRecord.COUNT_TOTAL),
                        timeRangeFilter = TimeRangeFilter.between(chunkStartLdt, chunkEndLdt),
                        timeRangeSlicer = Period.ofDays(1)
                    )
                )
                if (buckets.isEmpty() && chunkEndDay == today) {
                    needsDayFallback = true
                } else {
                    buckets.forEach { bucket ->
                        val day = bucket.startTime.toLocalDate()
                        val steps = (bucket.result[StepsRecord.COUNT_TOTAL] ?: 0L).toInt()
                        if (steps > 0) {
                            result[day] = steps
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                hadChunkError = true
                needsDayFallback = true
            }

            if (needsDayFallback) {
                var hitHistoryLimit = false
                var day = chunkEndDay
                while (!day.isBefore(chunkStartDay)) {
                    val startOfDay = day.atStartOfDay(zone).toInstant()
                    val endOfDay = day.plusDays(1).atStartOfDay(zone).toInstant()
                    try {
                        val steps = readStepsForRangeOrThrow(client, startOfDay, endOfDay)
                        if (steps > 0) {
                            result[day] = steps
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: SecurityException) {
                        hitHistoryLimit = true
                        break
                    } catch (_: Exception) {
                        hadChunkError = true
                    }
                    day = day.minusDays(1)
                }
                if (hitHistoryLimit) {
                    break
                }
            }

            chunkEndDay = chunkStartDay.minusDays(1)
        }

        // Step B: Paginated raw StepsRecord safety net — only needed if Step A had errors or returned nothing
        var totalRawRecords = 0
        var truncated = false
        if (hadChunkError || result.isEmpty()) {
            val probeDays = if (historyGranted) clampedDays else clampedDays.coerceAtMost(30)
            val probeStartInstant = today.minusDays((probeDays - 1).toLong()).atStartOfDay(zone).toInstant()
            val nowInstant = Instant.now()
            val rawByDayAndOrigin = linkedMapOf<LocalDate, MutableMap<String, Long>>()

            try {
                var pageToken: String? = null
                var pages = 0
                do {
                    val response = client.readRecords(
                        ReadRecordsRequest(
                            recordType = StepsRecord::class,
                            timeRangeFilter = TimeRangeFilter.between(probeStartInstant, nowInstant),
                            pageSize = 1000,
                            pageToken = pageToken
                        )
                    )
                    totalRawRecords += response.records.size
                    response.records.forEach { record ->
                        val day = record.startTime.atZone(zone).toLocalDate()
                        val origin = record.metadata.dataOrigin.packageName
                        val byOrigin = rawByDayAndOrigin.getOrPut(day) { linkedMapOf() }
                        byOrigin[origin] = (byOrigin[origin] ?: 0L) + record.count
                    }
                    pageToken = response.pageToken
                    pages++
                } while (pageToken != null && pages < 100)
                truncated = pageToken != null
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Tolerate SecurityException or provider read limits
            }

            rawByDayAndOrigin.forEach { (day, byOrigin) ->
                if ((result[day] ?: 0) <= 0) {
                    val startOfDay = day.atStartOfDay(zone).toInstant()
                    val endOfDay = day.plusDays(1).atStartOfDay(zone).toInstant()
                    val aggregated = readStepsForRange(client, startOfDay, endOfDay)
                    val fallbackSteps = if (aggregated > 0) {
                        aggregated
                    } else {
                        (byOrigin.values.maxOrNull() ?: 0L).toInt()
                    }
                    if (fallbackSteps > 0) {
                        result[day] = fallbackSteps
                    }
                }
            }
        }

        return StepsHistoryResult(
            stepsByDay = result,
            earliestDate = result.keys.minOrNull(),
            rawRecordsFound = totalRawRecords,
            historyPermissionGranted = historyGranted,
            isTruncated = truncated
        )
    }

    suspend fun readDailyStepsHistory(days: Int = 365): Map<LocalDate, Int> {
        return readDailyStepsHistoryDetailed(days).stepsByDay
    }

    /**
     * Reads daily steps and sleep (with stages) for the past [days] days (including today).
     * Uses aggregate() for steps to avoid double counting between phone and Galaxy Watch.
     * Runs off the main thread.
     */
    suspend fun readRecentDailyHealth(
        days: Int = 14,
        includeSteps: Boolean = true,
        includeSleep: Boolean = true
    ): List<SyncedDayHealth> = withContext(Dispatchers.Default) {
        loadRecentDailyHealth(days, includeSteps, includeSleep)
    }

    private suspend fun loadRecentDailyHealth(
        days: Int,
        includeSteps: Boolean,
        includeSleep: Boolean
    ): List<SyncedDayHealth> {
        if (!includeSteps && !includeSleep) return emptyList()
        val client = getClientOrNull() ?: return emptyList()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val result = mutableListOf<SyncedDayHealth>()

        val sleepByDay = if (includeSleep) {
            val windowStart = today.minusDays(days.toLong()).atTime(18, 0).atZone(zone).toInstant()
            val windowEnd = today.atTime(18, 0).atZone(zone).toInstant()
            readSleepGroupedByDay(client, windowStart, windowEnd, zone)
        } else {
            emptyMap()
        }

        for (offset in (days - 1) downTo 0) {
            val day = today.minusDays(offset.toLong())
            val startOfDay = day.atStartOfDay(zone).toInstant()
            val endOfDay = day.plusDays(1).atStartOfDay(zone).toInstant()

            val steps = if (includeSteps) readStepsForRange(client, startOfDay, endOfDay) else 0
            val sleep = sleepByDay[day] ?: SleepBreakdown(0, 0, 0, 0)

            result.add(
                SyncedDayHealth(
                    date = day,
                    steps = steps,
                    sleepMinutes = sleep.totalMinutes,
                    deepSleepMinutes = sleep.deepMinutes,
                    remSleepMinutes = sleep.remMinutes,
                    lightSleepMinutes = sleep.lightMinutes
                )
            )
        }
        return result
    }

    private suspend fun readStepsForRangeOrThrow(
        client: HealthConnectClient,
        start: Instant,
        end: Instant
    ): Int {
        val response = client.aggregate(
            AggregateRequest(
                metrics = setOf(StepsRecord.COUNT_TOTAL),
                timeRangeFilter = TimeRangeFilter.between(start, end)
            )
        )
        return (response[StepsRecord.COUNT_TOTAL] ?: 0L).toInt()
    }

    private suspend fun readStepsForRange(
        client: HealthConnectClient,
        start: Instant,
        end: Instant
    ): Int {
        return try {
            readStepsForRangeOrThrow(client, start, end)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            0
        }
    }

    private data class SleepBreakdown(
        val totalMinutes: Int,
        val deepMinutes: Int,
        val remMinutes: Int,
        val lightMinutes: Int
    )

    private suspend fun readSleepGroupedByDay(
        client: HealthConnectClient,
        start: Instant,
        end: Instant,
        zone: ZoneId
    ): Map<LocalDate, SleepBreakdown> {
        return try {
            val allRecords = mutableListOf<SleepSessionRecord>()
            var pageToken: String? = null
            var pages = 0
            do {
                val response = client.readRecords(
                    ReadRecordsRequest(
                        recordType = SleepSessionRecord::class,
                        timeRangeFilter = TimeRangeFilter.between(start, end),
                        pageSize = 1000,
                        pageToken = pageToken
                    )
                )
                allRecords.addAll(response.records)
                pageToken = response.pageToken
                pages++
            } while (pageToken != null && pages < 10)

            allRecords
                .groupBy { it.endTime.atZone(zone).toLocalDate() }
                .mapValues { (_, matching) -> computeSleepBreakdown(matching) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun computeSleepBreakdown(matching: List<SleepSessionRecord>): SleepBreakdown {
        if (matching.isEmpty()) return SleepBreakdown(0, 0, 0, 0)

        // Deduplicate across sources: pick the primary origin (preferring stage data,
        // breaking ties by largest merged session duration) and merge overlapping intervals.
        val byOrigin = matching.groupBy { it.metadata.dataOrigin.packageName }
        val primarySessions = byOrigin.values.maxWithOrNull(
            compareBy<List<SleepSessionRecord>>(
                { sessions -> sessions.any { it.stages.isNotEmpty() } },
                { sessions ->
                    mergeIntervalsMinutes(
                        sessions.map { it.startTime.toEpochMilli() to it.endTime.toEpochMilli() }
                    )
                }
            )
        ) ?: return SleepBreakdown(0, 0, 0, 0)

        val deepIntervals = mutableListOf<Pair<Long, Long>>()
        val remIntervals = mutableListOf<Pair<Long, Long>>()
        val lightIntervals = mutableListOf<Pair<Long, Long>>()
        val sessionIntervals = mutableListOf<Pair<Long, Long>>()

        primarySessions.forEach { session ->
            sessionIntervals.add(session.startTime.toEpochMilli() to session.endTime.toEpochMilli())
            session.stages.forEach { stage ->
                val interval = stage.startTime.toEpochMilli() to stage.endTime.toEpochMilli()
                when (stage.stage) {
                    SleepSessionRecord.STAGE_TYPE_DEEP -> deepIntervals.add(interval)
                    SleepSessionRecord.STAGE_TYPE_REM -> remIntervals.add(interval)
                    SleepSessionRecord.STAGE_TYPE_LIGHT,
                    SleepSessionRecord.STAGE_TYPE_SLEEPING -> lightIntervals.add(interval)
                    else -> Unit
                }
            }
        }

        val deepMin = mergeIntervalsMinutes(deepIntervals)
        val remMin = mergeIntervalsMinutes(remIntervals)
        val lightMin = mergeIntervalsMinutes(lightIntervals)
        val asleepFromStages = mergeIntervalsMinutes(deepIntervals + remIntervals + lightIntervals)
        val totalMin = if (asleepFromStages > 0L) {
            asleepFromStages
        } else {
            mergeIntervalsMinutes(sessionIntervals)
        }

        return SleepBreakdown(
            totalMinutes = totalMin.toInt(),
            deepMinutes = deepMin.toInt(),
            remMinutes = remMin.toInt(),
            lightMinutes = lightMin.toInt()
        )
    }

    /** Reads the weigh-ins of the past [days] days written by other apps. Runs off the main thread. */
    suspend fun readRecentWeights(days: Int = 30): List<SyncedWeightEntry> = withContext(Dispatchers.Default) {
        loadRecentWeights(days)
    }

    private suspend fun loadRecentWeights(days: Int): List<SyncedWeightEntry> {
        val client = getClientOrNull() ?: return emptyList()
        val zone = ZoneId.systemDefault()
        val end = Instant.now()
        val start = LocalDate.now(zone).minusDays(days.toLong()).atStartOfDay(zone).toInstant()
        return try {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = WeightRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(start, end)
                )
            )
            // A weigh-in deleted in TrackSelf must not come back from our own copy
            excludeOwnRecords(response.records, context.packageName) {
                it.metadata.dataOrigin.packageName
            }.map { record ->
                SyncedWeightEntry(
                    date = record.time.atZone(zone).toLocalDate(),
                    weightKg = record.weight.inKilograms,
                    recordedAt = record.time.toEpochMilli()
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun writeWeight(weightKg: Double, time: Instant = Instant.now()): Boolean {
        val client = getClientOrNull() ?: return false
        return try {
            val granted = client.permissionController.getGrantedPermissions()
            if (HealthPermission.getWritePermission(WeightRecord::class) !in granted) {
                return false
            }
            val offset: ZoneOffset = ZoneId.systemDefault().rules.getOffset(time)
            val record = WeightRecord(
                time = time,
                zoneOffset = offset,
                weight = Mass.kilograms(weightKg),
                metadata = Metadata.manualEntry()
            )
            client.insertRecords(listOf(record))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openHealthConnectSettingsIntent(): Intent {
        // The action depends on the Android version: Health Connect is a system module since Android 14
        val settingsIntent = Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)
        // No Play Store fallback there, and package visibility could hide the system screen
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return settingsIntent
        return try {
            if (settingsIntent.resolveActivity(context.packageManager) != null) {
                settingsIntent
            } else {
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("market://details?id=com.google.android.apps.healthdata")
                )
            }
        } catch (_: Exception) {
            Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=com.google.android.apps.healthdata")
            )
        }
    }
}
