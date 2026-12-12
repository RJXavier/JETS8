package com.rjxavier.jets8.domain

import com.rjxavier.jets8.data.ExerciseType
import com.rjxavier.jets8.data.WorkoutSet
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

const val KG_TO_LB = 2.2046226218
const val KM_TO_MI = 0.621371192

/**
 * Display-unit conversion. Storage is always metric. Weight ([lb]), distance and speed ([mi])
 * and height ([inch]) are chosen separately in Settings.
 */
class Units(val lb: Boolean, val mi: Boolean, val inch: Boolean) {
    /** All metric or all imperial. */
    constructor(imperial: Boolean) : this(imperial, imperial, imperial)

    val wUnit: String get() = if (lb) "lb" else "kg"
    val dUnit: String get() = if (mi) "mi" else "km"
    val sUnit: String get() = if (mi) "mph" else "km/h"
    fun w(kg: Double): Double = if (lb) kg * KG_TO_LB else kg
    fun toKg(v: Double): Double = if (lb) v / KG_TO_LB else v
    fun d(km: Double): Double = if (mi) km * KM_TO_MI else km
    fun toKm(v: Double): Double = if (mi) v / KM_TO_MI else v
    /** sec per km -> sec per display unit */
    fun pace(secPerKm: Double): Double = if (mi) secPerKm / KM_TO_MI else secPerKm
}

fun Double.clean(maxDecimals: Int = 2): String {
    if (isNaN() || isInfinite()) return "-"
    val s = BigDecimal(this).setScale(maxDecimals, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
    return if (s == "-0") "0" else s
}

fun compact(v: Double): String = if (abs(v) >= 10_000) (v / 1000).clean(1) + "k" else v.clean(0)

fun signed(v: Double, decimals: Int = 1): String = when {
    v > 0 -> "+" + v.clean(decimals)
    v < 0 -> "−" + (-v).clean(decimals)
    else -> "±0"
}

fun fmtDuration(totalSec: Int): String {
    val s = totalSec.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, sec)
    else String.format(Locale.US, "%d:%02d", m, sec)
}

fun fmtHms(totalSec: Int): String =
    String.format(Locale.US, "%02d:%02d:%02d", totalSec / 3600, (totalSec % 3600) / 60, totalSec % 60)

fun parseHms(s: String): Int {
    if (s.isBlank()) return 0
    val p = s.trim().split(":").map { it.trim().toDoubleOrNull() ?: 0.0 }
    val sec = when (p.size) {
        1 -> p[0]
        2 -> p[0] * 60 + p[1]
        else -> p[0] * 3600 + p[1] * 60 + p[2]
    }
    return sec.toInt()
}

private val DAY_FMT = DateTimeFormatter.ofPattern("EEE dd MMM yyyy", Locale.ENGLISH)
private val SHORT_FMT = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH)
private val SHORT_YEAR_FMT = DateTimeFormatter.ofPattern("dd MMM yy", Locale.ENGLISH)

fun today(): Long = LocalDate.now().toEpochDay()

fun dayLabel(day: Long): String = LocalDate.ofEpochDay(day).format(DAY_FMT).uppercase(Locale.ENGLISH)

fun shortDay(day: Long): String {
    val d = LocalDate.ofEpochDay(day)
    val fmt = if (d.year == LocalDate.now().year) SHORT_FMT else SHORT_YEAR_FMT
    return d.format(fmt).uppercase(Locale.ENGLISH)
}

fun relativeDay(day: Long): String {
    val d = day - today()
    return when (d) {
        0L -> "TODAY"
        -1L -> "YESTERDAY"
        1L -> "TOMORROW"
        else -> if (d < 0) "${-d} DAYS AGO" else "IN $d DAYS"
    }
}

/** Monday of the week containing [day]. */
fun weekStart(day: Long): Long = day - (LocalDate.ofEpochDay(day).dayOfWeek.value - 1)

fun formatSet(s: WorkoutSet, type: ExerciseType, u: Units): String = when (type) {
    ExerciseType.WEIGHT_REPS -> "${u.w(s.weightKg).clean()} ${u.wUnit} × ${s.reps}"
    ExerciseType.REPS -> "${s.reps} REPS"
    ExerciseType.DISTANCE_TIME -> buildString {
        if (s.distanceKm > 0) append("${u.d(s.distanceKm).clean()} ${u.dUnit}")
        if (s.distanceKm > 0 && s.durationSec > 0) append(" / ")
        if (s.durationSec > 0) append(fmtDuration(s.durationSec))
    }
    ExerciseType.TIME -> fmtDuration(s.durationSec)
}

/** "320 kcal · 10.2 km/h · 5% incline" for a cardio set, or "" when nothing extra was recorded. */
fun cardioExtras(s: WorkoutSet, u: Units): String = listOfNotNull(
    s.calories.takeIf { it > 0 }?.let { "$it kcal" },
    setSpeed(s).takeIf { it > 0 }?.let { "${u.d(it).clean(1)} ${u.sUnit}" },
    s.incline.takeIf { it > 0 }?.let { "${it.clean(1)}% incline" },
    s.damper.takeIf { it > 0 }?.let { "damper $it" },
).joinToString(" · ")

/** Average speed in km/h, or 0 without both a distance and a time. */
fun speedKmh(km: Double, sec: Int): Double = if (km > 0 && sec > 0) km / (sec / 3600.0) else 0.0

/** A set's speed in km/h: the one typed in, or else worked out from its distance and time. */
fun setSpeed(s: WorkoutSet): Double = if (s.speed > 0) s.speed else speedKmh(s.distanceKm, s.durationSec)

/** A session's speed: the average of its typed-in speeds, or else its total distance over total time. */
fun sessionSpeed(sets: List<WorkoutSet>): Double {
    val typed = sets.filter { it.speed > 0 }
    return if (typed.isNotEmpty()) typed.sumOf { it.speed } / typed.size else speedKmh(sets.sumOf { it.distanceKm }, sets.sumOf { it.durationSec })
}

/** Cardio that's set by incline: treadmills and walking or hiking on one. */
fun takesIncline(name: String): Boolean = name.lowercase().let { n -> listOf("treadmill", "walk", "hik", "incline", "stair").any { it in n } }

/** Cardio with a fan damper: rowers, ski ergs and air bikes. */
fun takesDamper(name: String): Boolean = name.lowercase().let { n -> listOf("row", "erg", "air bike", "assault", "echo", "fan bike").any { it in n } }

const val STEP_MIN = 0.05
const val STEP_MAX = 50.0

/** A typed or stepped custom weight step, kept in range and to two decimals. */
fun customStep(v: Double): Double = BigDecimal(v.coerceIn(STEP_MIN, STEP_MAX)).setScale(2, RoundingMode.HALF_UP).toDouble()
