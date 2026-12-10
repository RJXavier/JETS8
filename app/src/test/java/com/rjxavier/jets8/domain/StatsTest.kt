package com.rjxavier.jets8.domain

import com.rjxavier.jets8.data.ExerciseType
import com.rjxavier.jets8.data.WorkoutSet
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

    @Test fun bestSetIdIsTheSingleAllTimeBest() {
        val sets = listOf(set(1, 1, 100.0, 5), set(2, 1, 100.0, 5), set(3, 2, 90.0, 5), set(4, 3, 105.0, 5), set(5, 4, 95.0, 5))
        assertEquals(4L, bestSetId(sets, ExerciseType.WEIGHT_REPS))
    }

    @Test fun bestSetIdKeepsTheEarliestOnATie() {
        val sets = listOf(set(1, 1, 100.0, 5), set(2, 2, 100.0, 5))
        assertEquals(1L, bestSetId(sets, ExerciseType.WEIGHT_REPS))
        assertNull(bestSetId(emptyList(), ExerciseType.WEIGHT_REPS))
    }

    @Test fun bmiAndBands() {
        assertEquals(24.74, bmi(78.4, 178.0)!!, 0.01)
        assertNull(bmi(78.4, 0.0))
        assertEquals("UNDERWEIGHT", bmiCategory(18.4))
        assertEquals("HEALTHY", bmiCategory(18.5))
        assertEquals("OVERWEIGHT", bmiCategory(25.0))
        assertEquals("OBESE", bmiCategory(30.0))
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

    // ---- progression

    @Test fun suggestsMoreWeightWhenEveryTopSetHitTarget() {
        val last = listOf(set(1, 1, 60.0, 8), set(2, 1, 80.0, 8), set(3, 1, 80.0, 8), set(4, 1, 80.0, 8))
        val s = suggestNext(last, ExerciseType.WEIGHT_REPS, 2.5)!!
        assertEquals(82.5, s.weightKg, 1e-9)
        assertEquals(8, s.reps)
    }

    @Test fun suggestsAnotherRepWhenATopSetFellShort() {
        val last = listOf(set(1, 1, 80.0, 8), set(2, 1, 80.0, 7), set(3, 1, 80.0, 6))
        val s = suggestNext(last, ExerciseType.WEIGHT_REPS, 2.5)!!
        assertEquals(80.0, s.weightKg, 1e-9)
        assertEquals(7, s.reps)
    }

    @Test fun routineTargetDecidesWhenToGoUp() {
        val last = listOf(set(1, 1, 80.0, 10), set(2, 1, 80.0, 10))
        assertEquals(82.5, suggestNext(last, ExerciseType.WEIGHT_REPS, 2.5, targetReps = 10)!!.weightKg, 1e-9)
        val short = suggestNext(last, ExerciseType.WEIGHT_REPS, 2.5, targetReps = 12)!!
        assertEquals(80.0, short.weightKg, 1e-9)
        assertEquals(11, short.reps)
    }

    @Test fun cardioSuggestionIsSameDistanceFaster() {
        val s = suggestNext(listOf(set(1, 1, 0.0, 0, km = 5.0, sec = 1500)), ExerciseType.DISTANCE_TIME, 2.5)!!
        assertEquals(5.0, s.distanceKm, 1e-9)
        assertEquals(1470, s.durationSec)
        assertNull(suggestNext(emptyList(), ExerciseType.WEIGHT_REPS, 2.5))
    }

    // ---- muscle map

    @Test fun repRangeAddsRepsUntilTheTopThenAddsWeight() {
        val mid = listOf(set(1, 1, 80.0, 10), set(2, 1, 80.0, 9))
        val s = suggestNext(mid, ExerciseType.WEIGHT_REPS, 2.5, targetReps = 8, maxReps = 12)!!
        assertEquals(80.0, s.weightKg, 1e-9)
        assertEquals(10, s.reps)
        val top = listOf(set(1, 1, 80.0, 12), set(2, 1, 80.0, 12))
        val up = suggestNext(top, ExerciseType.WEIGHT_REPS, 2.5, targetReps = 8, maxReps = 12)!!
        assertEquals(82.5, up.weightKg, 1e-9)
        assertEquals(8, up.reps)
    }

    @Test fun breakdownListsWhereAMusclesSetsCameFrom() {
        val work = { id: Long -> if (id == 1L) MuscleWork(listOf(Muscle.CHEST), listOf(Muscle.TRICEPS)) else MuscleWork(listOf(Muscle.TRICEPS)) }
        val parts = muscleBreakdown(mapOf(1L to 4, 2L to 3), work, Muscle.TRICEPS)
        assertEquals(listOf(2L to 3.0, 1L to 2.0), parts)
    }

    @Test fun exercisesMapToMusclesByNameThenCategory() {
        val bench = muscleWork("Flat Barbell Bench Press", ExerciseType.WEIGHT_REPS, "Chest")
        assertEquals(listOf(Muscle.CHEST), bench.primary)
        assertEquals(listOf(Muscle.FRONT_DELTS, Muscle.TRICEPS), bench.secondary)
        assertEquals(listOf(Muscle.HAMSTRINGS), muscleWork("Lying Leg Curl", ExerciseType.WEIGHT_REPS, "Legs").primary)
        assertEquals(listOf(Muscle.BICEPS), muscleWork("Preacher Curl", ExerciseType.WEIGHT_REPS, "Biceps").primary)
        assertEquals(listOf(Muscle.TRICEPS, Muscle.CHEST), muscleWork("Close Grip Bench Press", ExerciseType.WEIGHT_REPS, "Triceps").primary)
        // "grip" in a pull or row is how it's held, not a forearm exercise.
        assertEquals(listOf(Muscle.UPPER_BACK), muscleWork("Wide Grip Lat Pulldown", ExerciseType.WEIGHT_REPS, "Back").primary)
        assertEquals(listOf(Muscle.UPPER_BACK), muscleWork("Neutral Grip Pull Up", ExerciseType.REPS, "Back").primary)
        assertEquals(listOf(Muscle.FOREARMS), muscleWork("Hand Grip Trainer", ExerciseType.REPS, "Arms").primary)
        assertEquals(listOf(Muscle.HAMSTRINGS, Muscle.GLUTES), muscleWork("Romanian Deadlift", ExerciseType.WEIGHT_REPS, "Legs").primary)
        assertEquals(listOf(Muscle.ABS), muscleWork("Hanging Leg Raise", ExerciseType.REPS, "Abs").primary)
        assertEquals(listOf(Muscle.UPPER_BACK, Muscle.TRAPS), muscleWork("T-Bar Row", ExerciseType.WEIGHT_REPS, "Back").primary)
        // Unknown names fall back to the category; cardio works nothing on the map.
        assertEquals(listOf(Muscle.CHEST), muscleWork("Svend Thing", ExerciseType.WEIGHT_REPS, "Chest").primary)
        assertEquals(MuscleWork.NONE, muscleWork("Rowing Machine", ExerciseType.DISTANCE_TIME, "Cardio"))
    }

    @Test fun secondaryMusclesCountHalf() {
        val load = muscleLoad(mapOf(1L to 4, 2L to 2)) { id ->
            if (id == 1L) MuscleWork(listOf(Muscle.CHEST), listOf(Muscle.TRICEPS)) else MuscleWork(listOf(Muscle.TRICEPS))
        }
        assertEquals(4.0, load[Muscle.CHEST]!!, 1e-9)
        assertEquals(4.0, load[Muscle.TRICEPS]!!, 1e-9)
        assertNull(load[Muscle.QUADS])
    }

    @Test fun plankIsTimedButNotCardio() {
        assertEquals(false, isCardio(ExerciseType.TIME, "Abs"))
        assertEquals(true, isCardio(ExerciseType.TIME, "Cardio"))
        assertEquals(true, isCardio(ExerciseType.DISTANCE_TIME, null))
    }

    @Test fun speedNeedsDistanceAndTime() {
        assertEquals(12.0, speedKmh(3.0, 900), 1e-9)
        assertEquals(0.0, speedKmh(3.0, 0), 1e-9)
        assertEquals(0.0, speedKmh(0.0, 900), 1e-9)
    }

    @Test fun inclineAndDamperOnlyOfferedWhenRecorded() {
        val plain = listOf(WorkoutSet(exerciseId = 1, epochDay = 1, distanceKm = 5.0, durationSec = 1500))
        val m = metricsFor(ExerciseType.DISTANCE_TIME, plain)
        assertEquals(true, Metric.SPEED in m)
        assertEquals(false, Metric.INCLINE in m)
        val hill = plain + WorkoutSet(exerciseId = 1, epochDay = 2, distanceKm = 4.0, durationSec = 1500, incline = 6.0)
        assertEquals(true, Metric.INCLINE in metricsFor(ExerciseType.DISTANCE_TIME, hill))
        assertEquals(6.0, Metric.INCLINE.of(hill), 1e-9)
    }

    @Test fun machineSettingsFollowTheExerciseName() {
        assertEquals(true, takesIncline("Treadmill"))
        assertEquals(false, takesIncline("Rowing Machine"))
        assertEquals(true, takesDamper("Rowing Machine"))
        assertEquals(true, takesDamper("Ski Erg"))
        assertEquals(false, takesDamper("Running"))
    }

    @Test fun typedSpeedWinsOverWorkedOutSpeed() {
        val typed = WorkoutSet(exerciseId = 1, epochDay = 1, durationSec = 1800, speed = 9.5)
        assertEquals(9.5, setSpeed(typed), 1e-9)
        val derived = WorkoutSet(exerciseId = 1, epochDay = 1, distanceKm = 5.0, durationSec = 1800)
        assertEquals(10.0, setSpeed(derived), 1e-9)
        assertEquals(9.5, sessionSpeed(listOf(typed, derived)), 1e-9)
        assertEquals(10.0, sessionSpeed(listOf(derived)), 1e-9)
        // Time-only cardio gets a speed metric once a speed is typed in.
        assertEquals(true, Metric.SPEED in metricsFor(ExerciseType.TIME, listOf(typed)))
        assertEquals(false, Metric.SPEED in metricsFor(ExerciseType.TIME, listOf(derived.copy(distanceKm = 0.0))))
    }
}
