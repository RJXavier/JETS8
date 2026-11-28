package com.rjxavier.repcore.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import com.rjxavier.repcore.data.Category
import com.rjxavier.repcore.data.Exercise
import com.rjxavier.repcore.data.ExerciseType
import com.rjxavier.repcore.ui.components.*
import com.rjxavier.repcore.ui.theme.T
import com.rjxavier.repcore.ui.theme.Y2K
import com.rjxavier.repcore.ui.theme.catColor
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PickerScreen(onBack: () -> Unit, onPick: (Long) -> Unit) {
    val app = rememberApp()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val exercises by app.repo.exercises.collectAsState(initial = emptyList())
    val categories by app.repo.categories.collectAsState(initial = emptyList())
    val catMap = remember(categories) { categories.associateBy { it.id } }

    var query by remember { mutableStateOf("") }
    var catFilter by remember { mutableStateOf<Long?>(null) }
    var showNew by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Exercise?>(null) }

    val filtered = remember(exercises, query, catFilter) {
        exercises.filter { (catFilter == null || it.categoryId == catFilter) && it.name.contains(query.trim(), ignoreCase = true) }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("SELECT EXERCISE", "DATABASE // ${exercises.size} ENTRIES", onBack) {
            SquareBtn("+") { showNew = true }
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Y2KField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = "SEARCH EXERCISES…")
            Spacer(Modifier.height(10.dp))
            ChipRow(listOf("ALL") + categories.map { it.name.uppercase() }, selected = categories.indexOfFirst { it.id == catFilter } + 1) { i ->
                catFilter = if (i == 0) null else categories[i - 1].id
            }
        }
        HLine()
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
            items(filtered, key = { it.id }) { ex ->
                val cat = catMap[ex.categoryId]
                Row(
                    Modifier
                        .fillMaxWidth()
                        .combinedClickable(onClick = { onPick(ex.id) }, onLongClick = { toDelete = ex })
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.width(3.dp).height(30.dp).background(catColor(ex.categoryId)))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(ex.name.uppercase(), style = T.bodyBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${cat?.name?.uppercase() ?: "—"} // ${ex.type.label}", style = T.tiny)
                    }
                    Text("▶", style = T.label.copy(color = Y2K.Yellow))
                }
                HLine()
            }
            if (filtered.isEmpty()) {
                item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("NO MATCH IN DATABASE", style = T.label)
                        Spacer(Modifier.height(10.dp))
                        Y2KButton("+ CREATE \"${query.trim().uppercase()}\"", { showNew = true }, style = BtnStyle.GHOST)
                    }
                }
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

    Y2KDialog("NEW EXERCISE", onDismiss) {
        Text("NAME", style = T.label)
        Spacer(Modifier.height(6.dp))
        Y2KField(name, { name = it }, Modifier.fillMaxWidth(), placeholder = "E.G. CABLE FLY")
        Spacer(Modifier.height(14.dp))
        Text("CATEGORY", style = T.label)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            categories.forEach { c ->
                Y2KChip(c.name.uppercase(), selected = newCat.isBlank() && catId == c.id, onClick = { catId = c.id; newCat = "" }, color = catColor(c.id))
            }
        }
        Spacer(Modifier.height(8.dp))
        Y2KField(newCat, { newCat = it }, Modifier.fillMaxWidth(), placeholder = "OR TYPE A NEW CATEGORY…")
        Spacer(Modifier.height(14.dp))
        Text("TRACKING TYPE", style = T.label)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ExerciseType.entries.forEach { t -> Y2KChip(t.label, selected = type == t, onClick = { type = t }) }
        }
        Spacer(Modifier.height(18.dp))
        Row {
            Y2KButton("CANCEL", onDismiss, Modifier.weight(1f), BtnStyle.GHOST)
            Spacer(Modifier.width(8.dp))
            Y2KButton(
                "CREATE",
                { onCreate(name.trim(), catId, newCat.trim(), type) },
                Modifier.weight(1f),
                enabled = name.isNotBlank() && (catId != null || newCat.isNotBlank()),
            )
        }
    }
}
