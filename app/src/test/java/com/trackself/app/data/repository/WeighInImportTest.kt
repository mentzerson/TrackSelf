package com.trackself.app.data.repository

import com.trackself.app.data.health.SyncedWeightEntry
import com.trackself.app.data.health.excludeOwnRecords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WeighInImportTest {

    private val monday = LocalDate.of(2026, 12, 21)

    private fun entry(date: LocalDate, weightKg: Double, recordedAt: Long) =
        SyncedWeightEntry(date = date, weightKg = weightKg, recordedAt = recordedAt)

    @Test
    fun ownRecordsAreDroppedWhateverTheInstalledVariant() {
        val origins = listOf("app.main", "app.main.debug", "com.sec.android.app.shealth")
        assertEquals(
            listOf("app.main.debug", "com.sec.android.app.shealth"),
            excludeOwnRecords(origins, "app.main") { it }
        )
        assertEquals(
            listOf("app.main", "com.sec.android.app.shealth"),
            excludeOwnRecords(origins, "app.main.debug") { it }
        )
    }

    @Test
    fun aDayThatAlreadyHasAWeightIsSkipped() {
        val imported = selectWeighInsToImport(
            entries = listOf(entry(monday, 80.0, 1L), entry(monday.plusDays(1), 79.5, 2L)),
            daysWithWeight = setOf(monday.toEpochDay())
        )
        assertEquals(listOf(monday.plusDays(1).toEpochDay()), imported.map { it.dateEpochDay })
    }

    @Test
    fun onlyTheLatestWeighInOfADayIsKept() {
        val imported = selectWeighInsToImport(
            entries = listOf(entry(monday, 80.04, 10L), entry(monday, 79.46, 30L), entry(monday, 81.0, 20L)),
            daysWithWeight = emptySet()
        ).single()
        assertEquals(79.5, imported.weightKg!!, 0.0001)
        assertEquals(30L, imported.createdAt)
        assertFalse(imported.isFullBilan)
    }

    @Test
    fun nothingToImport() {
        assertTrue(selectWeighInsToImport(emptyList(), emptySet()).isEmpty())
    }

    @Test
    fun disabledRestIsPreservedInTemplates() {
        assertEquals(0, templateRestSeconds(isCardio = false, restSeconds = 0))
        assertEquals(10, templateRestSeconds(isCardio = false, restSeconds = 10))
        assertEquals(0, templateRestSeconds(isCardio = false, restSeconds = -30))
        assertEquals(600, templateRestSeconds(isCardio = false, restSeconds = 900))
        assertEquals(0, templateRestSeconds(isCardio = true, restSeconds = 120))
    }
}
