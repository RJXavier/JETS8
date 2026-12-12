package com.rjxavier.jets8.domain

import com.rjxavier.jets8.data.ExerciseType
import com.rjxavier.jets8.domain.Muscle.*

/** Muscles on the body map. Each one has its own shapes on the front or back figure. */
enum class Muscle(val label: String) {
    CHEST("chest"), FRONT_DELTS("front delts"), REAR_DELTS("rear delts"), BICEPS("biceps"), TRICEPS("triceps"),
    FOREARMS("forearms"), ABS("abs"), OBLIQUES("obliques"), TRAPS("traps"), UPPER_BACK("upper back"),
    LOWER_BACK("lower back"), GLUTES("glutes"), QUADS("quads"), HAMSTRINGS("hamstrings"), ADDUCTORS("adductors"),
    CALVES("calves"),
}

/** What an exercise works. A set counts in full for each primary muscle and half for each secondary one. */
data class MuscleWork(val primary: List<Muscle>, val secondary: List<Muscle> = emptyList()) {
    companion object {
        val NONE = MuscleWork(emptyList())
    }
}

private class Rule(val keys: List<String>, val work: MuscleWork)

private fun rule(vararg keys: String, primary: List<Muscle>, secondary: List<Muscle> = emptyList()) =
    Rule(keys.toList(), MuscleWork(primary, secondary))

private val RULES: List<Rule> =
    listOf(
        // Order matters: the first rule with a matching key wins ("leg curl" before "curl").
        rule("calf", primary = listOf(CALVES)),
        rule("hip thrust", "glute", "bridge", "pull through", "swing", primary = listOf(GLUTES), secondary = listOf(HAMSTRINGS)),
        rule("abduct", primary = listOf(GLUTES)),
        rule("adduct", primary = listOf(ADDUCTORS)),
        rule("romanian", "rdl", "stiff leg", "good morning", primary = listOf(HAMSTRINGS, GLUTES), secondary = listOf(LOWER_BACK)),
        rule("power clean", "hang clean", "clean and jerk", "snatch", "thruster", "get up", primary = listOf(QUADS, GLUTES, TRAPS), secondary = listOf(HAMSTRINGS, FRONT_DELTS, LOWER_BACK)),
        rule("deadlift", "rack pull", primary = listOf(GLUTES, HAMSTRINGS, LOWER_BACK), secondary = listOf(QUADS, TRAPS, UPPER_BACK, FOREARMS)),
        rule("leg curl", "hamstring", "nordic", primary = listOf(HAMSTRINGS)),
        rule("leg extension", primary = listOf(QUADS)),
        rule("squat", "lunge", "leg press", "step up", "hack", "wall sit", "box jump", primary = listOf(QUADS, GLUTES), secondary = listOf(ADDUCTORS, HAMSTRINGS)),
        rule("hyperextension", "back extension", "superman", primary = listOf(LOWER_BACK), secondary = listOf(GLUTES, HAMSTRINGS)),
        rule("close grip", " dip", primary = listOf(TRICEPS, CHEST), secondary = listOf(FRONT_DELTS)),
        rule("tricep", "pushdown", "skull", "kickback", primary = listOf(TRICEPS)),
        rule("farmer", primary = listOf(FOREARMS), secondary = listOf(TRAPS)),
        rule("wrist", "forearm", "plate pinch", "dead hang", "gripper", "grip trainer", "hand grip", primary = listOf(FOREARMS)),
        rule("hammer", primary = listOf(BICEPS, FOREARMS)),
        rule("curl", primary = listOf(BICEPS), secondary = listOf(FOREARMS)),
        rule("face pull", "rear delt", "reverse fly", "reverse pec", primary = listOf(REAR_DELTS), secondary = listOf(TRAPS, UPPER_BACK)),
        rule("shrug", primary = listOf(TRAPS)),
        rule("upright row", primary = listOf(TRAPS, FRONT_DELTS)),
        rule("lateral raise", "side raise", primary = listOf(FRONT_DELTS, REAR_DELTS)),
        rule("front raise", primary = listOf(FRONT_DELTS)),
        rule(
            "overhead press", "shoulder press", "military", "arnold", "push press", "seated dumbbell press", "pike", "handstand", "landmine press",
            primary = listOf(FRONT_DELTS), secondary = listOf(TRICEPS, TRAPS),
        ),
        rule("bench", "chest press", "push up", "pushup", "press up", primary = listOf(CHEST), secondary = listOf(FRONT_DELTS, TRICEPS)),
        rule(" fly", "flye", "crossover", "pec deck", primary = listOf(CHEST), secondary = listOf(FRONT_DELTS)),
        rule("pull up", "pullup", "chin up", "chinup", "pulldown", "pullover", "inverted row", primary = listOf(UPPER_BACK), secondary = listOf(BICEPS, REAR_DELTS)),
        rule(" row", "meadows", primary = listOf(UPPER_BACK, TRAPS), secondary = listOf(BICEPS, REAR_DELTS)),
        rule("oblique", "twist", "side plank", "woodchop", "side bend", "pallof", primary = listOf(OBLIQUES), secondary = listOf(ABS)),
        rule("plank", "rollout", "hollow", "dead bug", "dragon flag", "l sit", "mountain climber", primary = listOf(ABS), secondary = listOf(OBLIQUES)),
        rule("crunch", "sit up", "situp", "leg raise", "knee raise", "v up", primary = listOf(ABS)),
    )

