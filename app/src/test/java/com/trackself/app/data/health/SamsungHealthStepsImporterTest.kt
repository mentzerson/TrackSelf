package com.trackself.app.data.health

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class SamsungHealthStepsImporterTest {

    @Test
    fun isSamsungStepsCsvFilenameMatchesOnlyRelevantCsvs() {
        assertTrue(isSamsungStepsCsvFilename("com.samsung.shealth.tracker.pedometer_day_summary.20261218.csv"))
        assertTrue(isSamsungStepsCsvFilename("com.samsung.shealth.step_daily_trend.20261218.csv"))
        assertFalse(isSamsungStepsCsvFilename("com.samsung.shealth.sleep.20261218.csv"))
        assertFalse(isSamsungStepsCsvFilename("pedometer_day_summary.json"))
    }

    @Test
    fun parseSamsungStepsCsvHandlesPedometerDaySummaryAndMetadataLine() {
        val csv = """
            com.samsung.shealth.tracker.pedometer_day_summary,1,1
            step_count,binning_data,create_time,day_time,calorie,distance,
            8450,,1765929600000,1765929600000,320.5,6100.0,
            10230,,1766016000000,1766016000000,410.0,7500.0,
        """.trimIndent()

        val parsed = parseSamsungStepsCsv("com.samsung.shealth.tracker.pedometer_day_summary.csv", csv)
        assertEquals(2, parsed.size)
        assertEquals(8450, parsed[LocalDate.of(2025, 12, 17)])
        assertEquals(10230, parsed[LocalDate.of(2025, 12, 18)])
    }

    @Test
    fun parseSamsungStepsCsvPrefersMergedSourceTypeInStepDailyTrend() {
        val csv = """
            com.samsung.shealth.step_daily_trend,1,1
            day_time,source_type,count,speed
            1766016000000,0,6200,1.2
            1766016000000,-2,9800,1.3
            1765929600000,0,5100,1.1
        """.trimIndent()

        val parsed = parseSamsungStepsCsv("com.samsung.shealth.step_daily_trend.csv", csv)
        assertEquals(2, parsed.size)
        // source_type == -2 wins over 0
        assertEquals(9800, parsed[LocalDate.of(2025, 12, 18)])
        // falls back to max when -2 is absent
        assertEquals(5100, parsed[LocalDate.of(2025, 12, 17)])
    }

    @Test
    fun mergeSamsungStepsFilesPrioritizesDaySummaryOverDailyTrend() {
        val d1 = LocalDate.of(2025, 12, 18)
        val d2 = LocalDate.of(2025, 12, 17)
        val merged = mergeSamsungStepsFiles(
            listOf(
                "com.samsung.shealth.step_daily_trend.csv" to mapOf(d1 to 9000, d2 to 7000),
                "com.samsung.shealth.tracker.pedometer_day_summary.csv" to mapOf(d1 to 9500)
            )
        )
        assertEquals(9500, merged[d1])
        assertEquals(7000, merged[d2])
    }

    @Test
    fun readBoundedUtf8TextReadsWithinLimit() {
        val text = "hello world"
        val result = readBoundedUtf8Text(ByteArrayInputStream(text.toByteArray(Charsets.UTF_8)), maxBytes = 64)
        assertEquals(text, result)
    }

    @Test(expected = IllegalArgumentException::class)
    fun readBoundedUtf8TextThrowsWhenExceedingLimit() {
        val data = ByteArray(100) { 'a'.code.toByte() }
        readBoundedUtf8Text(ByteArrayInputStream(data), maxBytes = 50)
    }

    @Test
    fun parseZipStreamParsesValidSamsungCsvEntry() {
        val csv = """
            com.samsung.shealth.tracker.pedometer_day_summary,1,1
            step_count,day_time
            7500,1766016000000
        """.trimIndent()
        val zipBytes = createZip("com.samsung.shealth.tracker.pedometer_day_summary.csv", csv)
        val parsed = mutableListOf<Pair<String, Map<LocalDate, Int>>>()
        SamsungHealthStepsImporter.parseZipStream(ByteArrayInputStream(zipBytes), parsed, maxEntryBytes = 4096)
        assertEquals(1, parsed.size)
        assertEquals(7500, parsed.first().second[LocalDate.of(2025, 12, 18)])
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseZipStreamThrowsOnOversizedEntry() {
        val csv = "a".repeat(200)
        val zipBytes = createZip("com.samsung.shealth.tracker.pedometer_day_summary.csv", csv)
        val parsed = mutableListOf<Pair<String, Map<LocalDate, Int>>>()
        SamsungHealthStepsImporter.parseZipStream(ByteArrayInputStream(zipBytes), parsed, maxEntryBytes = 50)
    }

    @Test
    fun parseSamsungStepsCsvIgnoresNonFiniteAndUnrealisticSteps() {
        val csv = """
            com.samsung.shealth.tracker.pedometer_day_summary,1,1
            step_count,day_time
            Infinity,1765929600000
            NaN,1766016000000
            500000,1766102400000
            -100,1766188800000
            8500,1766275200000
        """.trimIndent()

        val parsed = parseSamsungStepsCsv("com.samsung.shealth.tracker.pedometer_day_summary.csv", csv)
        assertEquals(1, parsed.size)
        assertEquals(8500, parsed[LocalDate.of(2025, 12, 21)])
    }

    private fun createZip(entryName: String, content: String): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            zos.putNextEntry(ZipEntry(entryName))
            zos.write(content.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        return out.toByteArray()
    }
}
