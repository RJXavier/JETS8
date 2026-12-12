package com.rjxavier.jets8.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Pure CSV helpers, kept free of Android types so they can be unit-tested. */
internal object Csv {

    /** Largest file import reads, and the longest name or note it keeps. */
    const val MAX_FILE_CHARS = 10_000_000
    const val MAX_NAME = 100
    const val MAX_NOTE = 500

    // A cell starting with one of these runs as a formula in Excel or Sheets.
    private const val FORMULA_START = "=+-@\t\r"

    fun esc(v: String): String {
        // A leading ' makes a spreadsheet show the text instead of running it; import strips it again.
        val safe = if (v.isNotEmpty() && v[0] in FORMULA_START) "'$v" else v
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }

    /** Undoes [esc]'s formula guard on a parsed cell. */
    private fun unguard(v: String): String = if (v.length > 1 && v[0] == '\'' && v[1] in FORMULA_START) v.substring(1) else v

    /**
     * Whether an imported set is something a person could have done: no negatives, and under
     * 1000 kg, 1000 reps, 1000 km and a day. Outside that it's a broken file, not a workout.
     */
    fun plausibleSet(kg: Double, reps: Int, km: Double, sec: Int): Boolean =
        kg in 0.0..1000.0 && reps in 0..1000 && km in 0.0..1000.0 && sec in 0..86_400

    /** A plain finite number, or null: "NaN", "Infinity" and junk are not numbers here. */
    fun num(s: String): Double? = s.trim().toDoubleOrNull()?.takeIf { it.isFinite() }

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
                ',' -> { row.add(unguard(sb.toString())); sb.clear() }
                '\r' -> {}
                '\n' -> { row.add(unguard(sb.toString())); sb.clear(); rows.add(row); row = mutableListOf() }
                else -> sb.append(c)
            }
            i++
        }
        if (sb.isNotEmpty() || row.isNotEmpty()) { row.add(unguard(sb.toString())); rows.add(row) }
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
