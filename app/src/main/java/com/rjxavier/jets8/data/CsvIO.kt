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

    companion object {
        /** What a file holds, said before importing it: "312 workout rows". Null if it isn't one of ours. */
        fun preview(text: String): String? {
            val rows = Csv.parse(text.removePrefix("\uFEFF"))
            if (rows.size < 2) return null
            val header = rows[0].map { it.trim().lowercase() }
            val n = rows.size - 1
            val kind = when {
                header.none { it.startsWith("date") } && header.any { it.startsWith("routine") } -> "routine row"
                header.none { it.startsWith("date") } -> return null
                header.any { it.contains("body") } -> "body-weight row"
                header.any { it.startsWith("exercise") } -> "workout row"
                else -> return null
            }
            return "$n $kind" + if (n == 1) "" else "s"
        }

        /** The body file: header, then one row per weigh-in. */
        fun bodyLines(weights: List<BodyWeight>): List<String> =
            listOf("Date,Body Weight (kgs)") + weights.sortedBy { it.epochDay }.map { "${LocalDate.ofEpochDay(it.epochDay)},${it.weightKg.clean(3)}" }

        /**
         * Reads a body file: date and weight, found by name; an lb header is converted. Other
         * columns (tape and body fat from older exports) are ignored.
         */
        fun parseBody(rows: List<List<String>>, header: List<String>): List<BodyWeight> {
            fun col(pred: (String) -> Boolean) = header.indexOfFirst(pred)
            val iDate = col { it.startsWith("date") }
            val iW = col { it.contains("body") && !it.contains("fat") }
            return rows.drop(1).mapNotNull { r ->
                val day = Csv.parseDate(r.getOrNull(iDate).orEmpty()) ?: return@mapNotNull null
                val w = Csv.num(r.getOrNull(iW).orEmpty()) ?: return@mapNotNull null
                val kg = if (header[iW].contains("lb")) w / KG_TO_LB else w
                // Same bounds as the weigh-in check: anything outside is a typo or a broken file.
                if (kg !in 20.0..500.0) return@mapNotNull null
                BodyWeight(epochDay = day, weightKg = kg)
            }
        }
    }

    suspend fun exportWorkouts(ctx: Context, uri: Uri): Int {
        val sets = dao.allSetsOnce()
        val exercises = dao.allExercisesOnce().associateBy { it.id }
        val cats = dao.allCategoriesOnce().associateBy { it.id }
        val names = dao.workoutDaysOnce().filter { it.name.isNotBlank() }.associate { it.epochDay to it.name }
        val out = ctx.contentResolver.openOutputStream(uri) ?: error("Cannot open file")
        out.bufferedWriter().use { w ->
            w.appendLine("Date,Exercise,Category,Weight (kgs),Reps,Distance,Distance Unit,Time,Comment,Workout Name,Calories,Speed (km/h),Incline,Damper,Warm-up")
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
                    if (s.warmup) "yes" else "",
                )
                w.appendLine(row.joinToString(",") { Csv.esc(it) })
            }
        }
        return sets.size
    }

    /** Body weight, one row per day. Returns rows written. */
    suspend fun exportBody(ctx: Context, uri: Uri): Int {
        val lines = bodyLines(dao.bodyWeightsOnce())
        val out = ctx.contentResolver.openOutputStream(uri) ?: error("Cannot open file")
        out.bufferedWriter().use { w -> lines.forEach { w.appendLine(it) } }
        return lines.size - 1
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
            .groupBy { it[iR].trim().take(Csv.MAX_NAME) }
        var added = 0
        var skipped = 0
        for ((name, list) in groups) {
            if (name.lowercase() in taken) { skipped++; continue }
            val rid = dao.insertRoutine(Routine(name = name))
            val items = list.mapIndexedNotNull { pos, r ->
                fun f(i: Int) = if (i >= 0) r.getOrNull(i)?.trim().orEmpty() else ""
                val exId = lookup.id(f(iEx).take(Csv.MAX_NAME), f(iCat).take(Csv.MAX_NAME), ExerciseType.WEIGHT_REPS).takeIf { it > 0 } ?: return@mapIndexedNotNull null
                val reps = f(iReps).toIntOrNull()?.coerceIn(0, 1000) ?: 8
                RoutineItem(
                    routineId = rid, exerciseId = exId, position = pos,
                    sets = f(iSets).toIntOrNull()?.coerceIn(1, 20) ?: 3, reps = reps,
                    maxReps = f(iMax).toIntOrNull()?.takeIf { it > reps }?.coerceAtMost(1000) ?: 0,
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

        // ---- Body file
        if (header.any { it.contains("body") }) {
            val weights = parseBody(rows, header)
            weights.forEach { dao.insertBody(it) }
            return "IMPORTED ${weights.size} BODY WEIGHT ENTRIES"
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
        val iWarm = col { it.startsWith("warm") }
        val dayNames = HashMap<Long, String>()
        val lbs = iW >= 0 && header[iW].contains("lb")

        val lookup = ExerciseLookup(dao)
        val out = mutableListOf<WorkoutSet>()
        var stamp = System.currentTimeMillis()
        var skipped = 0

        for (r in rows.drop(1)) {
            fun f(i: Int) = if (i >= 0) r.getOrNull(i)?.trim().orEmpty() else ""
            val day = Csv.parseDate(f(iDate))
            val name = f(iEx).take(Csv.MAX_NAME)
            if (day == null || name.isBlank()) { skipped++; continue }
            // Blank means 0; anything else must be a real number, or the row is skipped.
            fun n(i: Int): Double? = f(i).let { if (it.isEmpty()) 0.0 else Csv.num(it) }
            val w = n(iW)
            val repsD = n(iReps)
            val dist = n(iDist)
            if (w == null || repsD == null || dist == null) { skipped++; continue }
            val reps = repsD.toInt()
            val unit = f(iDistUnit).lowercase()
            val km = when {
                unit.startsWith("mi") -> dist * 1.609344
                unit == "m" || unit.startsWith("met") -> dist / 1000.0
                unit.startsWith("ft") -> dist * 0.0003048
                unit.startsWith("yd") -> dist * 0.0009144
                else -> dist
            }
            val dur = parseHms(f(iTime))
            val kg = if (lbs) w / KG_TO_LB else w
            if (!Csv.plausibleSet(kg, reps, km, dur)) { skipped++; continue }

            val type = when {
                w > 0 -> ExerciseType.WEIGHT_REPS
                reps > 0 -> ExerciseType.REPS
                km > 0 -> ExerciseType.DISTANCE_TIME
                dur > 0 -> ExerciseType.TIME
                else -> ExerciseType.WEIGHT_REPS
            }
            val exId = lookup.id(name, f(iCat).take(Csv.MAX_NAME), type)
            if (exId <= 0) { skipped++; continue }
            f(iWorkout).take(Csv.MAX_NAME).takeIf { it.isNotBlank() }?.let { dayNames.putIfAbsent(day, it) }

            out += WorkoutSet(
                exerciseId = exId,
                epochDay = day,
                weightKg = kg,
                reps = reps,
                distanceKm = km,
                durationSec = dur,
                note = f(iNote).take(Csv.MAX_NOTE),
                createdAt = stamp++,
                calories = Csv.num(f(iCal))?.toInt()?.coerceIn(0, 20_000) ?: 0,
                speed = Csv.num(f(iSpeed))?.coerceIn(0.0, 100.0) ?: 0.0,
                incline = Csv.num(f(iIncline))?.coerceIn(0.0, 40.0) ?: 0.0,
                damper = Csv.num(f(iDamper))?.toInt()?.coerceIn(0, 10) ?: 0,
                warmup = f(iWarm).lowercase().let { it == "yes" || it == "true" || it == "1" || it == "w" },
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
