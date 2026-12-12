package com.rjxavier.jets8.domain

import com.rjxavier.jets8.data.ExerciseType
import com.rjxavier.jets8.data.WorkoutSet

/** Epley estimated one-rep max: ranks sets for the ★ and drives the EST. 1RM chart. */
fun e1rm(weight: Double, reps: Int): Double = when {
    reps <= 0 || weight <= 0 -> 0.0
    reps == 1 -> weight
    else -> weight * (1 + reps / 30.0)
}

enum class Metric(val label: String) {
    EST_1RM("EST. 1RM"),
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
        SPEED -> sessionSpeed(sets)
        CALORIES -> sets.sumOf { it.calories }.toDouble()
        INCLINE -> sets.filter { it.incline > 0 }.map { it.incline }.average().takeIf { !it.isNaN() } ?: 0.0
        DAMPER -> sets.filter { it.damper > 0 }.map { it.damper }.average().takeIf { !it.isNaN() } ?: 0.0
    }

    fun display(v: Double, u: Units): String = when (this) {
        EST_1RM -> "${u.w(v).clean(1)} ${u.wUnit}"
        MAX_WEIGHT -> "${u.w(v).clean()} ${u.wUnit}"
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
        EST_1RM -> u.w(v).clean(1)
        MAX_WEIGHT -> u.w(v).clean()
        VOLUME -> compact(u.w(v))
        DISTANCE -> u.d(v).clean(2)
        DURATION -> fmtDuration(v.toInt())
        PACE -> fmtDuration(u.pace(v).toInt())
        TOTAL_REPS, MAX_REPS, CALORIES -> v.clean(0)
        SPEED -> u.d(v).clean(1)
        INCLINE, DAMPER -> v.clean(1)
    }

    fun unit(u: Units): String = when (this) {
        EST_1RM, MAX_WEIGHT, VOLUME -> u.wUnit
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
        EST_1RM, MAX_WEIGHT -> u.w(v).clean(0)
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
    ExerciseType.WEIGHT_REPS -> listOf(Metric.EST_1RM, Metric.MAX_WEIGHT, Metric.VOLUME, Metric.TOTAL_REPS)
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

/**
 * Height-corrected BMI (Trefethen, Oxford 2013): 1.3 × kg ÷ m^2.5. Classic BMI (kg ÷ m²) scores
 * tall people too heavy and short people too light, because bodies don't scale with height
 * squared. The 1.3 keeps the same bands, and at 1.70 m the two agree to within 0.1.
 * Null if weight or height is missing.
 */
fun bmi(weightKg: Double, heightCm: Double): Double? =
    if (weightKg <= 0 || heightCm <= 0) null else 1.3 * weightKg / Math.pow(heightCm / 100, 2.5)

/** Classic BMI, kg ÷ m², shown alongside for comparison with other apps and charts. */
fun classicBmi(weightKg: Double, heightCm: Double): Double? =
    if (weightKg <= 0 || heightCm <= 0) null else weightKg / ((heightCm / 100) * (heightCm / 100))

/** The weights (kg) that give a BMI of 18.5 to 25 at [heightCm]. */
fun healthyRange(heightCm: Double): Pair<Double, Double> = (Math.pow(heightCm / 100, 2.5) / 1.3).let { k -> 18.5 * k to 25.0 * k }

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

/** One rep max cell: the weight for [reps] reps, measured or [estimated] from the best set. */
data class RepMax(val reps: Int, val weightKg: Double, val estimated: Boolean)

/**
 * 1RM up to the most reps done (12 at most). A rep count you've actually done shows the heaviest
 * weight for at least that many reps; one you haven't is estimated from your best set (Epley),
 * never less than what you've already lifted for more reps.
 */
fun repMaxes(sets: List<WorkoutSet>): List<RepMax> {
    val lifts = sets.filter { it.reps > 0 && it.weightKg > 0 }
    if (lifts.isEmpty()) return emptyList()
    val done = lifts.mapTo(HashSet()) { it.reps }
    val best = lifts.maxOf { e1rm(it.weightKg, it.reps) }
    return (1..minOf(12, lifts.maxOf { it.reps })).map { n ->
        val floor = lifts.filter { it.reps >= n }.maxOf { it.weightKg }
        if (n in done) RepMax(n, floor, false) else RepMax(n, maxOf(floor, if (n == 1) best else best / (1 + n / 30.0)), true)
    }
}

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

// ───────────────────────── strength over time

/**
 * Sets with a believable pace: distance and time, and slower than 1:00 per km (60 km/h), so a
 * mistyped time can't drag a pace average to 0:50 /km.
 */
fun List<WorkoutSet>.paced(): List<WorkoutSet> = filter { it.distanceKm > 0 && it.durationSec > 0 && !it.tooFast() }

/** Faster than 1:00 per km (60 km/h): a mistyped time, not a real effort. */
fun WorkoutSet.tooFast(): Boolean = distanceKm > 0 && durationSec > 0 && durationSec / distanceKm < 60

// ───────────────────────── sanity checks before saving

/**
 * Why a set about to be saved looks like a typo, or null if it looks fine. [history] is the
 * exercise's other working sets, oldest first. The user can still save it; this only asks.
 */
fun setWarning(s: WorkoutSet, type: ExerciseType, history: List<WorkoutSet>, u: Units): String? {
    // Full plate precision, so 71.25 doesn't read as 71.3.
    fun w(kg: Double) = "${u.w(kg).clean()} ${u.wUnit}"
    fun d(km: Double) = "${u.d(km).clean(2)} ${u.dUnit}"
    when (type) {
        ExerciseType.WEIGHT_REPS -> {
            if (s.reps > 50) return "${s.reps} reps is a lot for one set."
            if (s.weightKg > 500) return "${w(s.weightKg)} is more than any lift on record."
            val past = history.filter { !it.warmup && it.id != s.id }
            val top = past.maxOfOrNull { it.weightKg } ?: 0.0
            if (top >= 10 && s.weightKg > top * 1.5 && s.weightKg - top >= 10) return "${w(s.weightKg)} is far above your heaviest set (${w(top)})."
            val lastDay = past.lastOrNull()?.epochDay
            val lastTop = past.filter { it.epochDay == lastDay }.maxOfOrNull { it.weightKg } ?: 0.0
            if (!s.warmup && lastTop >= 10 && s.weightKg < lastTop * 0.4) {
                return if (s.weightKg <= 0) "No weight entered. Your last top set was ${w(lastTop)}."
                else "${w(s.weightKg)} is far below your last top set (${w(lastTop)})."
            }
        }
        ExerciseType.REPS -> if (s.reps > 200) return "${s.reps} reps is a lot for one set."
        ExerciseType.DISTANCE_TIME -> {
            if (s.tooFast()) {
                val perHour = u.d(s.distanceKm) / (s.durationSec / 3600.0)
                return "${d(s.distanceKm)} in ${fmtDuration(s.durationSec)} is ${perHour.clean(0)} ${u.dUnit}/h."
            }
            if (s.distanceKm > 200) return "${d(s.distanceKm)} is a very long way for one set."
            if (s.durationSec > 6 * 3600) return "${fmtDuration(s.durationSec)} is over six hours."
        }
        ExerciseType.TIME -> if (s.durationSec > 6 * 3600) return "${fmtDuration(s.durationSec)} is over six hours."
    }
    return null
}

/** Why a weigh-in looks like a typo, or null: off the scale, or far from the trend around that day. */
fun weighInWarning(kg: Double, trendKg: Double?, u: Units): String? {
    fun w(v: Double) = "${u.w(v).clean(1)} ${u.wUnit}"
    if (kg < 25 || kg > 300) return "${w(kg)} looks off for a body weight."
    if (trendKg != null && kotlin.math.abs(kg - trendKg) > 5) return "${w(kg)} is ${w(kotlin.math.abs(kg - trendKg))} from your trend (${w(trendKg)})."
    return null
}

/** One lift's best estimated 1RM in its first session of a period, and its best over the period. */
data class LiftGain(val exerciseId: Long, val fromKg: Double, val toKg: Double) {
    val ratio: Double get() = if (fromKg > 0) toKg / fromKg - 1 else 0.0
}

/** Estimated-1RM gains per weighted lift across [sets] (needs two sessions or more), biggest first. */
fun e1rmGains(sets: List<WorkoutSet>): List<LiftGain> =
    sets.filter { it.reps > 0 && it.weightKg > 0 }.groupBy { it.exerciseId }.mapNotNull { (id, s) ->
        val firstDay = s.minOf { it.epochDay }
        if (s.all { it.epochDay == firstDay }) return@mapNotNull null
        LiftGain(id, s.filter { it.epochDay == firstDay }.maxOf { e1rm(it.weightKg, it.reps) }, s.maxOf { e1rm(it.weightKg, it.reps) })
    }.sortedByDescending { it.ratio }

/** Body weight on [day]: the last weigh-in on or before it, else the first one after. */
fun weightOn(day: Long, weighIns: List<Pair<Long, Double>>): Double? =
    weighIns.lastOrNull { it.first <= day }?.second ?: weighIns.firstOrNull()?.second
