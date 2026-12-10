package com.rjxavier.jets8.domain

import com.rjxavier.jets8.data.ExerciseType
import com.rjxavier.jets8.data.WorkoutSet

/** Epley estimated one-rep max. Only used to rank sets for the ★; never shown. */
fun e1rm(weight: Double, reps: Int): Double = when {
    reps <= 0 || weight <= 0 -> 0.0
    reps == 1 -> weight
    else -> weight * (1 + reps / 30.0)
}

enum class Metric(val label: String) {
    MAX_WEIGHT("MAX WEIGHT"),
    VOLUME("VOLUME"),
    TOTAL_REPS("TOTAL REPS"),
    MAX_REPS("MAX REPS"),
    DISTANCE("DISTANCE"),
    DURATION("TIME"),
    PACE("PACE"),
    SPEED("SPEED"),
    CALORIES("KCAL"),
    INCLINE("INCLINE"),
    DAMPER("DAMPER");

    /** Only offered for an exercise once some of its sets have a value. */
    val optional: Boolean get() = this == INCLINE || this == DAMPER || this == SPEED

    val lowerIsBetter: Boolean get() = this == PACE

    /** Aggregate a single session's sets into one value (stored units). */
    fun of(sets: List<WorkoutSet>): Double = when (this) {
        MAX_WEIGHT -> sets.filter { it.reps > 0 }.maxOfOrNull { it.weightKg } ?: 0.0
        VOLUME -> sets.sumOf { it.weightKg * it.reps }
        TOTAL_REPS -> sets.sumOf { it.reps }.toDouble()
        MAX_REPS -> sets.maxOfOrNull { it.reps }?.toDouble() ?: 0.0
        DISTANCE -> sets.sumOf { it.distanceKm }
        DURATION -> sets.sumOf { it.durationSec }.toDouble()
        PACE -> {
            val d = sets.sumOf { it.distanceKm }
            val t = sets.sumOf { it.durationSec }
            if (d > 0 && t > 0) t / d else 0.0
        }
        SPEED -> sessionSpeed(sets)
        CALORIES -> sets.sumOf { it.calories }.toDouble()
        INCLINE -> sets.filter { it.incline > 0 }.map { it.incline }.average().takeIf { !it.isNaN() } ?: 0.0
        DAMPER -> sets.filter { it.damper > 0 }.map { it.damper }.average().takeIf { !it.isNaN() } ?: 0.0
    }

    fun display(v: Double, u: Units): String = when (this) {
        MAX_WEIGHT -> "${u.w(v).clean(1)} ${u.wUnit}"
        VOLUME -> "${compact(u.w(v))} ${u.wUnit}"
        DISTANCE -> "${u.d(v).clean(2)} ${u.dUnit}"
        DURATION -> fmtDuration(v.toInt())
        PACE -> fmtDuration(u.pace(v).toInt()) + "/" + u.dUnit
        TOTAL_REPS, MAX_REPS -> v.clean(0)
        CALORIES -> "${v.clean(0)} kcal"
        SPEED -> "${u.d(v).clean(1)} ${u.sUnit}"
        INCLINE -> "${v.clean(1)}%"
        DAMPER -> "damper ${v.clean(1)}"
    }

    /** The value without its unit, for headline numbers that show the unit underneath. */
    fun number(v: Double, u: Units): String = when (this) {
        MAX_WEIGHT -> u.w(v).clean(1)
        VOLUME -> compact(u.w(v))
        DISTANCE -> u.d(v).clean(2)
        DURATION -> fmtDuration(v.toInt())
        PACE -> fmtDuration(u.pace(v).toInt())
        TOTAL_REPS, MAX_REPS, CALORIES -> v.clean(0)
        SPEED -> u.d(v).clean(1)
        INCLINE, DAMPER -> v.clean(1)
    }

    fun unit(u: Units): String = when (this) {
        MAX_WEIGHT, VOLUME -> u.wUnit
        DISTANCE -> u.dUnit
        DURATION -> "time"
        PACE -> "per ${u.dUnit}"
        TOTAL_REPS, MAX_REPS -> "reps"
        CALORIES -> "kcal"
        SPEED -> "${u.sUnit}"
        INCLINE -> "% incline"
        DAMPER -> "damper"
    }

