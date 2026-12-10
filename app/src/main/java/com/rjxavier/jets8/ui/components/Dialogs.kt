package com.rjxavier.jets8.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.rjxavier.jets8.ui.theme.Punk
import com.rjxavier.jets8.ui.theme.T

/** Dialog with a halftone title band and a red rule, like the screen headers. */
@Composable
fun PunkDialog(
    title: String,
    onDismiss: () -> Unit,
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().inked(fill = Punk.Screen, offset = 4.dp)) {
            Column(Modifier.fillMaxWidth().headerTexture().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(title.uppercase(), style = T.head)
            }
            InkLine(3.dp, Punk.Red)
            Column(
                Modifier
                    .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    .padding(16.dp),
            ) { content() }
        }
    }
}

/** Yes/no dialog for actions that can't be undone. */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String = "DELETE",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    PunkDialog(title, onDismiss) {
        Text(message, style = T.body)
        Spacer(Modifier.height(18.dp))
        Row {
            PunkButton("CANCEL", onDismiss, Modifier.weight(1f), BtnStyle.SECONDARY)
            Spacer(Modifier.width(8.dp))
            PunkButton(confirmText, onConfirm, Modifier.weight(1f))
        }
    }
}
