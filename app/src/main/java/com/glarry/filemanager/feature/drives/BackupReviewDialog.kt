package com.glarry.filemanager.feature.drives

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.glarry.filemanager.GlarryApp
import com.glarry.filemanager.core.design.glarryCheckboxColors
import com.glarry.filemanager.data.backup.BackupReceipt
import com.glarry.filemanager.data.backup.BackupReceipts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun BackupReviewDialog(job: String, onDismiss: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val store = remember(context) { BackupReceipts(context) }
    val provider = (context as GlarryApp).container.repository.driveProvider
    val scope = rememberCoroutineScope()
    var rows by remember(job) { mutableStateOf<List<BackupReceipt>>(emptyList()) }
    var selected by remember(job) { mutableStateOf<Set<String>>(emptySet()) }
    var offset by remember(job) { mutableStateOf(0) }
    var reload by remember(job) { mutableStateOf(0) }
    var more by remember(job) { mutableStateOf(true) }
    var confirm by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(job, offset, reload) {
        try {
            val page = withContext(Dispatchers.IO) { store.page(job, offset) }
            rows = if (offset == 0) page else rows + page
            more = page.size == 100
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            message = "Could not load backup receipts"
        }
    }
    val palette = com.glarry.filemanager.core.design.LocalGlarryPalette.current
    val dialogBg = if (palette.isDark) androidx.compose.ui.graphics.Color(0xFF0E1A30).copy(alpha = 0.94f) else androidx.compose.ui.graphics.Color(0xFFF6FAFF).copy(alpha = 0.96f)
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = dialogBg,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
        title = { Text("Review verified files") },
        text = {
            Column {
                Text("Select originals to permanently delete. Each Drive copy and original will be checked again.")
                TextButton(onClick = { selected = rows.map { it.id }.toSet() }, enabled = !busy) {
                    Text("Select loaded files")
                }
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(rows, key = { it.id }) { row ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                row.id in selected,
                                onCheckedChange = { checked ->
                                    selected = if (checked) selected + row.id else selected - row.id
                                },
                                enabled = !busy,
                                colors = glarryCheckboxColors()
                            )
                            Text(row.name)
                        }
                    }
                    if (more) item {
                        TextButton(onClick = { offset += 100 }, enabled = !busy) { Text("Load more") }
                    }
                }
                message?.let { Text(it) }
            }
        },
        confirmButton = {
            TextButton(onClick = { confirm = true }, enabled = selected.isNotEmpty() && !busy) {
                Text(if (busy) "Checking…" else "Delete selected")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Close") } }
    )
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        containerColor = dialogBg,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
        title = { Text("Permanently delete originals?") },
        text = { Text("Delete ${selected.size} selected files from the phone after verifying their Drive copies? This cannot be undone.") },
        confirmButton = {
            TextButton(onClick = {
                confirm = false
                busy = true
                scope.launch {
                    var deleted = 0
                    var failed = 0
                    val removed = mutableSetOf<String>()
                    for (row in rows.filter { it.id in selected }) {
                        if (store.deleteOriginal(row, provider).isSuccess) {
                            deleted++
                            removed.add(row.id)
                        } else failed++
                    }
                    rows = rows.filterNot { it.id in removed }
                    selected = emptySet()
                    message = "Deleted $deleted originals. $failed could not be deleted."
                    offset = 0
                    reload++
                    busy = false
                }
            }) { Text("Verify and delete") }
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
    )
}
