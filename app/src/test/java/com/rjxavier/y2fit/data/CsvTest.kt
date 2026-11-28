package com.rjxavier.y2fit.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class CsvTest {
    @Test fun parseHandlesQuotesEscapesAndNewlines() {
        val rows = Csv.parse("a,b,c\r\n\"x,1\",\"say \"\"hi\"\"\",\"line1\nline2\"\n\n")
        assertEquals(listOf("a", "b", "c"), rows[0])
        assertEquals(listOf("x,1", "say \"hi\"", "line1\nline2"), rows[1])
        assertEquals(2, rows.size)
    }

    @Test fun parseKeepsEmptyFieldsAndLastRowWithoutNewline() {
        assertEquals(listOf(listOf("1", "", "3")), Csv.parse("1,,3"))
    }

    @Test fun escRoundTripsThroughParse() {
        val values = listOf("plain", "a,b", "quote \"q\"", "multi\nline")
        val line = values.joinToString(",") { Csv.esc(it) }
        assertEquals(values, Csv.parse(line).single())
    }

    @Test fun parseDateAcceptsIsoAndCommonFormats() {
        val d = LocalDate.of(2024, 3, 7).toEpochDay()
        assertEquals(d, Csv.parseDate("2024-03-07"))
        assertEquals(d, Csv.parseDate("2024-03-07 10:00:00"))
        assertEquals(d, Csv.parseDate("2024/03/07"))
        assertEquals(d, Csv.parseDate("07/03/2024"))
        assertEquals(d, Csv.parseDate("7/3/2024"))
        assertNull(Csv.parseDate("not a date"))
        assertNull(Csv.parseDate(""))
    }

    private fun s(kg: Double, reps: Int, day: Long = 1, note: String = "") =
        WorkoutSet(exerciseId = 1, epochDay = day, weightKg = kg, reps = reps, note = note)

    @Test fun dedupeMakesReimportANoOp() {
        val log = listOf(s(100.0, 5), s(100.0, 5), s(100.0, 5))
        val (fresh, dupes) = Csv.dedupe(log, log.map { it.copy() })
        assertEquals(0, fresh.size)
        assertEquals(3, dupes)
    }

    @Test fun dedupeMatchesByCountSoRepeatedSetsSurvive() {
        val existing = listOf(s(100.0, 5), s(100.0, 5))
        val incoming = listOf(s(100.0, 5), s(100.0, 5), s(100.0, 5), s(100.0, 5, day = 2))
        val (fresh, dupes) = Csv.dedupe(existing, incoming)
        assertEquals(2, dupes)
        assertEquals(listOf(s(100.0, 5), s(100.0, 5, day = 2)).map { it.epochDay }, fresh.map { it.epochDay })
    }

    @Test fun dedupeToleratesExportRounding() {
        // Stored 45.359237 kg is exported as "45.359".
        val (fresh, dupes) = Csv.dedupe(listOf(s(45.359237, 5)), listOf(s(45.359, 5)))
        assertEquals(0, fresh.size)
        assertEquals(1, dupes)
    }

    @Test fun dedupeTreatsDifferentNotesAsDifferentSets() {
        val (fresh, _) = Csv.dedupe(listOf(s(100.0, 5, note = "easy")), listOf(s(100.0, 5, note = "hard")))
        assertEquals(1, fresh.size)
    }
}