    /** Short label for chart axes. */
    fun axis(v: Double, u: Units): String = when (this) {
        MAX_WEIGHT -> u.w(v).clean(0)
        VOLUME -> compact(u.w(v))
        DISTANCE -> u.d(v).clean(1)
        DURATION -> fmtDuration(v.toInt())
        PACE -> fmtDuration(u.pace(v).toInt())
        TOTAL_REPS, MAX_REPS, CALORIES -> v.clean(0)
        SPEED -> u.d(v).clean(1)
        INCLINE, DAMPER -> v.clean(0)
    }
}

fun metricsFor(type: ExerciseType): List<Metric> = when (type) {
    ExerciseType.WEIGHT_REPS -> listOf(Metric.MAX_WEIGHT, Metric.VOLUME, Metric.TOTAL_REPS)
    ExerciseType.REPS -> listOf(Metric.MAX_REPS, Metric.TOTAL_REPS)
    ExerciseType.DISTANCE_TIME -> listOf(Metric.DISTANCE, Metric.DURATION, Metric.PACE, Metric.SPEED, Metric.CALORIES, Metric.INCLINE, Metric.DAMPER)
    ExerciseType.TIME -> listOf(Metric.DURATION, Metric.SPEED, Metric.CALORIES, Metric.INCLINE, Metric.DAMPER)
}

/** [metricsFor], leaving out incline and damper unless some of [sets] recorded them. */
fun metricsFor(type: ExerciseType, sets: List<WorkoutSet>): List<Metric> =
    metricsFor(type).filter { m -> !m.optional || m.of(sets) > 0 }

/** One value per training day, sorted by day, zero-days dropped. */
fun dailySeries(sets: List<WorkoutSet>, metric: Metric): List<Pair<Long, Double>> =
    sets.groupBy { it.epochDay }
        .toSortedMap()
        .map { (day, s) -> day to metric.of(s) }
        .filter { it.second > 0 }

fun bestOf(points: List<Pair<Long, Double>>, metric: Metric): Double? =
    if (metric.lowerIsBetter) points.minOfOrNull { it.second } else points.maxOfOrNull { it.second }

/** The value a set is ranked by when deciding personal records. */
fun prKey(s: WorkoutSet, type: ExerciseType): Double = when (type) {
    ExerciseType.WEIGHT_REPS -> e1rm(s.weightKg, s.reps)
    ExerciseType.REPS -> s.reps.toDouble()
    ExerciseType.DISTANCE_TIME -> s.distanceKm
    ExerciseType.TIME -> s.durationSec.toDouble()
}

/**
 * The single all-time best set for one exercise (the earliest one, if several tie), or null if
 * nothing scores above zero. Input must be chronological. This is the set that gets the ★.
 */
fun bestSetId(chronological: List<WorkoutSet>, type: ExerciseType): Long? {
    var bestId: Long? = null
    var best = 0.0
    for (s in chronological) {
        val k = prKey(s, type)
        if (k > best + 1e-9) {
            bestId = s.id
            best = k
        }
    }
    return bestId
}

/** Body-mass index from kilograms and centimetres, or null if either is missing. */
fun bmi(weightKg: Double, heightCm: Double): Double? =
    if (weightKg <= 0 || heightCm <= 0) null else weightKg / ((heightCm / 100) * (heightCm / 100))

/** WHO adult BMI bands. */
fun bmiCategory(bmi: Double): String = when {
    bmi < 18.5 -> "UNDERWEIGHT"
    bmi < 25.0 -> "HEALTHY"
    bmi < 30.0 -> "OVERWEIGHT"
    else -> "OBESE"
}

data class Summary(
    val sessions: Int,
    val sets: Int,
    val reps: Int,
    val volume: Double,
    val maxWeight: Double,
    val maxReps: Int,
    val distance: Double,
    val duration: Int,
)

