package com.rjxavier.jets8.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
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

    @Test fun bodyFileRoundTripsWeight() {
        val weights = listOf(BodyWeight(epochDay = 100, weightKg = 80.5), BodyWeight(epochDay = 101, weightKg = 80.1))
        val lines = CsvIO.bodyLines(weights)
        assertEquals(listOf("Date,Body Weight (kgs)", "1970-04-11,80.5", "1970-04-12,80.1"), lines)
        val rows = Csv.parse(lines.joinToString("\n"))
        val w = CsvIO.parseBody(rows, rows[0].map { it.trim().lowercase() })
        assertEquals(weights.map { it.epochDay to it.weightKg }, w.map { it.epochDay to it.weightKg })
    }

    @Test fun tapeColumnsFromOlderExportsAreIgnored() {
        val rows = Csv.parse("Date,Body Weight (kgs),Waist (cm),Body Fat (%),Scan Source\n2026-01-05,80.5,84,15.4,DEXA\n2026-01-06,,83,,")
        val w = CsvIO.parseBody(rows, rows[0].map { it.trim().lowercase() })
        assertEquals(listOf(80.5), w.map { it.weightKg })
    }

    @Test fun oldBodyFileStillImports() {
        val rows = Csv.parse("Date,Body Weight (lbs)\n2024-03-07,176.4")
        val w = CsvIO.parseBody(rows, rows[0].map { it.trim().lowercase() })
        assertEquals(80.01, w.single().weightKg, 0.01)
    }

    @Test fun formulaCellsAreGuardedAndRoundTrip() {
        assertEquals("'=1+1", Csv.esc("=1+1"))
        assertEquals("'-felt heavy", Csv.esc("-felt heavy"))
        assertEquals("\"'@x,y\"", Csv.esc("@x,y"))
        assertEquals("plain", Csv.esc("plain"))
        val line = listOf("=HYPERLINK(1)", "+5", "ok", "'quoted").joinToString(",") { Csv.esc(it) }
        assertEquals(listOf(listOf("=HYPERLINK(1)", "+5", "ok", "'quoted")), Csv.parse(line))
    }

    @Test fun numbersMustBeFinite() {
        assertEquals(82.5, Csv.num(" 82.5 ")!!, 0.0)
        assertNull(Csv.num("NaN"))
        assertNull(Csv.num("Infinity"))
        assertNull(Csv.num("abc"))
    }

    @Test fun implausibleSetsAreRejected() {
        assertTrue(Csv.plausibleSet(100.0, 5, 0.0, 0))
        assertFalse(Csv.plausibleSet(-5.0, 5, 0.0, 0))
        assertFalse(Csv.plausibleSet(100.0, Int.MAX_VALUE, 0.0, 0))
        assertFalse(Csv.plausibleSet(0.0, 0, 5000.0, 0))
        assertFalse(Csv.plausibleSet(0.0, 0, 5.0, 200_000))
    }

    @Test fun previewSaysWhatTheFileHolds() {
        assertEquals("2 workout rows", CsvIO.preview("Date,Exercise,Weight\n2026-12-01,Squat,100\n2026-12-02,Squat,105\n"))
        assertEquals("1 body-weight row", CsvIO.preview("Date,Body Weight (kgs)\n2026-12-01,80\n"))
        assertEquals("1 routine row", CsvIO.preview("Routine,Exercise,Sets\nPush,Bench,3\n"))
        assertNull(CsvIO.preview("name,age\nbob,3\n"))
    }
}
