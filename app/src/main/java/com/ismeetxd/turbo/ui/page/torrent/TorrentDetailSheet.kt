package com.ismeetxd.turbo.ui.page.torrent

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ismeetxd.turbo.torrent.FilePriorityLevel
import com.ismeetxd.turbo.torrent.TorrentItemState
import com.ismeetxd.turbo.torrent.formatBytes
import com.ismeetxd.turbo.torrent.formatEta
import com.ismeetxd.turbo.torrent.formatSpeed
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TorrentDetailSheet(
    torrent: TorrentItemState,
    pieceStates: BooleanArray,
    onDismiss: () -> Unit,
    onPauseResume: () -> Unit,
    onForceRecheck: () -> Unit,
    onForceReannounce: () -> Unit,
    onSetSequential: (Boolean) -> Unit,
    onSetFirstLast: (Boolean) -> Unit,
    onSetFilePriority: (Int, FilePriorityLevel) -> Unit,
    onSetSpeedLimits: (Int, Int) -> Unit,
    onSetTag: (String) -> Unit,
    onAddTracker: (String) -> Unit,
    onRemoveTracker: (String) -> Unit,
    onRemove: (deleteFiles: Boolean) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Info", "Files (${torrent.files.size})", "Trackers (${torrent.trackers.size})", "Peers (${torrent.peerList.size})", "Pieces")

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Text(
                text = torrent.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${torrent.state.name} • ${(torrent.progress * 100).toInt()}% • ↓ ${formatSpeed(torrent.downloadRate)} • ↑ ${formatSpeed(torrent.uploadRate)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { torrent.progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))

            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 0.dp) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title, maxLines = 1) },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            when (selectedTab) {
                0 ->
                    InfoTab(
                        torrent = torrent,
                        onPauseResume = onPauseResume,
                        onForceRecheck = onForceRecheck,
                        onForceReannounce = onForceReannounce,
                        onSetSequential = onSetSequential,
                        onSetFirstLast = onSetFirstLast,
                        onSetSpeedLimits = onSetSpeedLimits,
                        onSetTag = onSetTag,
                        onRemove = onRemove,
                    )
                1 -> FilesTab(torrent = torrent, onSetFilePriority = onSetFilePriority)
                2 ->
                    TrackersTab(
                        torrent = torrent,
                        onAddTracker = onAddTracker,
                        onRemoveTracker = onRemoveTracker,
                    )
                3 -> PeersTab(torrent = torrent)
                4 -> PiecesTab(torrent = torrent, pieceStates = pieceStates)
            }
        }
    }
}

