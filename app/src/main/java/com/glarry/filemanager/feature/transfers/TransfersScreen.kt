package com.glarry.filemanager.feature.transfers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.glarry.filemanager.core.common.Formatters
import com.glarry.filemanager.core.design.AccentBlue
import com.glarry.filemanager.core.design.DangerRed
import com.glarry.filemanager.core.design.EmptyStateView
import com.glarry.filemanager.core.design.SuccessGreen
import com.glarry.filemanager.core.design.TextPrimary
import com.glarry.filemanager.core.design.TextSecondary
import com.glarry.filemanager.core.design.TextTertiary
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassPreset
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassProgressBar
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassSurface
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassTopBar
import com.glarry.filemanager.core.design.liquidglass.LocalLiquidBottomInset
import com.glarry.filemanager.core.design.liquidglass.liquidGlassCard
import com.glarry.filemanager.domain.model.TransferDirection
import com.glarry.filemanager.domain.model.TransferJob
import com.glarry.filemanager.domain.model.TransferStatus

@Composable
fun TransfersScreen(
    viewModel: TransfersViewModel,
    onBack: () -> Unit
) {
    val transfers by viewModel.transfers.collectAsState()
    val bottomInset = LocalLiquidBottomInset.current
    val active = transfers.filter {
        it.status == TransferStatus.RUNNING || it.status == TransferStatus.QUEUED
    }
    val finished = transfers.size - active.size

    Column(Modifier.fillMaxSize()) {
        LiquidGlassTopBar(
            title = "Transfer Center",
            subtitle = if (active.isEmpty()) "Nothing running" else "${active.size} active",
            onBack = onBack,
            actions = {
                if (finished > 0) {
                    TextButton(onClick = { viewModel.clearFinished() }) {
                        Text("Clear done", color = AccentBlue, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        )

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (transfers.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Rounded.SwapVert,
                    title = "No transfers yet",
                    message = "Uploads, downloads and large file copies keep running here — even when you leave the app."
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = bottomInset),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (active.isNotEmpty()) {
                        item(key = "active_header") { SectionLabel("Active") }
                        items(active, key = { it.id }, contentType = { "transfer" }) { job ->
                            TransferCard(job, viewModel)
                        }
                    }
                    if (finished > 0) {
                        item(key = "finished_header", contentType = { "header" }) { SectionLabel("Finished") }
                        items(
                            transfers.filter {
                                it.status != TransferStatus.RUNNING && it.status != TransferStatus.QUEUED
                            },
                            key = { it.id },
                            contentType = { "transfer" }
                        ) { job ->
                            TransferCard(job, viewModel)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = TextSecondary,
        modifier = Modifier.padding(start = 6.dp, top = 6.dp, bottom = 2.dp)
    )
}

@Composable
private fun TransferCard(job: TransferJob, viewModel: TransfersViewModel) {
    LiquidGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        cornerRadius = 22.dp,
        preset = LiquidGlassPreset.Card,
        useLiveBackdrop = false
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(44.dp)
                        .liquidGlassCard(shape = RoundedCornerShape(14.dp), elevated = true),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        iconFor(job),
                        contentDescription = null,
                        tint = tintFor(job.status),
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        job.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        subtitle(job),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                when (job.status) {
                    TransferStatus.RUNNING -> CircularProgressIndicator(
                        Modifier.size(22.dp), color = AccentBlue, strokeWidth = 2.dp
                    )
                    TransferStatus.COMPLETED -> Icon(
                        Icons.Rounded.CheckCircle, null, tint = SuccessGreen, modifier = Modifier.size(24.dp)
                    )
                    TransferStatus.FAILED -> Icon(
                        Icons.Rounded.ErrorOutline, null, tint = DangerRed, modifier = Modifier.size(24.dp)
                    )
                    else -> Icon(
                        Icons.Rounded.SwapVert, null, tint = TextTertiary, modifier = Modifier.size(24.dp)
                    )
                }
            }

            if (job.status == TransferStatus.RUNNING || job.status == TransferStatus.QUEUED) {
                Spacer(Modifier.height(12.dp))
                LiquidGlassProgressBar(
                    progress = if (job.status == TransferStatus.QUEUED) 0f else job.progress,
                    height = 8.dp
                )
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (job.totalBytes > 0) {
                            "${Formatters.formatFileSize(job.transferredBytes)} of ${Formatters.formatFileSize(job.totalBytes)}"
                        } else {
                            Formatters.formatFileSize(job.transferredBytes)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { viewModel.cancel(job.id) }) {
                        Text("Cancel", color = DangerRed, fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                if (job.errorMessage != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        job.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = DangerRed,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (job.status == TransferStatus.FAILED || job.status == TransferStatus.CANCELLED) {
                        TextButton(onClick = { viewModel.retry(job.id) }) {
                            Icon(Icons.Rounded.Refresh, null, tint = AccentBlue, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Retry", color = AccentBlue, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    TextButton(onClick = { viewModel.remove(job.id) }) {
                        Icon(Icons.Rounded.Delete, null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Remove", color = TextSecondary)
                    }
                }
            }
        }
    }
}

private fun iconFor(job: TransferJob): ImageVector = when (job.direction) {
    TransferDirection.UPLOAD -> Icons.Rounded.CloudUpload
    TransferDirection.DOWNLOAD -> Icons.Rounded.CloudDownload
    TransferDirection.LOCAL_MOVE -> Icons.Rounded.DriveFileMove
    TransferDirection.LOCAL_COPY -> Icons.Rounded.ContentCopy
}

@Composable
private fun tintFor(status: TransferStatus) = when (status) {
    TransferStatus.COMPLETED -> SuccessGreen
    TransferStatus.FAILED -> DangerRed
    TransferStatus.CANCELLED -> TextTertiary
    else -> AccentBlue
}

private fun subtitle(job: TransferJob): String {
    val direction = when (job.direction) {
        TransferDirection.UPLOAD -> "Uploading to Google Drive"
        TransferDirection.DOWNLOAD -> "Downloading from Google Drive"
        TransferDirection.LOCAL_MOVE -> "Moving on this device"
        TransferDirection.LOCAL_COPY -> "Copying on this device"
    }
    val state = when (job.status) {
        TransferStatus.QUEUED -> "Queued"
        TransferStatus.RUNNING -> "In progress"
        TransferStatus.COMPLETED -> "Completed"
        TransferStatus.FAILED -> "Failed"
        TransferStatus.CANCELLED -> "Cancelled"
        TransferStatus.PAUSED -> "Paused"
    }
    return "$direction • $state"
}
