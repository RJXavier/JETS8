package com.rjxavier.jets8.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import com.rjxavier.jets8.data.Category
import com.rjxavier.jets8.data.Exercise
import com.rjxavier.jets8.data.ExerciseType
import com.rjxavier.jets8.ui.components.BoxChip
import com.rjxavier.jets8.ui.components.Callout
import com.rjxavier.jets8.ui.components.BtnStyle
import com.rjxavier.jets8.ui.components.ConfirmDialog
import com.rjxavier.jets8.ui.components.FieldLabel
import com.rjxavier.jets8.ui.components.PunkButton
import com.rjxavier.jets8.ui.components.PunkDialog
import com.rjxavier.jets8.ui.components.PunkField
import com.rjxavier.jets8.ui.theme.catColor
/**
 * Create a new exercise, or edit one when [editing] is given: name, category (or a new one) and
 * tracking type. Editing also offers DELETE, which asks once more because it removes every
 * logged set of that exercise.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExerciseDialog(
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (name: String, categoryId: Long?, newCategory: String, type: ExerciseType) -> Unit,
    editing: Exercise? = null,
    loggedSets: Int = 0,
    initialName: String = "",
    preselect: Long? = null,
    onDelete: (() -> Unit)? = null,
) {
    var name by remember { mutableStateOf(editing?.name ?: initialName) }
    var catId by remember { mutableStateOf(editing?.categoryId ?: preselect ?: categories.firstOrNull()?.id) }
    var newCat by remember { mutableStateOf("") }
    var addingCat by remember { mutableStateOf(false) }
    var type by remember { mutableStateOf(editing?.type ?: ExerciseType.WEIGHT_REPS) }
    var confirmDelete by remember { mutableStateOf(false) }

    PunkDialog(if (editing != null) "EDIT EXERCISE" else "NEW EXERCISE", onDismiss) {
        FieldLabel("NAME")
        PunkField(name, { name = it.take(60) }, Modifier.fillMaxWidth(), placeholder = "e.g. Cable fly")
        Spacer(Modifier.height(14.dp))
        FieldLabel("CATEGORY")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            categories.forEach { c ->
                BoxChip(
                    c.name.uppercase(), selected = newCat.isBlank() && catId == c.id, onClick = { catId = c.id; newCat = "" },
                    swatch = catColor(c.id),
                )
            }
            // A dashed chip that opens a field, instead of a bare underline under the list.
            if (!addingCat && newCat.isBlank()) BoxChip("+ NEW CATEGORY", false, { addingCat = true }, dashed = true)
        }
        if (addingCat || newCat.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            val focus = remember { androidx.compose.ui.focus.FocusRequester() }
            LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
            PunkField(newCat, { newCat = it.take(30) }, Modifier.fillMaxWidth().focusRequester(focus), placeholder = "new category name", boxed = true)
        }
        Spacer(Modifier.height(14.dp))
        FieldLabel("TRACKING TYPE")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ExerciseType.entries.forEach { t -> BoxChip(t.label, selected = type == t, onClick = { type = t }) }
        }
        if (editing != null && loggedSets > 0 && type != editing.type) {
            Spacer(Modifier.height(8.dp))
            Callout("$loggedSets logged sets keep their numbers. Values the new type doesn't use stay saved but hidden.")
        }
        Spacer(Modifier.height(16.dp))
        Row {
            PunkButton("CANCEL", onDismiss, Modifier.weight(1f), BtnStyle.SECONDARY)
            Spacer(Modifier.width(8.dp))
            PunkButton(
                if (editing != null) "SAVE" else "CREATE",
                { onSave(name.trim(), catId, newCat.trim(), type) },
                Modifier.weight(1f),
                enabled = name.isNotBlank() && (catId != null || newCat.isNotBlank()),
            )
        }
        if (onDelete != null) {
            Spacer(Modifier.height(10.dp))
            PunkButton("DELETE EXERCISE", { confirmDelete = true }, Modifier.fillMaxWidth(), BtnStyle.DANGER)
        }
    }

    if (confirmDelete && editing != null && onDelete != null) {
        ConfirmDialog(
            title = "DELETE EXERCISE",
            message = if (loggedSets > 0) "Delete ${editing.name} and all $loggedSets of its logged sets? This can't be undone."
            else "Delete ${editing.name}?",
            onConfirm = { confirmDelete = false; onDelete() },
            onDismiss = { confirmDelete = false },
        )
    }
}