@Composable
private fun InfoTab(
    torrent: TorrentItemState,
    onPauseResume: () -> Unit,
    onForceRecheck: () -> Unit,
    onForceReannounce: () -> Unit,
    onSetSequential: (Boolean) -> Unit,
    onSetFirstLast: (Boolean) -> Unit,
    onSetSpeedLimits: (Int, Int) -> Unit,
    onSetTag: (String) -> Unit,
    onRemove: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var dlLimit by remember(torrent.downloadLimitKb) { mutableStateOf(torrent.downloadLimitKb.toString()) }
    var ulLimit by remember(torrent.uploadLimitKb) { mutableStateOf(torrent.uploadLimitKb.toString()) }
    var tagText by remember(torrent.tag) { mutableStateOf(torrent.tag) }
    var deleteFiles by remember { mutableStateOf(false) }

    val dateStr = remember(torrent.addedAt) {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(torrent.addedAt))
    }

    Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DetailRow("InfoHash", torrent.infoHash)
        DetailRow("Save Path", torrent.savePath)
        DetailRow("Size", "${formatBytes(torrent.totalDone)} / ${formatBytes(torrent.totalWanted)}")
        DetailRow("Uploaded", "${formatBytes(torrent.totalUploaded)} (Ratio ${String.format("%.2f", torrent.shareRatio)})")
        DetailRow("Swarm", "Seeds ${torrent.seeds}/${torrent.totalSeeds} • Peers ${torrent.peers}/${torrent.totalPeers}")
        DetailRow("ETA", formatEta(torrent.etaSeconds))
        DetailRow("Added", dateStr)
        if (!torrent.errorMessage.isNullOrBlank()) {
            DetailRow("Error", torrent.errorMessage)
        }

        HorizontalDivider(Modifier.padding(vertical = 4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Sequential download", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = torrent.isSequential, onCheckedChange = onSetSequential)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("First & last piece priority", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = torrent.isFirstLastPriority, onCheckedChange = onSetFirstLast)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = tagText,
                onValueChange = { tagText = it },
                label = { Text("Tag") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = { onSetTag(tagText) }) { Text("Set") }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = dlLimit,
                onValueChange = { dlLimit = it },
                label = { Text("DL KB/s") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = ulLimit,
                onValueChange = { ulLimit = it },
                label = { Text("UL KB/s") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = { onSetSpeedLimits(dlLimit.toIntOrNull() ?: 0, ulLimit.toIntOrNull() ?: 0) }
            ) {
                Text("Apply")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onPauseResume, modifier = Modifier.weight(1f)) {
                Text(if (torrent.isPaused) "Resume" else "Pause")
            }
            OutlinedButton(onClick = onForceRecheck, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.Refresh, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Recheck")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onForceReannounce, modifier = Modifier.weight(1f)) {
                Text("Reannounce")
            }
            OutlinedButton(
                onClick = {
                    clipboard.setText(AnnotatedString(torrent.magnetUri))
                    Toast.makeText(context, "Magnet copied", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Magnet")
            }
        }

        HorizontalDivider(Modifier.padding(vertical = 4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = deleteFiles, onCheckedChange = { deleteFiles = it })
            Text("Also delete downloaded files", style = MaterialTheme.typography.bodySmall)
        }
        Button(
            onClick = { onRemove(deleteFiles) },
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Outlined.Delete, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Remove Torrent")
        }
    }
}

@Composable
private fun FilesTab(
    torrent: TorrentItemState,
    onSetFilePriority: (Int, FilePriorityLevel) -> Unit,
) {
    if (torrent.files.isEmpty()) {
        Text("Waiting for torrent metadata…", modifier = Modifier.padding(16.dp))
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(torrent.files, key = { it.index }) { file ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                    Text(
                        file.name,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${formatBytes(file.downloaded)} / ${formatBytes(file.size)} (${(file.progress * 100).toInt()}%)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(progress = { file.progress }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilePriorityLevel.entries.forEach { level ->
                            OutlinedButton(
                                onClick = { onSetFilePriority(file.index, level) },
                                enabled = file.priority != level,
                            ) {
                                Text(level.label, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackersTab(
    torrent: TorrentItemState,
    onAddTracker: (String) -> Unit,
    onRemoveTracker: (String) -> Unit,
) {
    var newTracker by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newTracker,
                onValueChange = { newTracker = it },
                label = { Text("Add tracker URL") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    if (newTracker.isNotBlank()) {
                        onAddTracker(newTracker)
                        newTracker = ""
                    }
                }
            ) {
                Text("Add")
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(torrent.trackers) { tr ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tr.url, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Tier ${tr.tier} • ${tr.message}", style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = { onRemoveTracker(tr.url) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Remove tracker")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PeersTab(torrent: TorrentItemState) {
    if (torrent.peerList.isEmpty()) {
        Text("No active peers connected.", modifier = Modifier.padding(16.dp))
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(torrent.peerList) { peer ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(peer.ip, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodySmall)
                        Text("${peer.client} • ${(peer.progress * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                    }
                    Text(
                        "↓ ${formatSpeed(peer.downloadSpeed)}\n↑ ${formatSpeed(peer.uploadSpeed)}",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun PiecesTab(torrent: TorrentItemState, pieceStates: BooleanArray) {
    val activeColor = MaterialTheme.colorScheme.primary
    val emptyColor = MaterialTheme.colorScheme.surfaceVariant
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(
            "Pieces: ${torrent.completedPieces} / ${torrent.totalPieces} (${formatBytes(torrent.pieceLength.toLong())} each)",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(10.dp))
        if (pieceStates.isEmpty()) {
            Text("Piece map unavailable until metadata is loaded.", style = MaterialTheme.typography.bodySmall)
        } else {
            val cols = 32
            val rows = ((pieceStates.size + cols - 1) / cols).coerceAtMost(24)
            Canvas(modifier = Modifier.fillMaxWidth().height((rows * 12).dp)) {
                val cellW = size.width / cols
                val cellH = size.height / rows
                val totalCells = (rows * cols).coerceAtMost(pieceStates.size)
                val step = (pieceStates.size.toFloat() / totalCells.coerceAtLeast(1)).coerceAtLeast(1f)
                for (i in 0 until totalCells) {
                    val idx = (i * step).toInt().coerceIn(0, pieceStates.lastIndex)
                    val col = i % cols
                    val row = i / cols
                    drawRect(
                        color = if (pieceStates[idx]) activeColor else emptyColor,
                        topLeft = Offset(col * cellW + 1f, row * cellH + 1f),
                        size = Size((cellW - 2f).coerceAtLeast(1f), (cellH - 2f).coerceAtLeast(1f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
}
