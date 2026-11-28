package com.rjxavier.y2fit.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Pure CSV helpers, kept free of Android types so they can be unit-tested. */
internal object Csv {

    fun esc(v: String): String =
        if (v.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + v.replace("\"", "\"\"") + "\"" else v

    private val altFormats = listOf("yyyy/MM/dd", "dd/MM/yyyy", "d/M/yyyy").map { DateTimeFormatter.ofPattern(it) }

    fun parseDate(s: String): Long? {
        val t = s.trim().take(10)
        if (t.isEmpty()) return null
        runCatching { return LocalDate.parse(t).toEpochDay() }
        for (f in altFormats) runCatching { return LocalDate.parse(t, f).toEpochDay() }
        return null
    }

    /** RFC-4180-ish parser: handles quoted fields, escaped quotes and newlines inside quotes. */
    fun parse(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') { sb.append('"'); i++ } else inQuotes = false
                } else sb.append(c)
            } else when (c) {
                '"' -> inQuotes = true
                ',' -> { row.add(sb.toString()); sb.clear() }
                '\r' -> {}
                '\n' -> { row.add(sb.toString()); sb.clear(); rows.add(row); row = mutableListOf() }
                else -> sb.append(c)
            }
            i++
        }
        if (sb.isNotEmpty() || row.isNotEmpty()) { row.add(sb.toString()); rows.add(row) }
        return rows.filter { r -> r.any { it.isNotBlank() } }
    }

    /**
     * Identity of a set for duplicate detection on import. Weight and distance are
     * rounded to 3 decimals because exports write them that way.
     */
    data class SetKey(
        val exerciseId: Long,
        val epochDay: Long,
        val weight: Long,
        val reps: Int,
        val distance: Long,
        val durationSec: Int,
        val note: String,
    )

    fun keyOf(s: WorkoutSet) = SetKey(
        s.exerciseId, s.epochDay, Math.round(s.weightKg * 1000), s.reps,
        Math.round(s.distanceKm * 1000), s.durationSec, s.note.trim(),
    )

    /**
     * Drops incoming sets that already exist. Matching is by count, so a file with
     * three identical 100kg × 5 sets on a day that already has two adds just one.
     * Returns the sets to insert and how many were duplicates.
     */
    fun dedupe(existing: List<WorkoutSet>, incoming: List<WorkoutSet>): Pair<List<WorkoutSet>, Int> {
        val counts = HashMap<SetKey, Int>()
        for (s in existing) counts.merge(keyOf(s), 1, Int::plus)
        var dupes = 0
        val keep = incoming.filter { s ->
            val k = keyOf(s)
            val n = counts[k] ?: 0
            if (n > 0) { counts[k] = n - 1; dupes++; false } else true
        }
        return keep to dupes
    }
}
