package com.rjxavier.jets8.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rjxavier.jets8.data.Category
import com.rjxavier.jets8.data.Exercise
import com.rjxavier.jets8.domain.today
import com.rjxavier.jets8.domain.weekStart
import com.rjxavier.jets8.ui.components.*
import com.rjxavier.jets8.ui.state.PickerViewModel
import com.rjxavier.jets8.ui.state.appViewModel
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import com.rjxavier.jets8.ui.theme.catColor

/** Kanji for the default categories; a category you named yourself shows none. */
private val CatJp = mapOf(
    "legs" to "脚", "back" to "背中", "shoulders" to "肩", "chest" to "胸", "biceps" to "二頭",
    "triceps" to "三頭", "arms" to "腕", "cardio" to "有酸素", "abs" to "腹筋", "core" to "体幹",
)

/**
 * Adding an exercise: opens on the muscle groups as tiles, with your recent exercises under them.
 * Picking a muscle folds the tiles into a chip row and lists its exercises, most recently done
 * first. The search bar sits at the bottom, by your thumb, and searches inside the picked muscle.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PickerScreen(onBack: () -> Unit, onPick: (Long) -> Unit) {
    val vm = appViewModel { PickerViewModel(it.repo) }
    val ctx = LocalContext.current
    val exercises by vm.exercises.collectAsState()
    val categories by vm.categories.collectAsState()
    val counts by vm.counts.collectAsState()
    val days by vm.days.collectAsState()

    // Saved, so the search and category are still there when you come back from an exercise.
    var query by rememberSaveable { mutableStateOf("") }
    var catFilter by rememberSaveable { mutableStateOf<Long?>(null) }
    var showNew by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Exercise?>(null) }
    val q = query.trim()
    val grid = catFilter == null && q.isEmpty()
    val cat = categories.firstOrNull { it.id == catFilter }
    // Back clears the search, then the muscle, before leaving.
    BackHandler(enabled = !grid) { if (q.isNotEmpty()) query = "" else catFilter = null }

    val t = today()
    val lastDone = remember(days) { days.mapValues { it.value.first() } }
    val listed = remember(exercises, q, catFilter, lastDone) {
        exercises.filter { (catFilter == null || it.categoryId == catFilter) && it.name.contains(q, ignoreCase = true) }
            .sortedWith(compareByDescending<Exercise> { lastDone[it.id] ?: Long.MIN_VALUE }.thenBy { it.name.lowercase() })
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("ADD EXERCISE", null, onBack, actions = { NewKey({ showNew = true }, "New exercise") })
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = Page.Margin, vertical = Page.Margin),
            verticalArrangement = Arrangement.spacedBy(Page.Gap),
        ) {
            if (grid) {
                item(key = "muscles") {
                    Column(Modifier.animateItem()) {
                        SectionLabel("BY MUSCLE", trailing = "${exercises.size} exercises")
                        val weekFrom = weekStart(t)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            categories.chunked(2).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    row.forEach { c ->
                                        val ids = exercises.filter { it.categoryId == c.id }.map { it.id }
                                        val sessions = ids.flatMap { id -> days[id].orEmpty().takeWhile { it >= weekFrom } }.distinct().size
                                        MuscleTile(c, ids.size, sessions, Modifier.weight(1f)) { catFilter = c.id }
                                    }
                                    if (row.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                val recent = listed.filter { it.id in lastDone }.take(5)
                if (recent.isNotEmpty()) item(key = "recent") {
                    Column(Modifier.animateItem()) {
                        SectionLabel("RECENT", trailing = "last done")
                        PunkCard {
                            recent.forEachIndexed { i, ex ->
                                if (i > 0) Hairline()
                                ExerciseRow(ex, lastDone[ex.id], counts[ex.id] ?: 0, t, { onPick(ex.id) }, { editing = ex })
                            }
                        }
                    }
                }
            } else {
                if (q.isEmpty()) item(key = "chips") {
                    ChipRow(listOf("ALL") + categories.map { it.name.uppercase() }, selected = categories.indexOfFirst { it.id == catFilter } + 1) { i ->
                        catFilter = if (i == 0) null else categories[i - 1].id
                    }
                }
                if (listed.isNotEmpty()) item(key = "list") {
                    Column(Modifier.animateItem()) {
                        val where = cat?.name?.uppercase() ?: "ALL"
                        SectionLabel(if (q.isNotEmpty()) "“$q” in $where" else where + (CatJp[cat?.name?.lowercase()]?.let { " · $it" } ?: ""), trailing = "${listed.size} · last done")
                        PunkCard {
                            listed.forEachIndexed { i, ex ->
                                if (i > 0) Hairline()
                                ExerciseRow(ex, lastDone[ex.id], counts[ex.id] ?: 0, t, { onPick(ex.id) }, { editing = ex })
                            }
                        }
                    }
                }
                item(key = "new") {
                    val label = if (q.isNotEmpty()) "CREATE “${q.uppercase()}”" + (cat?.let { " IN ${it.name.uppercase()}" } ?: "")
                    else "NEW ${cat?.name?.uppercase()?.plus(" ") ?: ""}EXERCISE"
                    Row(
                        Modifier.fillMaxWidth().animateItem().dashedBorder(color = Punk.Ink).clickable(role = Role.Button) { showNew = true }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        InkIcon(Glyph.PLUS, Punk.Ink, 18.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(label, style = T.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        // Search docked at the bottom; the screen's insets lift it above the keyboard.
        Column(Modifier.fillMaxWidth().headerTexture(fadeUp = true)) {
            InkLine()
            Row(Modifier.padding(horizontal = Page.Margin, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (cat != null) {
                    Row(
                        Modifier
                            .height(Ctl.Height)
                            .background(Punk.Sel)
                            .clickable(role = Role.Button, onClickLabel = "Search all muscles") { catFilter = null }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(9.dp).background(catColor(cat.id)).border(1.dp, Punk.OnSel))
                        Text(" ${cat.name.uppercase()} ✕", style = T.chip.copy(color = Punk.OnSel), maxLines = 1)
                    }
                    Spacer(Modifier.width(8.dp))
                }
                PunkField(
                    query, { query = it }, Modifier.weight(1f),
                    placeholder = if (cat != null) "search ${cat.name.lowercase()}" else "search ${exercises.size} exercises",
                    boxed = true, leading = Glyph.SEARCH,
                )
            }
        }
    }

    if (showNew) {
        ExerciseDialog(
            categories = categories,
            initialName = q,
            preselect = catFilter,
            onDismiss = { showNew = false },
            onSave = { name, catId, newCat, type ->
                vm.editor.create(name, catId, newCat, type) { id ->
                    if (id > 0) { showNew = false; onPick(id) } else ctx.toast("NAME ALREADY EXISTS")
                }
            },
        )
    }
    editing?.let { ex ->
        ExerciseDialog(
            categories = categories,
            editing = ex,
            loggedSets = counts[ex.id] ?: 0,
            onDismiss = { editing = null },
            onSave = { name, catId, newCat, type ->
                vm.editor.update(ex, name, catId, newCat, type) { ok ->
                    if (ok) editing = null else ctx.toast("NAME ALREADY EXISTS")
                }
            },
            onDelete = { vm.editor.delete(ex); editing = null },
        )
    }
}

/** A muscle group: colour spine, name and kanji, how many exercises, and this week's sessions as up to five squares. */
@Composable
private fun MuscleTile(c: Category, exercises: Int, sessions: Int, modifier: Modifier, onClick: () -> Unit) {
    val color = catColor(c.id)
    Row(
        modifier
            .height(78.dp)
            .inked(offset = 3.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "${c.name}, $exercises exercises, $sessions sessions this week" },
    ) {
        Box(Modifier.width(8.dp).fillMaxHeight().background(color))
        Box(Modifier.width(1.5.dp).fillMaxHeight().background(Punk.Ink))
        Column(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(c.name.uppercase(), style = T.title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                CatJp[c.name.lowercase()]?.let { Text(it, style = T.jp.copy(color = Punk.Muted), modifier = Modifier.padding(start = 6.dp)) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clearAndSetSemantics { }) {
                Text("$exercises ex", style = T.tiny, modifier = Modifier.weight(1f))
                repeat(5) { i ->
                    Box(Modifier.padding(start = 2.dp).size(7.dp).background(if (i < sessions) color else Color.Transparent).border(1.dp, Punk.Ink))
                }
            }
        }
    }
}

/** One exercise: category bar, name, when it was last done and how many sets, and its type. Hold to edit. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExerciseRow(ex: Exercise, last: Long?, sets: Int, today: Long, onPick: () -> Unit, onEdit: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onPick, onLongClick = onEdit)
            .semantics { onLongClick(label = "Edit") { onEdit(); true } }
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryBar(catColor(ex.categoryId), 28.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(ex.name, style = T.bodyBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val ago = when (val d = last?.let { today - it }) {
                null -> "not done yet"
                0L -> "today"
                1L -> "yesterday"
                else -> "${d}d ago"
            }
            Text(if (sets > 0) "$ago · $sets set" + (if (sets == 1) "" else "s") else ago, style = T.tiny, maxLines = 1)
        }
        Text(typeTag(ex.type), style = T.tiny.copy(color = Punk.Muted))
    }
}
