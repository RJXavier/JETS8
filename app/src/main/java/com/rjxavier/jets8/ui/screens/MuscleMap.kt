package com.rjxavier.jets8.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rjxavier.jets8.data.Category
import com.rjxavier.jets8.data.Exercise
import com.rjxavier.jets8.data.WorkoutSet
import com.rjxavier.jets8.domain.*
import com.rjxavier.jets8.ui.components.*
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T

/**
 * Weighted sets per muscle at which the shading is full red. A session of about 6 hard sets for
 * a muscle is a full day's work; 12 a week sits in the 10 to 20 range most studies recommend.
 */
const val DAY_FULL = 6.0
const val WEEK_FULL = 12.0

/** Looks up what each exercise works, by name first and category second. */
@Composable
fun rememberWorkOf(exMap: Map<Long, Exercise>, categories: List<Category>): (Long) -> MuscleWork? =
    remember(exMap, categories) {
        val cats = categories.associate { it.id to it.name }
        val cache = HashMap<Long, MuscleWork>();
        { id: Long -> exMap[id]?.let { e -> cache.getOrPut(id) { muscleWork(e.name, e.type, cats[e.categoryId]) } } }
    }

/** Sets per exercise, the input every map works from. */
fun setsPerExercise(sets: List<WorkoutSet>): Map<Long, Int> = sets.groupingBy { it.exerciseId }.eachCount()


// ───────────────────────── the figures

internal class Outline(val muscle: Muscle?, val points: FloatArray) {
    val path = Path().apply {
        moveTo(points[0], points[1])
        for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1])
        close()
    }

    /** Ray casting: is (x, y), in figure coordinates, inside this outline? */
    fun contains(x: Float, y: Float): Boolean {
        var inside = false
        var j = points.size - 2
        for (i in points.indices step 2) {
            val xi = points[i]; val yi = points[i + 1]; val xj = points[j]; val yj = points[j + 1]
            if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) inside = !inside
            j = i
        }
        return inside
    }
}

private val FRONT by lazy { FRONT_SHAPES.map { Outline(it.muscle, it.points) } }
private val BACK by lazy { BACK_SHAPES.map { Outline(it.muscle, it.points) } }

/** The front or back figure. */
internal fun bodyOutlines(back: Boolean): List<Outline> = if (back) BACK else FRONT

/**
 * Front and back figures with each muscle shaded from yellow to red by its weighted sets, full
 * red at [full]; untrained muscles stay blank. Tap a trained muscle to list the exercises that
 * worked it; tap it again to close the list.
 */
@Composable
fun BodyHeatmap(
    sets: Map<Long, Int>,
    workOf: (Long) -> MuscleWork?,
    exMap: Map<Long, Exercise>,
    full: Double,
) {
    val load = remember(sets, workOf) { muscleLoad(sets, workOf) }
    var picked by rememberSaveable { mutableStateOf<Muscle?>(null) }
    if (picked != null && (load[picked] ?: 0.0) <= 0) picked = null
    val blank = Punk.PaperDim
    val fill = { m: Muscle? ->
        val n = m?.let { load[it] } ?: 0.0
        if (n <= 0) blank else lerp(Punk.Yellow, Punk.Red, (n / full).toFloat().coerceIn(0f, 1f))
    }
    val trained = Muscle.entries.filter { (load[it] ?: 0.0) > 0 }.sortedByDescending { load[it] }
    val spoken = if (trained.isEmpty()) "no muscles trained" else trained.joinToString(", ") { it.label }
    val pick = { m: Muscle? -> if (m != null && (load[m] ?: 0.0) > 0) picked = if (picked == m) null else m }

    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp).semantics { contentDescription = "Muscle map: $spoken" },
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        Figure("FRONT", bodyOutlines(back = false), fill, load, picked, pick)
        Figure("BACK", bodyOutlines(back = true), fill, load, picked, pick)
    }
    if (trained.isEmpty()) {
        EmptyLine("No resistance sets yet.")
        return
    }
    val p = picked ?: return
    val parts = remember(sets, workOf, p) { muscleBreakdown(sets, workOf, p) }
    Column(Modifier.padding(top = 4.dp, bottom = 4.dp)) {
        Text(p.label.uppercase(), style = T.caps)
        parts.forEachIndexed { i, (id, _) ->
            if (i > 0) Hairline()
            Text(
                exMap[id]?.name ?: "…", style = T.body, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
            )
        }
    }
}

