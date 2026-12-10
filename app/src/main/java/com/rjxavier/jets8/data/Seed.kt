package com.rjxavier.jets8.data

import com.rjxavier.jets8.data.ExerciseType.DISTANCE_TIME
import com.rjxavier.jets8.data.ExerciseType.REPS
import com.rjxavier.jets8.data.ExerciseType.TIME
import com.rjxavier.jets8.data.ExerciseType.WEIGHT_REPS

/** Default exercise library inserted on first launch. */
object Seed {
    /** Cardio added in v3; the migration adds these for existing installs too. */
    val newCardio: List<Pair<String, ExerciseType>> = listOf(
        "Treadmill" to DISTANCE_TIME,
        "Elliptical" to DISTANCE_TIME,
        "Swimming" to DISTANCE_TIME,
        "Hiking" to DISTANCE_TIME,
        "Ski Erg" to DISTANCE_TIME,
        "Air Bike" to DISTANCE_TIME,
        "Spin Class" to TIME,
        "HIIT" to TIME,
        "Boxing" to TIME,
    )

    val library: List<Pair<String, List<Pair<String, ExerciseType>>>> = listOf(
        "Chest" to listOf(
            "Flat Barbell Bench Press" to WEIGHT_REPS,
            "Incline Barbell Bench Press" to WEIGHT_REPS,
            "Flat Dumbbell Bench Press" to WEIGHT_REPS,
            "Incline Dumbbell Bench Press" to WEIGHT_REPS,
            "Cable Crossover" to WEIGHT_REPS,
            "Dumbbell Fly" to WEIGHT_REPS,
            "Machine Chest Press" to WEIGHT_REPS,
            "Push Up" to REPS,
        ),
        "Back" to listOf(
            "Deadlift" to WEIGHT_REPS,
            "Barbell Row" to WEIGHT_REPS,
            "Pull Up" to REPS,
            "Chin Up" to REPS,
            "Lat Pulldown" to WEIGHT_REPS,
            "Seated Cable Row" to WEIGHT_REPS,
            "One Arm Dumbbell Row" to WEIGHT_REPS,
            "T-Bar Row" to WEIGHT_REPS,
        ),
        "Shoulders" to listOf(
            "Overhead Press" to WEIGHT_REPS,
            "Seated Dumbbell Press" to WEIGHT_REPS,
            "Arnold Press" to WEIGHT_REPS,
            "Lateral Raise" to WEIGHT_REPS,
            "Front Raise" to WEIGHT_REPS,
            "Face Pull" to WEIGHT_REPS,
            "Rear Delt Fly" to WEIGHT_REPS,
        ),
        "Legs" to listOf(
            "Barbell Squat" to WEIGHT_REPS,
            "Front Squat" to WEIGHT_REPS,
            "Romanian Deadlift" to WEIGHT_REPS,
            "Leg Press" to WEIGHT_REPS,
            "Leg Extension" to WEIGHT_REPS,
            "Lying Leg Curl" to WEIGHT_REPS,
            "Bulgarian Split Squat" to WEIGHT_REPS,
            "Walking Lunge" to WEIGHT_REPS,
            "Hip Thrust" to WEIGHT_REPS,
            "Standing Calf Raise" to WEIGHT_REPS,
        ),
        "Biceps" to listOf(
            "Barbell Curl" to WEIGHT_REPS,
            "Dumbbell Curl" to WEIGHT_REPS,
            "Hammer Curl" to WEIGHT_REPS,
            "Preacher Curl" to WEIGHT_REPS,
            "Cable Curl" to WEIGHT_REPS,
        ),
        "Triceps" to listOf(
            "Close Grip Bench Press" to WEIGHT_REPS,
            "Tricep Pushdown" to WEIGHT_REPS,
            "Overhead Tricep Extension" to WEIGHT_REPS,
            "Skull Crusher" to WEIGHT_REPS,
            "Dip" to REPS,
        ),
        "Abs" to listOf(
            "Crunch" to REPS,
            "Hanging Leg Raise" to REPS,
            "Cable Crunch" to WEIGHT_REPS,
            "Ab Wheel Rollout" to REPS,
            "Plank" to TIME,
        ),
        "Cardio" to listOf(
            "Running" to DISTANCE_TIME,
            "Cycling" to DISTANCE_TIME,
            "Rowing Machine" to DISTANCE_TIME,
            "Walking" to DISTANCE_TIME,
            "Stair Climber" to TIME,
            "Jump Rope" to TIME,
        ) + newCardio,
    )
}