fun summarize(sets: List<WorkoutSet>) = Summary(
    sessions = sets.map { it.epochDay }.distinct().size,
    sets = sets.size,
    reps = sets.sumOf { it.reps },
    volume = sets.sumOf { it.weightKg * it.reps },
    maxWeight = sets.filter { it.reps > 0 }.maxOfOrNull { it.weightKg } ?: 0.0,
    maxReps = sets.maxOfOrNull { it.reps } ?: 0,
    distance = sets.sumOf { it.distanceKm },
    duration = sets.sumOf { it.durationSec },
)

/** Heaviest weight lifted for at least N reps, N = 1..12. */
fun repMaxes(sets: List<WorkoutSet>): List<Pair<Int, WorkoutSet?>> =
    (1..12).map { n -> n to sets.filter { it.reps >= n && it.weightKg > 0 }.maxByOrNull { it.weightKg } }

/** Measured by distance or time rather than reps. */
val ExerciseType.isTimed: Boolean get() = this == ExerciseType.DISTANCE_TIME || this == ExerciseType.TIME

/**
 * Cardio: anything measured by distance, or by time in a cardio category. A plank is timed
 * but isn't cardio, so it keeps its rest timer and gets no calorie or heart-rate inputs.
 */
fun isCardio(type: ExerciseType, categoryName: String?): Boolean =
    type == ExerciseType.DISTANCE_TIME || (type == ExerciseType.TIME && categoryName?.contains("cardio", ignoreCase = true) == true)

// ───────────────────────── progression

/** What to aim for next time. Weight in kg, distance in km. */
data class Suggestion(
    val weightKg: Double = 0.0,
    val reps: Int = 0,
    val distanceKm: Double = 0.0,
    val durationSec: Int = 0,
)

/**
 * Double progression from the last session's sets. Weight × reps: the target is [targetReps] up
 * to [maxReps] (the routine's range), or else the first top set's reps. Once every set at the top
 * weight reaches the top of the range, add [stepKg] and start again at the bottom; otherwise
 * stay and add a rep. Reps only: one more than the best set. Distance + time: the
 * same distance a little faster. Time only: a little longer. Null when there's nothing to go on.
 */
fun suggestNext(last: List<WorkoutSet>, type: ExerciseType, stepKg: Double, targetReps: Int? = null, maxReps: Int? = null): Suggestion? {
    if (last.isEmpty()) return null
    return when (type) {
        ExerciseType.WEIGHT_REPS -> {
            val top = last.filter { it.reps > 0 }.maxOfOrNull { it.weightKg }?.takeIf { it > 0 } ?: return null
            val atTop = last.filter { it.reps > 0 && kotlin.math.abs(it.weightKg - top) < 1e-6 }
            val bottom = targetReps?.takeIf { it > 0 } ?: atTop.first().reps
            val high = maxReps?.takeIf { it > bottom } ?: bottom
            val repsDone = atTop.map { it.reps }
            if (repsDone.all { it >= high }) {
                Suggestion(weightKg = top + stepKg, reps = bottom)
            } else {
                Suggestion(weightKg = top, reps = minOf(repsDone.min() + 1, high))
            }
        }
        ExerciseType.REPS -> {
            val best = last.maxOf { it.reps }.takeIf { it > 0 } ?: return null
            Suggestion(reps = best + 1)
        }
        ExerciseType.DISTANCE_TIME -> {
            val d = last.sumOf { it.distanceKm }
            val t = last.sumOf { it.durationSec }
            when {
                d > 0 && t > 0 -> Suggestion(distanceKm = d, durationSec = (t * 0.98).toInt())
                d > 0 -> Suggestion(distanceKm = d * 1.05)
                t > 0 -> Suggestion(durationSec = (t * 1.05).toInt())
                else -> null
            }
        }
        ExerciseType.TIME -> {
            val t = last.maxOf { it.durationSec }.takeIf { it > 0 } ?: return null
            Suggestion(durationSec = t + maxOf(5, t / 20))
        }
    }
}