@Composable
internal fun Figure(
    label: String?,
    outlines: List<Outline>,
    fill: (Muscle?) -> Color,
    load: Map<Muscle, Double>,
    picked: Muscle?,
    onTap: (Muscle?) -> Unit,
    width: androidx.compose.ui.unit.Dp = 112.dp,
) {
    // Light lines: faint ink on blank muscles, a pale edge on shaded ones so the colour leads.
    val line = Punk.Ink.copy(alpha = 0.22f)
    val lit = Color.White.copy(alpha = if (Punk.isNight) 0.35f else 0.6f)
    val pickLine = Punk.Ink.copy(alpha = 0.55f)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier.width(width).height(width * (BODY_H / BODY_W)).pointerInput(outlines) {
                detectTapGestures { pos ->
                    val s = minOf(size.width / BODY_W, size.height / BODY_H)
                    val x = (pos.x - (size.width - BODY_W * s) / 2f) / s
                    val y = pos.y / s
                    outlines.firstOrNull { it.muscle != null && it.contains(x, y) }?.let { onTap(it.muscle) }
                }
            },
        ) {
            val s = minOf(size.width / BODY_W, size.height / BODY_H)
            val stroke = Stroke(0.8.dp.toPx() / s)
            val bold = Stroke(1.8.dp.toPx() / s)
            translate((size.width - BODY_W * s) / 2f, 0f) {
                scale(s, s, pivot = Offset.Zero) {
                    for (o in outlines) {
                        drawPath(o.path, fill(o.muscle))
                        val on = o.muscle != null && (load[o.muscle] ?: 0.0) > 0
                        drawPath(o.path, if (on) lit else line, style = stroke)
                    }
                    // The picked muscle gets a slightly firmer edge, drawn last so it sits on top.
                    if (picked != null) for (o in outlines) if (o.muscle == picked) drawPath(o.path, pickLine, style = bold)
                }
            }
        }
        if (label != null) Text(label, style = T.caps)
    }
}

// ───────────────────────── where it's shown

/**
 * Stats: the muscles worked this week (or an earlier one), or on one day of it. Covers the last
 * 90 days, the range [recent] holds. Folds away to its header.
 */
@Composable
fun WeekMusclePanel(recent: List<WorkoutSet>, exMap: Map<Long, Exercise>, categories: List<Category>) {
    val workOf = rememberWorkOf(exMap, categories)
    val t = today()
    var open by rememberSaveable { mutableStateOf(false) }
    var weeksBack by rememberSaveable { mutableIntStateOf(0) }
    var pick by rememberSaveable { mutableIntStateOf(0) } // 0 = whole week, 1..7 = Mon..Sun
    val start = weekStart(t) - 7L * weeksBack
    val days = (0 until 7).map { start + it }.filter { it <= t }
    if (pick > days.size) pick = 0
    val sets = remember(recent, start, pick) {
        setsPerExercise(if (pick == 0) recent.filter { it.epochDay in start..start + 6 } else recent.filter { it.epochDay == days[pick - 1] })
    }
    val title = if (pick == 0) "MUSCLES · WEEK OF ${shortDay(start)}" else "MUSCLES · ${dayLabel(days[pick - 1]).substringBeforeLast(' ')}"
    PunkCard(title = title, trailing = {
        if (open) {
            TextAction("‹", { weeksBack = minOf(weeksBack + 1, 12); pick = 0 }, style = T.head, color = Punk.Ink, description = "Previous week")
            TextAction("›", { weeksBack = maxOf(weeksBack - 1, 0); pick = 0 }, style = T.head, color = if (weeksBack > 0) Punk.Ink else Punk.Quiet, description = "Next week")
        }
        FoldKey(open, { open = !open }, "muscle map")
    }) {
        if (!open) {
            // Folded: one line saying what the map would show.
            val worked = remember(sets, workOf) { sets.keys.mapNotNull { exMap[it]?.name }.size }
            Text(
                if (worked == 0) "nothing logged this week" else "$worked exercises · ${sets.values.sum()} sets this week",
                style = T.tiny.copy(color = Punk.Muted), modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        if (open) {
            ChipRow(listOf("WEEK") + days.map { dayLabel(it).take(2) }, pick) { pick = it }
            BodyHeatmap(sets, workOf, exMap, if (pick == 0) WEEK_FULL else DAY_FULL)
        }
    }
}

/**
 * The exercise screen: what this one exercise works, main muscles in full red and helpers
 * lighter. Nothing is shown for exercises with no known muscles (cardio, most custom names).
 */
@Composable
fun ExerciseMusclePanel(ex: Exercise, categoryName: String?) {
    val work = remember(ex.name, ex.type, categoryName) { muscleWork(ex.name, ex.type, categoryName) }
    val workOf = remember(work, ex.id) { { id: Long -> if (id == ex.id) work else null } }
    val sets = remember(ex.id) { mapOf(ex.id to 1) }
    if (muscleLoad(sets, workOf).isEmpty()) return
    PunkCard(title = "MUSCLES WORKED") {
        BodyHeatmap(sets, workOf, mapOf(ex.id to ex), full = 1.0)
    }
}
