package com.rjxavier.repcore.domain

import com.rjxavier.repcore.data.ExerciseType
import com.rjxavier.repcore.data.WorkoutSet
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

const val KG_TO_LB = 2.2046226218
const val KM_TO_MI = 0.621371192

/** Display-unit conversion. Storage is always metric. */
class Units(val imperial: Boolean) {
    val wUnit: String get() = if (imperial) "lb" else "kg"
    val dUnit: String get() = if (imperial) "mi" else "km"
    fun w(kg: Double): Double = if (imperial) kg * KG_TO_LB else kg
    fun toKg(v: Double): Double = if (imperial) v / KG_TO_LB else v
    fun d(km: Double): Double = if (imperial) km * KM_TO_MI else km
    fun toKm(v: Double): Double = if (imperial) v / KM_TO_MI else v
    /** sec per km -> sec per display unit */
    fun pace(secPerKm: Double): Double = if (imperial) secPerKm / KM_TO_MI else secPerKm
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
