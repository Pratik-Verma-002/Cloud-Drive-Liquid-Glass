package com.glarry.filemanager.feature.drives

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.work.WorkInfo
import com.glarry.filemanager.data.backup.BackupRules
import com.glarry.filemanager.data.backup.PhoneBackupManager
import com.glarry.filemanager.core.common.Formatters
import com.glarry.filemanager.core.design.AccentBlue
import com.glarry.filemanager.core.design.glarryCheckboxColors
import com.glarry.filemanager.core.design.glarryPrimaryButtonColors
import com.glarry.filemanager.core.design.glarryRadioColors
import kotlinx.coroutines.flow.flowOf
import java.util.UUID

@Composable
fun PhoneBackupDialog(email: String, currentFolderId: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val manager = remember(context) { PhoneBackupManager(context) }
    var workId by remember { mutableStateOf(manager.lastWorkId()) }
    var tree by remember { mutableStateOf<String?>(null) }
    var entire by remember { mutableStateOf(manager.canBackUpEntireStorage()) }
    var useCurrent by remember { mutableStateOf(false) }
    var newFolder by remember { mutableStateOf(true) }
    var folderName by remember { mutableStateOf(BackupRules.DEFAULT_BACKUP_FOLDER) }
    var organized by remember { mutableStateOf(true) }
    var includeArchives by remember { mutableStateOf(true) }
    var wifiOnly by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reviewJob by remember { mutableStateOf<String?>(null) }
    val infoFlow = remember(workId) {
        workId?.let { manager.info(it) } ?: flowOf<WorkInfo?>(null)
    }
    val info by infoFlow.collectAsState(initial = null)
    val running = info?.state == WorkInfo.State.RUNNING || info?.state == WorkInfo.State.ENQUEUED ||
        info?.state == WorkInfo.State.BLOCKED
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            if (manager.retainTree(uri)) {
                tree = uri.toString()
                entire = false
                error = null
            } else error = "This folder cannot retain access. Choose another folder."
        }
    }
    val palette = com.glarry.filemanager.core.design.LocalGlarryPalette.current
    val dialogBg = if (palette.isDark) androidx.compose.ui.graphics.Color(0xFF0E1A30).copy(alpha = 0.94f) else androidx.compose.ui.graphics.Color(0xFFF6FAFF).copy(alpha = 0.96f)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dialogBg,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
        title = { Text("Back up phone storage") },
        text = {
            Column(
                Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Drive account: $email")
                Text("Organizes photos, screenshots, videos, music, PDFs, docs, apps & archives into Backup Data subfolders. Originals stay safe on your phone.")
                if (info != null) {
                    val state = info!!.state
                    val data = if (state.isFinished) info!!.outputData else info!!.progress
                    Text(when (state) {
                        WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> "Waiting for a connection"
                        WorkInfo.State.RUNNING -> "Backing up"
                        WorkInfo.State.SUCCEEDED -> if (data.getInt("failed", 0) == 0) "Backup verified" else "Backup finished with failures"
                        WorkInfo.State.CANCELLED -> "Backup stopped"
                        WorkInfo.State.FAILED -> "Backup failed"
                    })
                    Text("Verified: ${data.getInt("verified", 0)}   Failed: ${data.getInt("failed", 0)}")
                    if (data.getInt("excluded", 0) > 0) Text("Excluded folders or links: ${data.getInt("excluded", 0)}")
                    val pct = data.getInt("percent", -1)
                    if (pct in 0..100) {
                        val totalFiles = data.getInt("totalFiles", 0)
                        val doneFiles = data.getInt("doneFiles", 0)
                        val countNote = if (totalFiles > 0) "$doneFiles/$totalFiles files" else null
                        Text(Formatters.formatProgressSummary(pct, countNote))
                    }
                    data.getString("current")?.let { Text(it) }
                    if (data.getLong("total", 0) > 0) {
                        Text("${Formatters.formatFileSize(data.getLong("bytes", 0))} / ${Formatters.formatFileSize(data.getLong("total", 0))}")
                    }
                    data.getString("message")?.takeIf { it.isNotBlank() }?.let { Text(it) }
                    if (data.getInt("verified", 0) > 0 && !running) {
                        TextButton(onClick = { reviewJob = manager.lastConfig()?.id }) {
                            Text("Review verified files to free space")
                        }
                    }
                    if (running) TextButton(onClick = { workId?.let(manager::cancel) }) { Text("Pause backup") }
                    else if (state != WorkInfo.State.SUCCEEDED || data.getInt("failed", 0) > 0) {
                        TextButton(onClick = {
                            manager.lastConfig()?.let { workId = manager.resume(it) }
                        }) { Text(if (state == WorkInfo.State.CANCELLED) "Resume backup" else "Retry same backup") }
                    }
                }
                if (!running) {
                    Text("Source")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            entire,
                            onClick = { entire = true },
                            enabled = manager.canBackUpEntireStorage(),
                            colors = glarryRadioColors()
                        )
                        Text("Smart backup (Images, Videos, Music, PDFs, Docs, Apps)")
                    }
                    if (!manager.canBackUpEntireStorage()) Text("Smart full backup needs All files access permission.")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(!entire && tree != null, onClick = { picker.launch(null) }, colors = glarryRadioColors())
                        TextButton(onClick = { picker.launch(null) }) {
                            Text(if (tree == null) "Choose specific folder" else "Change specific folder")
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(organized, onCheckedChange = { organized = it }, colors = glarryCheckboxColors())
                        Text("Sort into Backup Data category folders")
                    }
                    if (organized) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(includeArchives, onCheckedChange = { includeArchives = it }, colors = glarryCheckboxColors())
                            Text("Include Archives (ZIP/RAR/7Z)")
                        }
                    }
                    Text("Destination")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(!useCurrent, onClick = { useCurrent = false }, colors = glarryRadioColors())
                        Text("My Drive root")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(useCurrent, onClick = { useCurrent = true }, colors = glarryRadioColors())
                        Text("Current Drive folder")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(newFolder, onCheckedChange = { newFolder = it }, colors = glarryCheckboxColors())
                        Text("Create a backup folder")
                    }
                    if (newFolder) OutlinedTextField(folderName, { folderName = it },
                        modifier = Modifier.fillMaxWidth(), label = { Text("Folder name") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(wifiOnly, onCheckedChange = { wifiOnly = it }, colors = glarryCheckboxColors())
                        Text("Wi-Fi / unmetered only")
                    }
                    error?.let { Text(it) }
                    Button(
                        onClick = {
                            try {
                                workId = manager.start(
                                    email = email,
                                    treeUri = tree,
                                    entireStorage = entire,
                                    parentId = if (useCurrent) currentFolderId else "root",
                                    newFolderName = if (newFolder) folderName else null,
                                    wifiOnly = wifiOnly,
                                    organized = organized,
                                    includeArchives = includeArchives
                                )
                                error = null
                            } catch (e: Exception) { error = e.message ?: "Could not start backup" }
                        },
                        enabled = (entire || tree != null) && (!newFolder || folderName.isNotBlank()),
                        colors = glarryPrimaryButtonColors()
                    ) {
                        Text("Start backup")
                    }
                    Text("If internet drops, backup pauses and resumes automatically from where it stopped. Uploaded files appear live in Drives immediately.")
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
    reviewJob?.let { job ->
        BackupReviewDialog(job, onDismiss = { reviewJob = null })
    }
}
