package com.rjxavier.y2fit.data

import android.content.Context
import android.net.Uri
import com.rjxavier.y2fit.domain.KG_TO_LB
import com.rjxavier.y2fit.domain.clean
import com.rjxavier.y2fit.domain.fmtHms
import com.rjxavier.y2fit.domain.parseHms
import java.time.LocalDate

/**
 * CSV backup/restore. The workout format uses common gym-log columns
 * (Date,Exercise,Category,Weight,Reps,Distance,Distance Unit,Time,Comment)
 * so exports from other apps that use them can be imported directly.
 */
class CsvIO(private val dao: GymDao) {

    suspend fun exportWorkouts(ctx: Context, uri: Uri): Int {
        val sets = dao.allSetsOnce()
        val exercises = dao.allExercisesOnce().associateBy { it.id }
        val cats = dao.allCategoriesOnce().associateBy { it.id }
        val names = dao.workoutDaysOnce().associate { it.epochDay to it.name }
        val out = ctx.contentResolver.openOutputStream(uri) ?: error("Cannot open file")
        out.bufferedWriter().use { w ->
            w.appendLine("Date,Exercise,Category,Weight (kgs),Reps,Distance,Distance Unit,Time,Comment,Workout Name")
            for (s in sets) {
                val e = exercises[s.exerciseId] ?: continue
                val row = listOf(
                    LocalDate.ofEpochDay(s.epochDay).toString(),
                    e.name,
                    cats[e.categoryId]?.name.orEmpty(),
                    if (s.weightKg > 0) s.weightKg.clean(3) else "",
                    if (s.reps > 0) s.reps.toString() else "",
                    if (s.distanceKm > 0) s.distanceKm.clean(3) else "",
                    if (s.distanceKm > 0) "km" else "",
                    if (s.durationSec > 0) fmtHms(s.durationSec) else "",
                    s.note,
                    names[s.epochDay].orEmpty(),
                )
                w.appendLine(row.joinToString(",") { Csv.esc(it) })
            }
        }
        return sets.size
    }

    suspend fun exportBody(ctx: Context, uri: Uri): Int {
        val list = dao.bodyWeightsOnce()
        val out = ctx.contentResolver.openOutputStream(uri) ?: error("Cannot open file")
        out.bufferedWriter().use { w ->
            w.appendLine("Date,Body Weight (kgs)")
            list.forEach { w.appendLine("${LocalDate.ofEpochDay(it.epochDay)},${it.weightKg.clean(3)}") }
        }
        return list.size
    }

    /** Imports already-read CSV text. Call inside a transaction so a failure leaves nothing behind. */
    suspend fun import(text: String): String {
        val rows = Csv.parse(text.removePrefix("﻿"))
        if (rows.size < 2) return "NOTHING TO IMPORT"
        val header = rows[0].map { it.trim().lowercase() }
        fun col(pred: (String) -> Boolean) = header.indexOfFirst(pred)
        val iDate = col { it.startsWith("date") }
        if (iDate < 0) error("No Date column found")

        // ---- Body weight file
        if (header.any { it.contains("body") }) {
            val iW = col { it.contains("body") }
            val lbs = header[iW].contains("lb")
            var n = 0
            for (r in rows.drop(1)) {
                val day = Csv.parseDate(r.getOrNull(iDate).orEmpty()) ?: continue
                val w = r.getOrNull(iW)?.trim()?.toDoubleOrNull() ?: continue
                dao.insertBody(BodyWeight(epochDay = day, weightKg = if (lbs) w / KG_TO_LB else w))
                n++
            }
            return "IMPORTED $n BODY WEIGHT ENTRIES"
        }

        // ---- Workout file
        val iEx = col { it.startsWith("exercise") }
        if (iEx < 0) error("No Exercise column found")
        val iCat = col { it.startsWith("category") }
        val iW = col { it.startsWith("weight") }
        val iReps = col { it.startsWith("reps") }
        val iDistUnit = col { it.startsWith("distance unit") }
        val iDist = col { it.startsWith("distance") && !it.contains("unit") }
        val iTime = col { it.startsWith("time") || it.startsWith("duration") }
        val iNote = col { it.startsWith("comment") || it.startsWith("note") }
        val iWorkout = col { it.startsWith("workout") }
        val dayNames = HashMap<Long, String>()
        val lbs = iW >= 0 && header[iW].contains("lb")

        val catCache = dao.allCategoriesOnce().associate { it.name.lowercase() to it.id }.toMutableMap()
        val exCache = dao.allExercisesOnce().associate { it.name.lowercase() to it.id }.toMutableMap()
        val out = mutableListOf<WorkoutSet>()
        var stamp = System.currentTimeMillis()
        var skipped = 0

        for (r in rows.drop(1)) {
            fun f(i: Int) = if (i >= 0) r.getOrNull(i)?.trim().orEmpty() else ""
            val day = Csv.parseDate(f(iDate))
            val name = f(iEx)
            if (day == null || name.isBlank()) { skipped++; continue }
            val w = f(iW).toDoubleOrNull() ?: 0.0
            val reps = f(iReps).toDoubleOrNull()?.toInt() ?: 0
            val unit = f(iDistUnit).lowercase()
            val dist = f(iDist).toDoubleOrNull() ?: 0.0
            val km = when {
                unit.startsWith("mi") -> dist * 1.609344
                unit == "m" || unit.startsWith("met") -> dist / 1000.0
                unit.startsWith("ft") -> dist * 0.0003048
                unit.startsWith("yd") -> dist * 0.0009144
                else -> dist
            }
            val dur = parseHms(f(iTime))

            val exId = exCache[name.lowercase()] ?: run {
                val catName = f(iCat).ifBlank { "Imported" }
                val catId = catCache[catName.lowercase()]
                    ?: dao.insertCategory(Category(name = catName)).also { catCache[catName.lowercase()] = it }
                val type = when {
                    w > 0 -> ExerciseType.WEIGHT_REPS
                    reps > 0 -> ExerciseType.REPS
                    km > 0 -> ExerciseType.DISTANCE_TIME
                    dur > 0 -> ExerciseType.TIME
                    else -> ExerciseType.WEIGHT_REPS
                }
                var id = dao.insertExercise(Exercise(name = name, categoryId = catId, type = type))
                if (id <= 0) id = dao.exerciseByName(name)?.id ?: -1
                id.also { exCache[name.lowercase()] = it }
            }
            if (exId <= 0) { skipped++; continue }
            f(iWorkout).takeIf { it.isNotBlank() }?.let { dayNames.putIfAbsent(day, it) }

            out += WorkoutSet(
                exerciseId = exId,
                epochDay = day,
                weightKg = if (lbs) w / KG_TO_LB else w,
                reps = reps,
                distanceKm = km,
                durationSec = dur,
                note = f(iNote),
                createdAt = stamp++,
            )
        }
        // Re-importing the same file must not double the log: drop sets that already exist.
        val (fresh, dupes) = Csv.dedupe(dao.allSetsOnce(), out)
        dao.insertSets(fresh)
        for ((d, n) in dayNames) if (dao.workoutDayOnce(d) == null) dao.upsertWorkoutDay(WorkoutDay(d, n))
        return "IMPORTED ${fresh.size} SETS" +
            (if (dupes > 0) " // $dupes ALREADY LOGGED" else "") +
            (if (skipped > 0) " // SKIPPED $skipped" else "")
    }
}
