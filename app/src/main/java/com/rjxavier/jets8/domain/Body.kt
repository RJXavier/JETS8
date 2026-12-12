package com.rjxavier.jets8.domain

/**
 * Trend weight: each reading pulls the trend 10% of the way towards it, so one heavy day
 * barely moves it. Takes (day, kg) in day order and returns the trend at each day.
 */
fun trendWeight(points: List<Pair<Long, Double>>): List<Pair<Long, Double>> {
    var t = points.firstOrNull()?.second ?: return emptyList()
    return points.map { (d, v) -> t += 0.1 * (v - t); d to t }
}

/** Trend at or before [day], or null. */
fun List<Pair<Long, Double>>.at(day: Long): Double? = lastOrNull { it.first <= day }?.second

/** Change in trend per week over the last four weeks; 0 when there isn't that much history. */
fun weeklyPace(trend: List<Pair<Long, Double>>, today: Long): Double {
    val now = trend.lastOrNull()?.second ?: return 0.0
    val then = trend.at(today - 28) ?: return 0.0
    return (now - then) / 4.0
}

/** Days until the trend reaches [goal] at [pacePerWeek]; null when moving away or barely moving. */
fun daysToGoal(now: Double, goal: Double, pacePerWeek: Double): Long? {
    val gap = goal - now
    if (kotlin.math.abs(gap) < 0.05) return 0
    if (kotlin.math.abs(pacePerWeek) < 0.05 || gap * pacePerWeek <= 0) return null
    return (gap / pacePerWeek * 7).toLong().takeIf { it <= 3 * 365 }
}
