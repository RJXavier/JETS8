package com.rjxavier.repcore.domain

import com.rjxavier.repcore.data.ExerciseType
import com.rjxavier.repcore.data.WorkoutSet

/** Epley estimated one-rep max. */
fun e1rm(weight: Double, reps: Int): Double = when {
    reps <= 0 || weight <= 0 -> 0.0
    reps == 1 -> weight
    else -> weight * (1 + reps / 30.0)
}

enum class Metric(val label: String) {
    EST_1RM("EST 1RM"),
    MAX_WEIGHT("MAX WEIGHT"),
    VOLUME("VOLUME"),
    TOTAL_REPS("TOTAL REPS"),
    MAX_REPS("MAX REPS"),
    DISTANCE("DISTANCE"),
    DURATION("TIME"),
    PACE("PACE");

    val lowerIsBetter: Boolean get() = this == PACE

    /** Aggregate a single session's sets into one value (stored units). */
    fun of(sets: List<WorkoutSet>): Double = when (this) {
        EST_1RM -> sets.maxOfOrNull { e1rm(it.weightKg, it.reps) } ?: 0.0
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
    }

    fun display(v: Double, u: Units): String = when (this) {
        EST_1RM, MAX_WEIGHT -> "${u.w(v).clean(1)} ${u.wUnit}"
        VOLUME -> "${compact(u.w(v))} ${u.wUnit}"
        DISTANCE -> "${u.d(v).clean(2)} ${u.dUnit}"
        DURATION -> fmtDuration(v.toInt())
        PACE -> fmtDuration(u.pace(v).toInt()) + "/" + u.dUnit
        TOTAL_REPS, MAX_REPS -> v.clean(0)
    }

    /** Short label for chart axes. */
    fun axis(v: Double, u: Units): String = when (this) {
        EST_1RM, MAX_WEIGHT -> u.w(v).clean(0)
        VOLUME -> compact(u.w(v))
        DISTANCE -> u.d(v).clean(1)
        DURATION -> fmtDuration(v.toInt())
        PACE -> fmtDuration(u.pace(v).toInt())
        TOTAL_REPS, MAX_REPS -> v.clean(0)
    }
}

fun metricsFor(type: ExerciseType): List<Metric> = when (type) {
    ExerciseType.WEIGHT_REPS -> listOf(Metric.EST_1RM, Metric.MAX_WEIGHT, Metric.VOLUME, Metric.TOTAL_REPS)
    ExerciseType.REPS -> listOf(Metric.MAX_REPS, Metric.TOTAL_REPS)
    ExerciseType.DISTANCE_TIME -> listOf(Metric.DISTANCE, Metric.DURATION, Metric.PACE)
    ExerciseType.TIME -> listOf(Metric.DURATION)
}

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

/** IDs of sets that beat every earlier set at the time they were logged. Input must be chronological. */
fun prSetIds(chronological: List<WorkoutSet>, type: ExerciseType): Set<Long> {
    val ids = HashSet<Long>()
    var best = 0.0
    for (s in chronological) {
        val k = prKey(s, type)
        if (k > best + 1e-9) {
            ids += s.id
            best = k
        }
    }
    return ids
}

data class Summary(
    val sessions: Int,
    val sets: Int,
    val reps: Int,
    val volume: Double,
    val maxWeight: Double,
    val best1rm: Double,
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
    best1rm = sets.maxOfOrNull { e1rm(it.weightKg, it.reps) } ?: 0.0,
    maxReps = sets.maxOfOrNull { it.reps } ?: 0,
    distance = sets.sumOf { it.distanceKm },
    duration = sets.sumOf { it.durationSec },
)

/** Heaviest weight lifted for at least N reps, N = 1..12. */
fun repMaxes(sets: List<WorkoutSet>): List<Pair<Int, WorkoutSet?>> =
    (1..12).map { n -> n to sets.filter { it.reps >= n && it.weightKg > 0 }.maxByOrNull { it.weightKg } }
