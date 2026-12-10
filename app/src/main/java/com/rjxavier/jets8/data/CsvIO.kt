package com.rjxavier.jets8.data

import android.content.Context
import android.net.Uri
import com.rjxavier.jets8.domain.KG_TO_LB
import com.rjxavier.jets8.domain.clean
import com.rjxavier.jets8.domain.fmtHms
import com.rjxavier.jets8.domain.parseHms
import java.time.LocalDate

/**
 * CSV backup/restore. The workout format uses common gym-log columns
 * (Date,Exercise,Category,Weight,Reps,Distance,Distance Unit,Time,Comment)
 * so exports from other apps that use them can be imported directly. Routines have their own
 * file (Routine,Exercise,Category,Sets,Reps,Max Reps).
 */
class CsvIO(private val dao: GymDao) {

    suspend fun exportWorkouts(ctx: Context, uri: Uri): Int {
        val sets = dao.allSetsOnce()
        val exercises = dao.allExercisesOnce().associateBy { it.id }
        val cats = dao.allCategoriesOnce().associateBy { it.id }
        val names = dao.workoutDaysOnce().filter { it.name.isNotBlank() }.associate { it.epochDay to it.name }
        val out = ctx.contentResolver.openOutputStream(uri) ?: error("Cannot open file")
        out.bufferedWriter().use { w ->
            w.appendLine("Date,Exercise,Category,Weight (kgs),Reps,Distance,Distance Unit,Time,Comment,Workout Name,Calories,Speed (km/h),Incline,Damper")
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
                    if (s.calories > 0) s.calories.toString() else "",
                    if (s.speed > 0) s.speed.clean(2) else "",
                    if (s.incline > 0) s.incline.clean(1) else "",
                    if (s.damper > 0) s.damper.toString() else "",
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

    /** One row per routine exercise, in order. Import reads it back as new routines. */
    suspend fun exportRoutines(ctx: Context, uri: Uri): Int {
        val routines = dao.routinesOnce()
        val items = dao.allRoutineItemsOnce().groupBy { it.routineId }
        val exercises = dao.allExercisesOnce().associateBy { it.id }
        val cats = dao.allCategoriesOnce().associateBy { it.id }
        val written = HashSet<Long>()
        val out = ctx.contentResolver.openOutputStream(uri) ?: error("Cannot open file")
        out.bufferedWriter().use { w ->
            w.appendLine("Routine,Exercise,Category,Sets,Reps,Max Reps")
            for (r in routines) for (i in items[r.id].orEmpty()) {
                val e = exercises[i.exerciseId] ?: continue
                written += r.id
                val row = listOf(r.name, e.name, cats[e.categoryId]?.name.orEmpty(), i.sets.toString(), i.reps.toString(), if (i.maxReps > i.reps) i.maxReps.toString() else "")
                w.appendLine(row.joinToString(",") { Csv.esc(it) })
            }
        }
        // Routines with no exercises have no rows, so they aren't counted as exported.
        return written.size
    }

    /** Finds exercises by name (any case), creating them, and their category, when missing. */
    private class ExerciseLookup(private val dao: GymDao) {
        private var cats: MutableMap<String, Long>? = null
        private var exs: MutableMap<String, Long>? = null

        suspend fun id(name: String, category: String, type: ExerciseType): Long {
            val ex = exs ?: dao.allExercisesOnce().associate { it.name.lowercase() to it.id }.toMutableMap().also { exs = it }
            ex[name.lowercase()]?.let { return it }
            val cs = cats ?: dao.allCategoriesOnce().associate { it.name.lowercase() to it.id }.toMutableMap().also { cats = it }
            val catName = category.ifBlank { "Imported" }
            val catId = cs[catName.lowercase()] ?: dao.insertCategory(Category(name = catName)).also { cs[catName.lowercase()] = it }
            var id = dao.insertExercise(Exercise(name = name, categoryId = catId, type = type))
            if (id <= 0) id = dao.exerciseByName(name)?.id ?: -1
            return id.also { ex[name.lowercase()] = it }
        }
    }

    /** Adds the routines in a routines file. A routine whose name is already taken is left alone. */
    private suspend fun importRoutines(rows: List<List<String>>, header: List<String>): String {
        fun col(pred: (String) -> Boolean) = header.indexOfFirst(pred)
        val iR = col { it.startsWith("routine") }
        val iEx = col { it.startsWith("exercise") }
        if (iEx < 0) error("No Exercise column found")
        val iCat = col { it.startsWith("category") }
        val iSets = col { it.startsWith("sets") }
        val iReps = col { it.startsWith("reps") }
        val iMax = col { it.startsWith("max") }
        val taken = dao.routinesOnce().map { it.name.lowercase() }.toHashSet()
        val lookup = ExerciseLookup(dao)
        val groups = rows.drop(1).filter { it.getOrNull(iR)?.isNotBlank() == true && it.getOrNull(iEx)?.isNotBlank() == true }
            .groupBy { it[iR].trim() }
        var added = 0
        var skipped = 0
        for ((name, list) in groups) {
            if (name.lowercase() in taken) { skipped++; continue }
            val rid = dao.insertRoutine(Routine(name = name))
            val items = list.mapIndexedNotNull { pos, r ->
                fun f(i: Int) = if (i >= 0) r.getOrNull(i)?.trim().orEmpty() else ""
                val exId = lookup.id(f(iEx), f(iCat), ExerciseType.WEIGHT_REPS).takeIf { it > 0 } ?: return@mapIndexedNotNull null
                val reps = f(iReps).toIntOrNull()?.coerceAtLeast(0) ?: 8
                RoutineItem(
                    routineId = rid, exerciseId = exId, position = pos,
                    sets = f(iSets).toIntOrNull()?.coerceIn(1, 20) ?: 3, reps = reps,
                    maxReps = f(iMax).toIntOrNull()?.takeIf { it > reps } ?: 0,
                )
            }
            dao.insertRoutineItems(items)
            taken += name.lowercase()
            added++
        }
        return "IMPORTED $added ROUTINES" + if (skipped > 0) " // $skipped NAMES ALREADY TAKEN" else ""
    }

    /** Imports already-read CSV text. Call inside a transaction so a failure leaves nothing behind. */
    suspend fun import(text: String): String {
        val rows = Csv.parse(text.removePrefix("\uFEFF"))
        if (rows.size < 2) return "NOTHING TO IMPORT"
        val header = rows[0].map { it.trim().lowercase() }
        fun col(pred: (String) -> Boolean) = header.indexOfFirst(pred)
        val iDate = col { it.startsWith("date") }
        if (iDate < 0 && header.any { it.startsWith("routine") }) return importRoutines(rows, header)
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
        val iCal = col { it.startsWith("calor") || it == "kcal" }
        val iSpeed = col { it.startsWith("speed") }
        val iIncline = col { it.startsWith("incline") }
        val iDamper = col { it.startsWith("damper") }
        val dayNames = HashMap<Long, String>()
        val lbs = iW >= 0 && header[iW].contains("lb")

        val lookup = ExerciseLookup(dao)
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

            val type = when {
                w > 0 -> ExerciseType.WEIGHT_REPS
                reps > 0 -> ExerciseType.REPS
                km > 0 -> ExerciseType.DISTANCE_TIME
                dur > 0 -> ExerciseType.TIME
                else -> ExerciseType.WEIGHT_REPS
            }
            val exId = lookup.id(name, f(iCat), type)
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
                calories = f(iCal).toDoubleOrNull()?.toInt()?.coerceAtLeast(0) ?: 0,
                speed = f(iSpeed).toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0,
                incline = f(iIncline).toDoubleOrNull()?.coerceIn(0.0, 40.0) ?: 0.0,
                damper = f(iDamper).toDoubleOrNull()?.toInt()?.coerceIn(0, 10) ?: 0,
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
