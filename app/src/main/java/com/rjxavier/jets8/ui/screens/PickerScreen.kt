package com.rjxavier.jets8.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rjxavier.jets8.data.Exercise
import com.rjxavier.jets8.ui.components.*
import com.rjxavier.jets8.ui.state.PickerViewModel
import com.rjxavier.jets8.ui.state.appViewModel
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T
import com.rjxavier.jets8.ui.theme.catColor

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PickerScreen(onBack: () -> Unit, onPick: (Long) -> Unit) {
    val vm = appViewModel { PickerViewModel(it.repo) }
    val ctx = LocalContext.current
    val exercises by vm.exercises.collectAsState()
    val categories by vm.categories.collectAsState()
    val counts by vm.counts.collectAsState()

    // Saved, so the search and category are still there when you come back from an exercise.
    var query by rememberSaveable { mutableStateOf("") }
    var catFilter by rememberSaveable { mutableStateOf<Long?>(null) }
    var showNew by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Exercise?>(null) }

    val filtered = remember(exercises, query, catFilter) {
        exercises.filter { (catFilter == null || it.categoryId == catFilter) && it.name.contains(query.trim(), ignoreCase = true) }
    }
    // Grouped under category headings, in category order.
    val groups = remember(filtered, categories) {
        val byCat = filtered.groupBy { it.categoryId }
        categories.mapNotNull { c -> byCat[c.id]?.let { c to it } } +
            byCat.filterKeys { id -> categories.none { it.id == id } }.values.flatten().let { if (it.isEmpty()) emptyList() else listOf(null to it) }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            "SELECT EXERCISE", null, onBack,
            actions = { TextAction("+", { showNew = true }, style = T.display, color = Punk.Red, description = "New exercise") },
            below = {
                Column(Modifier.padding(horizontal = 14.dp)) {
                    PunkField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = "⌕ search ${exercises.size} exercises")
                    Spacer(Modifier.height(4.dp))
                    ChipRow(listOf("ALL") + categories.map { it.name.uppercase() }, selected = categories.indexOfFirst { it.id == catFilter } + 1) { i ->
                        catFilter = if (i == 0) null else categories[i - 1].id
                    }
                }
            },
        )
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = Page.Margin, vertical = Page.Margin),
            verticalArrangement = Arrangement.spacedBy(Page.Gap),
        ) {
            // Each category is a section label over one card, like the lists on the other screens.
            groups.forEach { (cat, list) ->
                item(key = "c${cat?.id}") {
                    Column(Modifier.animateItem()) {
                        SectionLabel("${cat?.name ?: "Other"} · ${list.size}")
                        PunkCard {
                            list.forEachIndexed { i, ex ->
                                if (i > 0) Hairline()
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(onClick = { onPick(ex.id) }, onLongClick = { editing = ex })
                                        .semantics { onLongClick(label = "Edit") { editing = ex; true } }
                                        .padding(vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Dot(catColor(ex.categoryId))
                                    Spacer(Modifier.width(10.dp))
                                    Text(ex.name, style = T.bodyBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Text(typeTag(ex.type), style = T.tiny.copy(color = Punk.Faint))
                                }
                            }
                        }
                    }
                }
            }
            if (filtered.isEmpty()) {
                item(key = "none") {
                    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp).animateItem(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No match in the library.", style = T.label)
                        Spacer(Modifier.height(10.dp))
                        PunkButton("+ CREATE \"${query.trim().uppercase()}\"", { showNew = true }, style = BtnStyle.SECONDARY)
                    }
                }
            } else {
                item(key = "hint") { Hint("hold an exercise to edit or delete it", Modifier.padding(vertical = 4.dp)) }
            }
        }
    }

    if (showNew) {
        ExerciseDialog(
            categories = categories,
            initialName = query.trim(),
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
