package com.ismeetxd.turbo.ui.page.torrent

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ismeetxd.turbo.torrent.EncryptionMode
import com.ismeetxd.turbo.torrent.ProxyMode
import com.ismeetxd.turbo.torrent.RssFeedConfig
import com.ismeetxd.turbo.torrent.RssFeedItem
import com.ismeetxd.turbo.torrent.TorrentSettings
import java.io.File

@Composable
fun AddTorrentDialog(
    initialMagnet: String = "",
    defaultSavePath: String,
    onDismiss: () -> Unit,
    onAddMagnet: (magnet: String, savePath: String, sequential: Boolean, paused: Boolean, tag: String) -> Unit,
    onPickTorrentFile: (uri: Uri, savePath: String, sequential: Boolean, paused: Boolean, tag: String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var magnetText by remember(initialMagnet) { mutableStateOf(initialMagnet) }
    var savePath by remember(defaultSavePath) { mutableStateOf(defaultSavePath) }
    var tag by remember { mutableStateOf("") }
    var sequential by remember { mutableStateOf(false) }
    var startPaused by remember { mutableStateOf(false) }

    val filePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                onPickTorrentFile(uri, savePath, sequential, startPaused, tag)
            }
        }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Torrent") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = magnetText,
                    onValueChange = { magnetText = it },
                    label = { Text("Magnet URI or SHA-1 Hash") },
                    placeholder = { Text("magnet:?xt=urn:btih:...") },
                    maxLines = 3,
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                clipboard.getText()?.text?.let { magnetText = it.trim() }
                            }
                        ) {
                            Icon(Icons.Outlined.ContentPaste, contentDescription = "Paste")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("application/x-bittorrent", "*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Open .torrent File")
                }
                OutlinedTextField(
                    value = savePath,
                    onValueChange = { savePath = it },
                    label = { Text("Save path") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = tag,
                    onValueChange = { tag = it },
                    label = { Text("Tag / Category (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = sequential, onCheckedChange = { sequential = it })
                    Text("Sequential download", modifier = Modifier.clickable { sequential = !sequential })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = startPaused, onCheckedChange = { startPaused = it })
                    Text("Add paused", modifier = Modifier.clickable { startPaused = !startPaused })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (magnetText.isNotBlank()) {
                        onAddMagnet(magnetText, savePath, sequential, startPaused, tag)
                    }
                },
                enabled = magnetText.isNotBlank(),
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateTorrentDialog(
    defaultSavePath: String,
    onDismiss: () -> Unit,
    onCreate: (
        source: File,
        output: File,
        trackers: List<String>,
        comment: String,
        isPrivate: Boolean,
        pieceSizeKb: Int,
        seedAfterCreate: Boolean,
    ) -> Unit,
) {
    val context = LocalContext.current
    var sourcePath by remember { mutableStateOf("") }
    var outputPath by remember(defaultSavePath) {
        mutableStateOf(File(defaultSavePath, "created.torrent").absolutePath)
    }
    var trackersText by remember {
        mutableStateOf("udp://tracker.opentrackr.org:1337/announce\nudp://open.stealth.si:80/announce")
    }
    var comment by remember { mutableStateOf("") }
    var isPrivate by remember { mutableStateOf(false) }
    var seedAfterCreate by remember { mutableStateOf(true) }
    val pieceOptions = listOf(0 to "Auto", 256 to "256 KB", 512 to "512 KB", 1024 to "1 MB", 2048 to "2 MB", 4096 to "4 MB")
    var selectedPiece by remember { mutableStateOf(pieceOptions[0]) }
    var pieceExpanded by remember { mutableStateOf(false) }

    val filePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                runCatching {
                    val tempFile = File(context.cacheDir, "torrent_src_${System.currentTimeMillis()}")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        tempFile.outputStream().use { out -> input.copyTo(out) }
                    }
                    sourcePath = tempFile.absolutePath
                }
            }
        }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create .torrent") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = sourcePath,
                    onValueChange = { sourcePath = it },
                    label = { Text("Source file or folder path") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = { filePicker.launch(arrayOf("*/*")) }) {
                            Icon(Icons.Outlined.FolderOpen, contentDescription = "Pick file")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = outputPath,
                    onValueChange = { outputPath = it },
                    label = { Text("Output .torrent path") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = trackersText,
                    onValueChange = { trackersText = it },
                    label = { Text("Trackers (one per line)") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("Comment (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                ExposedDropdownMenuBox(
                    expanded = pieceExpanded,
                    onExpandedChange = { pieceExpanded = it },
                ) {
                    OutlinedTextField(
                        value = selectedPiece.second,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Piece size") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = pieceExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                    )
                    ExposedDropdownMenu(
                        expanded = pieceExpanded,
                        onDismissRequest = { pieceExpanded = false },
                    ) {
                        pieceOptions.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(opt.second) },
                                onClick = {
                                    selectedPiece = opt
                                    pieceExpanded = false
                                },
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isPrivate, onCheckedChange = { isPrivate = it })
                    Text("Private torrent (disable DHT/PEX)")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = seedAfterCreate, onCheckedChange = { seedAfterCreate = it })
                    Text("Start seeding immediately")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val src = File(sourcePath.trim())
                    if (!src.exists()) {
                        Toast.makeText(context, "Source path does not exist", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    onCreate(
                        src,
                        File(outputPath.trim()),
                        trackersText.lines(),
                        comment.trim(),
                        isPrivate,
                        selectedPiece.first,
                        seedAfterCreate,
                    )
                },
                enabled = sourcePath.isNotBlank() && outputPath.isNotBlank(),
            ) {
                Text("Create")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun TorrentSettingsDialog(
    current: TorrentSettings,
    onDismiss: () -> Unit,
    onSave: (TorrentSettings) -> Unit,
) {
    var s by remember(current) { mutableStateOf(current) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Torrent Settings") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = s.defaultSavePath,
                    onValueChange = { s = s.copy(defaultSavePath = it) },
                    label = { Text("Default save folder") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                SettingSwitchRow("DHT (Distributed Hash Table)", s.dhtEnabled) {
                    s = s.copy(dhtEnabled = it)
                }
                SettingSwitchRow("LSD (Local Service Discovery)", s.lsdEnabled) {
                    s = s.copy(lsdEnabled = it)
                }
                SettingSwitchRow("uTP (Micro Transport Protocol)", s.utpEnabled) {
                    s = s.copy(utpEnabled = it)
                }
                SettingSwitchRow("UPnP / NAT-PMP port mapping", s.upnpEnabled) {
                    s = s.copy(upnpEnabled = it)
                }
                SettingSwitchRow("Anonymous mode", s.anonymousMode) {
                    s = s.copy(anonymousMode = it)
                }
                SettingSwitchRow("Wi-Fi only downloads", s.wifiOnly) {
                    s = s.copy(wifiOnly = it)
                }

                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Text("Encryption", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EncryptionMode.entries.forEach { mode ->
                        OutlinedButton(
                            onClick = { s = s.copy(encryptionMode = mode) },
                            enabled = s.encryptionMode != mode,
                        ) {
                            Text(mode.label, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = s.globalDownloadLimitKb.toString(),
                        onValueChange = {
                            s = s.copy(globalDownloadLimitKb = it.toIntOrNull() ?: 0)
                        },
                        label = { Text("Max DL (KB/s, 0=∞)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = s.globalUploadLimitKb.toString(),
                        onValueChange = {
                            s = s.copy(globalUploadLimitKb = it.toIntOrNull() ?: 0)
                        },
                        label = { Text("Max UL (KB/s, 0=∞)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = s.listenPort.toString(),
                        onValueChange = { s = s.copy(listenPort = it.toIntOrNull() ?: 6881) },
                        label = { Text("Listen port") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = s.maxConnections.toString(),
                        onValueChange = { s = s.copy(maxConnections = it.toIntOrNull() ?: 200) },
                        label = { Text("Max connections") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = s.maxActiveDownloads.toString(),
                        onValueChange = {
                            s = s.copy(maxActiveDownloads = it.toIntOrNull() ?: 4)
                        },
                        label = { Text("Active DL") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = s.stopAtRatio.toString(),
                        onValueChange = { s = s.copy(stopAtRatio = it.toFloatOrNull() ?: 0f) },
                        label = { Text("Seed ratio (0=∞)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }

                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Text("Proxy", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProxyMode.entries.forEach { pm ->
                        OutlinedButton(
                            onClick = { s = s.copy(proxyMode = pm) },
                            enabled = s.proxyMode != pm,
                        ) {
                            Text(pm.label, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (s.proxyMode != ProxyMode.NONE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = s.proxyHost,
                            onValueChange = { s = s.copy(proxyHost = it) },
                            label = { Text("Proxy host") },
                            singleLine = true,
                            modifier = Modifier.weight(2f),
                        )
                        OutlinedTextField(
                            value = s.proxyPort.toString(),
                            onValueChange = { s = s.copy(proxyPort = it.toIntOrNull() ?: 1080) },
                            label = { Text("Port") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(s) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun SettingSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun RssFeedsDialog(
    feeds: List<RssFeedConfig>,
    onDismiss: () -> Unit,
    onAddFeed: (name: String, url: String) -> Unit,
    onRemoveFeed: (id: String) -> Unit,
    onFetchFeed: (feed: RssFeedConfig, onResult: (Result<List<RssFeedItem>>) -> Unit) -> Unit,
    onDownloadItem: (link: String) -> Unit,
) {
    val context = LocalContext.current
    var feedName by remember { mutableStateOf("") }
    var feedUrl by remember { mutableStateOf("") }
    var items by remember { mutableStateOf<List<RssFeedItem>>(emptyList()) }
    var activeFeedName by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(activeFeedName?.let { "RSS: $it" } ?: "Torrent RSS Feeds") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (activeFeedName == null) {
                    OutlinedTextField(
                        value = feedName,
                        onValueChange = { feedName = it },
                        label = { Text("Feed name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = feedUrl,
                        onValueChange = { feedUrl = it },
                        label = { Text("RSS Feed URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            if (feedUrl.isNotBlank()) {
                                onAddFeed(feedName, feedUrl)
                                feedName = ""
                                feedUrl = ""
                            }
                        },
                        enabled = feedUrl.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Add RSS Feed")
                    }
                    HorizontalDivider()
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(feeds, key = { it.id }) { feed ->
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            feed.name,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            feed.url,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            onFetchFeed(feed) { res ->
                                                res.onSuccess {
                                                    items = it
                                                    activeFeedName = feed.name
                                                }.onFailure {
                                                    Toast.makeText(
                                                        context,
                                                        "Failed: ${it.message}",
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Outlined.Refresh, contentDescription = "Fetch")
                                    }
                                    IconButton(onClick = { onRemoveFeed(feed.id) }) {
                                        Icon(Icons.Outlined.Delete, contentDescription = "Delete")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    TextButton(onClick = { activeFeedName = null }) {
                        Text("← Back to feeds")
                    }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(items) { item ->
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            item.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (item.sizeText.isNotBlank() || item.pubDate.isNotBlank()) {
                                            Text(
                                                listOf(item.sizeText, item.pubDate)
                                                    .filter { it.isNotBlank() }
                                                    .joinToString(" • "),
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                        }
                                    }
                                    IconButton(onClick = { onDownloadItem(item.link) }) {
                                        Icon(Icons.Outlined.Download, contentDescription = "Download")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
