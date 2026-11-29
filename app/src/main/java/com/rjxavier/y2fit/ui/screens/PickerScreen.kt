package com.rjxavier.y2fit.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rjxavier.y2fit.data.Category
import com.rjxavier.y2fit.data.Exercise
import com.rjxavier.y2fit.data.ExerciseType
import com.rjxavier.y2fit.ui.components.*
import com.rjxavier.y2fit.ui.theme.Punk
import com.rjxavier.y2fit.ui.theme.T
import com.rjxavier.y2fit.ui.theme.catColor
import com.rjxavier.y2fit.ui.theme.onColor
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PickerScreen(onBack: () -> Unit, onPick: (Long) -> Unit) {
    val app = rememberApp()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val exercises by app.repo.exercises.collectAsState(initial = emptyList())
    val categories by app.repo.categories.collectAsState(initial = emptyList())

    var query by remember { mutableStateOf("") }
    var catFilter by remember { mutableStateOf<Long?>(null) }
    var showNew by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Exercise?>(null) }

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
            actions = { TextAction("+", { showNew = true }, style = T.display, color = Punk.Red) },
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
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
            groups.forEach { (cat, list) ->
                item(key = "h${cat?.id}") { SectionLabel("${cat?.name ?: "Other"} · ${list.size}", Modifier.padding(top = 6.dp)) }
                items(list, key = { it.id }) { ex -> Column {
                    if (list.first() != ex) Hairline()
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .combinedClickable(onClick = { onPick(ex.id) }, onLongClick = { toDelete = ex })
                            .padding(vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Dot(catColor(ex.categoryId))
                        Spacer(Modifier.width(10.dp))
                        Text(ex.name, style = T.bodyBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(typeTag(ex.type), style = T.tiny.copy(color = Punk.Faint))
                    }
                } }
            }
            if (filtered.isEmpty()) {
                item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No match in the library.", style = T.label)
                        Spacer(Modifier.height(10.dp))
                        PunkButton("+ CREATE \"${query.trim().uppercase()}\"", { showNew = true }, style = BtnStyle.SECONDARY)
                    }
                }
            } else {
                item { Hint("hold an exercise to delete it", Modifier.padding(vertical = 14.dp)) }
            }
        }
    }

    if (showNew) {
        NewExerciseDialog(
            initialName = query.trim(),
            categories = categories,
            preselect = catFilter,
            onDismiss = { showNew = false },
            onCreate = { name, catId, newCat, type ->
                scope.launch {
                    val id = app.repo.addExercise(name, catId, newCat, type)
                    if (id > 0) { showNew = false; onPick(id) } else ctx.toast("NAME ALREADY EXISTS")
                }
            },
        )
    }
    toDelete?.let { ex ->
        ConfirmDialog(
            title = "DELETE EXERCISE",
            message = "Delete ${ex.name} and ALL of its logged sets? This cannot be undone.",
            onConfirm = { scope.launch { app.repo.deleteExercise(ex) }; toDelete = null },
            onDismiss = { toDelete = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewExerciseDialog(
    initialName: String,
    categories: List<Category>,
    preselect: Long?,
    onDismiss: () -> Unit,
    onCreate: (name: String, categoryId: Long?, newCategory: String, type: ExerciseType) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var catId by remember { mutableStateOf(preselect ?: categories.firstOrNull()?.id) }
    var newCat by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(ExerciseType.WEIGHT_REPS) }

    PunkDialog("NEW EXERCISE", onDismiss) {
        Text("NAME", style = T.caps)
        PunkField(name, { name = it }, Modifier.fillMaxWidth(), placeholder = "e.g. Cable fly")
        Spacer(Modifier.height(14.dp))
        Text("CATEGORY", style = T.caps)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            categories.forEach { c ->
                BoxChip(
                    c.name.uppercase(), selected = newCat.isBlank() && catId == c.id, onClick = { catId = c.id; newCat = "" },
                    selBg = catColor(c.id), selFg = onColor(catColor(c.id)),
                )
            }
        }
        PunkField(newCat, { newCat = it }, Modifier.fillMaxWidth(), placeholder = "or type a new category")
        Spacer(Modifier.height(14.dp))
        Text("TRACKING TYPE", style = T.caps)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ExerciseType.entries.forEach { t -> BoxChip(t.label, selected = type == t, onClick = { type = t }) }
        }
        Spacer(Modifier.height(16.dp))
        Row {
            PunkButton("CANCEL", onDismiss, Modifier.weight(1f), BtnStyle.SECONDARY)
            Spacer(Modifier.width(8.dp))
            PunkButton(
                "CREATE",
                { onCreate(name.trim(), catId, newCat.trim(), type) },
                Modifier.weight(1f),
                enabled = name.isNotBlank() && (catId != null || newCat.isNotBlank()),
            )
        }
    }
}
