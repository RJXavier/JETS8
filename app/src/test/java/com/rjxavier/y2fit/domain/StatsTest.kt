package com.rjxavier.y2fit.domain

import com.rjxavier.y2fit.data.ExerciseType
import com.rjxavier.y2fit.data.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StatsTest {
    private fun set(id: Long, day: Long, kg: Double, reps: Int, km: Double = 0.0, sec: Int = 0) =
        WorkoutSet(id = id, exerciseId = 1, epochDay = day, weightKg = kg, reps = reps, distanceKm = km, durationSec = sec)

    @Test fun e1rmUsesEpley() {
        assertEquals(100.0, e1rm(100.0, 1), 1e-9)
        assertEquals(116.666, e1rm(100.0, 5), 1e-3)
        assertEquals(0.0, e1rm(100.0, 0), 1e-9)
        assertEquals(0.0, e1rm(0.0, 5), 1e-9)
    }

    @Test fun prSetIdsMarksFirstSetAndEachImprovement() {
        val sets = listOf(set(1, 1, 100.0, 5), set(2, 1, 100.0, 5), set(3, 2, 90.0, 5), set(4, 3, 105.0, 5))
        assertEquals(setOf(1L, 4L), prSetIds(sets, ExerciseType.WEIGHT_REPS))
    }

    @Test fun dailySeriesGroupsByDayAndDropsZeros() {
        val sets = listOf(set(1, 2, 100.0, 5), set(2, 1, 50.0, 10), set(3, 2, 100.0, 3), set(4, 3, 0.0, 0))
        val vol = dailySeries(sets, Metric.VOLUME)
        assertEquals(listOf(1L to 500.0, 2L to 800.0), vol)
    }

    @Test fun paceIsSecondsPerKmAndLowerIsBetter() {
        assertEquals(300.0, Metric.PACE.of(listOf(set(1, 1, 0.0, 0, km = 5.0, sec = 1500))), 1e-9)
        val best = bestOf(listOf(1L to 300.0, 2L to 280.0, 3L to 310.0), Metric.PACE)
        assertEquals(280.0, best!!, 1e-9)
        assertNull(bestOf(emptyList(), Metric.VOLUME))
    }

    @Test fun repMaxesTakeHeaviestWithAtLeastNReps() {
        val maxes = repMaxes(listOf(set(1, 1, 100.0, 3), set(2, 1, 80.0, 8)))
        assertEquals(100.0, maxes[0].second!!.weightKg, 1e-9) // 1RM
        assertEquals(100.0, maxes[2].second!!.weightKg, 1e-9) // 3RM
        assertEquals(80.0, maxes[3].second!!.weightKg, 1e-9) // 4RM
        assertNull(maxes[8].second) // 9RM
    }

    @Test fun summarizeCountsDistinctSessions() {
        val s = summarize(listOf(set(1, 1, 100.0, 5), set(2, 1, 100.0, 5), set(3, 2, 60.0, 10)))
        assertEquals(2, s.sessions)
        assertEquals(3, s.sets)
        assertEquals(1600.0, s.volume, 1e-9)
        assertEquals(100.0, s.maxWeight, 1e-9)
    }
}