/** Fallback for exercises no rule knows, by their category's name. */
fun categoryWork(categoryName: String): MuscleWork {
    val n = categoryName.lowercase()
    return when {
        "chest" in n || "pec" in n -> MuscleWork(listOf(CHEST))
        "shoulder" in n || "delt" in n -> MuscleWork(listOf(FRONT_DELTS, REAR_DELTS))
        "bicep" in n -> MuscleWork(listOf(BICEPS))
        "tricep" in n -> MuscleWork(listOf(TRICEPS))
        "forearm" in n -> MuscleWork(listOf(FOREARMS))
        "arm" in n -> MuscleWork(listOf(BICEPS, TRICEPS))
        n.startsWith("ab") || "core" in n -> MuscleWork(listOf(ABS), listOf(OBLIQUES))
        "trap" in n -> MuscleWork(listOf(TRAPS))
        "back" in n || "lat" in n -> MuscleWork(listOf(UPPER_BACK), listOf(TRAPS, LOWER_BACK))
        "glute" in n -> MuscleWork(listOf(GLUTES))
        "hamstring" in n -> MuscleWork(listOf(HAMSTRINGS))
        "quad" in n -> MuscleWork(listOf(QUADS))
        "calf" in n || "calves" in n -> MuscleWork(listOf(CALVES))
        "full body" in n -> MuscleWork(listOf(QUADS, GLUTES, UPPER_BACK), listOf(HAMSTRINGS, FRONT_DELTS, ABS))
        "leg" in n -> MuscleWork(listOf(QUADS, HAMSTRINGS, GLUTES), listOf(CALVES, ADDUCTORS))
        else -> MuscleWork.NONE
    }
}

/**
 * The muscles an exercise works, from its name first and its category second. Cardio works
 * nothing on the map: the map is for resistance sets.
 */
fun muscleWork(exerciseName: String, type: ExerciseType, categoryName: String?): MuscleWork {
    if (isCardio(type, categoryName)) return MuscleWork.NONE
    val n = " " + exerciseName.lowercase().replace('-', ' ') + " "
    RULES.firstOrNull { r -> r.keys.any { it in n } }?.let { return it.work }
    return categoryName?.let(::categoryWork) ?: MuscleWork.NONE
}

/**
 * Weighted sets per muscle from sets per exercise: full for primary muscles, half for secondary.
 * Exercises [workOf] doesn't know are skipped.
 */
fun muscleLoad(setsByExercise: Map<Long, Int>, workOf: (exerciseId: Long) -> MuscleWork?): Map<Muscle, Double> {
    val out = HashMap<Muscle, Double>()
    for ((id, n) in setsByExercise) {
        if (n <= 0) continue
        val w = workOf(id) ?: continue
        w.primary.forEach { out.merge(it, n.toDouble(), Double::plus) }
        w.secondary.forEach { out.merge(it, n * 0.5, Double::plus) }
    }
    return out
}

/** What made up one muscle's load: each exercise's weighted sets for it, biggest first. */
fun muscleBreakdown(setsByExercise: Map<Long, Int>, workOf: (exerciseId: Long) -> MuscleWork?, muscle: Muscle): List<Pair<Long, Double>> =
    setsByExercise.mapNotNull { (id, n) ->
        val w = workOf(id) ?: return@mapNotNull null
        when {
            n <= 0 -> null
            muscle in w.primary -> id to n.toDouble()
            muscle in w.secondary -> id to n * 0.5
            else -> null
        }
    }.sortedByDescending { it.second }
