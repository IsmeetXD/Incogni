package com.ismeetxd.turbo.ui.page.torrent

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.RssFeed
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ismeetxd.turbo.torrent.TorrentFilter
import com.ismeetxd.turbo.torrent.TorrentItemState
import com.ismeetxd.turbo.torrent.TorrentSortField
import com.ismeetxd.turbo.torrent.TorrentStateCode
import com.ismeetxd.turbo.torrent.formatBytes
import com.ismeetxd.turbo.torrent.formatEta
import com.ismeetxd.turbo.torrent.formatSpeed
import com.ismeetxd.turbo.ui.common.HapticFeedback.slightHapticFeedback
import com.ismeetxd.turbo.ui.common.LocalFixedColorRoles
import com.ismeetxd.turbo.ui.common.LocalWindowWidthState
import com.ismeetxd.turbo.ui.component.SelectionGroupDefaults
import com.ismeetxd.turbo.ui.component.SelectionGroupItem
import com.ismeetxd.turbo.ui.component.SelectionGroupRow
import com.ismeetxd.turbo.ui.component.TurboSearchBar
import org.koin.androidx.compose.koinViewModel

private const val HeaderSpacingDp = 28

@Composable
fun TorrentPage(viewModel: TorrentViewModel = koinViewModel()) {
    val context = LocalContext.current
    val view = LocalView.current
    val windowWidthSizeClass = LocalWindowWidthState.current

    val torrents by viewModel.filteredTorrents.collectAsStateWithLifecycle()
    val allTorrents by viewModel.allTorrents.collectAsStateWithLifecycle()
    val stats by viewModel.globalStats.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val rssFeeds by viewModel.rssFeeds.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val selectedTag by viewModel.selectedTag.collectAsStateWithLifecycle()
    val sortField by viewModel.sortField.collectAsStateWithLifecycle()
    val pendingMagnet by viewModel.pendingMagnet.collectAsStateWithLifecycle()
    val pendingTorrentUri by viewModel.pendingTorrentUri.collectAsStateWithLifecycle()

    var showSearch by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var initialMagnetForDialog by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showRssDialog by remember { mutableStateOf(false) }
    var selectedTorrentHash by remember { mutableStateOf<String?>(null) }

    var hasAllFilesAccess by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()
        )
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAllFilesAccess =
                    Build.VERSION.SDK_INT < Build.VERSION_CODES.R ||
                        Environment.isExternalStorageManager()
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    val freeSpaceBytes = remember(settings.defaultSavePath) {
        runCatching { StatFs(settings.defaultSavePath).availableBytes }.getOrDefault(0L)
    }

    LaunchedEffect(pendingMagnet) {
        if (!pendingMagnet.isNullOrBlank()) {
            initialMagnetForDialog = pendingMagnet!!
            showAddDialog = true
            viewModel.setPendingMagnet(null)
        }
    }

    LaunchedEffect(pendingTorrentUri) {
        val uri = pendingTorrentUri
        if (uri != null) {
            viewModel.setPendingTorrentUri(null)
            viewModel.addTorrentFile(uri, settings.defaultSavePath, false, false, "") { res ->
                res.onSuccess {
                    Toast.makeText(context, "Torrent added from file", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, it.message ?: "Failed to open .torrent", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val availableTags = remember(allTorrents) {
        allTorrents.mapNotNull { it.tag.takeIf { t -> t.isNotBlank() } }.distinct().sorted()
    }

    val selectedTorrent = remember(allTorrents, selectedTorrentHash) {
        selectedTorrentHash?.let { h -> allTorrents.find { it.infoHash == h } }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        containerColor = MaterialTheme.colorScheme.surface,
        floatingActionButton = {
            Column(modifier = Modifier.padding(6.dp), horizontalAlignment = Alignment.End) {
                FloatingActionButton(
                    onClick = {
                        view.slightHapticFeedback()
                        initialMagnetForDialog = ""
                        showAddDialog = true
                    },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add torrent")
                }
            }
        },
    ) { windowInsetsPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(bottom = windowInsetsPadding.calculateBottomPadding())) {
            if (windowWidthSizeClass == WindowWidthSizeClass.Compact) {
                Spacer(Modifier.height(HeaderSpacingDp.dp))
            }

            // Minimal header matching DownloadPageV2
            Row(
                modifier = Modifier.fillMaxWidth().height(64.dp).padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "IncogniTorrents",
                    style =
                        MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton(
                    onClick = {
                        view.slightHapticFeedback()
                        if (showSearch) {
                            viewModel.setSearchQuery("")
                        }
                        showSearch = !showSearch
                    }
                ) {
                    Icon(
                        imageVector = if (showSearch) Icons.Outlined.Close else Icons.Outlined.Search,
                        contentDescription = "Search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box {
                    IconButton(
                        onClick = {
                            view.slightHapticFeedback()
                            showSortMenu = true
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Sort,
                            contentDescription = "Sort",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                        TorrentSortField.entries.forEach { field ->
                            DropdownMenuItem(
                                text = {
                                    Text(if (sortField == field) "✓ ${field.label}" else field.label)
                                },
                                onClick = {
                                    viewModel.setSortField(field)
                                    showSortMenu = false
                                },
                            )
                        }
                    }
                }
                Box {
                    IconButton(
                        onClick = {
                            view.slightHapticFeedback()
                            showOverflowMenu = true
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "More",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false },
                    ) {
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Outlined.PauseCircle, null) },
                            text = { Text("Pause all") },
                            onClick = {
                                viewModel.pauseAll()
                                showOverflowMenu = false
                            },
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Outlined.PlayCircle, null) },
                            text = { Text("Resume all") },
                            onClick = {
                                viewModel.resumeAll()
                                showOverflowMenu = false
                            },
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Outlined.AddCircleOutline, null) },
                            text = { Text("Create .torrent") },
                            onClick = {
                                showCreateDialog = true
                                showOverflowMenu = false
                            },
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Outlined.RssFeed, null) },
                            text = { Text("RSS feeds") },
                            onClick = {
                                showRssDialog = true
                                showOverflowMenu = false
                            },
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Outlined.Settings, null) },
                            text = { Text("Torrent settings") },
                            onClick = {
                                showSettingsDialog = true
                                showOverflowMenu = false
                            },
                        )
                    }
                }
            }

            // Segmented pill filter row matching DownloadPageV2's SelectionGroupRow
            SelectionGroupRow(
                modifier =
                    Modifier.horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
            ) {
                TorrentFilter.entries.forEach { filter ->
                    SelectionGroupItem(
                        colors =
                            SelectionGroupDefaults.colors(
                                activeContainerColor = LocalFixedColorRoles.current.tertiaryFixed,
                                activeContentColor = LocalFixedColorRoles.current.onTertiaryFixed,
                            ),
                        selected = selectedFilter == filter && selectedTag.isBlank(),
                        onClick = {
                            view.slightHapticFeedback()
                            viewModel.setSelectedTag("")
                            viewModel.setFilter(filter)
                        },
                    ) {
                        Text(filter.label)
                    }
                }
                availableTags.forEach { tag ->
                    SelectionGroupItem(
                        colors =
                            SelectionGroupDefaults.colors(
                                activeContainerColor = LocalFixedColorRoles.current.tertiaryFixed,
                                activeContentColor = LocalFixedColorRoles.current.onTertiaryFixed,
                            ),
                        selected = selectedTag == tag,
                        onClick = {
                            view.slightHapticFeedback()
                            viewModel.setSelectedTag(if (selectedTag == tag) "" else tag)
                        },
                    ) {
                        Text("#$tag")
                    }
                }
            }

            // Subtle telemetry subheader
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text =
                        "↓ ${formatSpeed(stats.totalDownloadRate)}  •  ↑ ${formatSpeed(stats.totalUploadRate)}  •  DHT ${stats.dhtNodes}" +
                            if (freeSpaceBytes > 0L) "  •  ${formatBytes(freeSpaceBytes)} free" else "",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            AnimatedVisibility(
                visible = showSearch,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                TurboSearchBar(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                    text = searchQuery,
                    placeholderText = "Search torrents or infohash",
                    onValueChange = { viewModel.setSearchQuery(it) },
                )
            }

            if (!hasAllFilesAccess && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "Storage access needed",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Allow All Files Access to save torrents in Downloads.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                val intent =
                                    Intent(
                                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                        Uri.parse("package:${context.packageName}"),
                                    )
                                context.startActivity(intent)
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            Text("Grant")
                        }
                    }
                }
            }

            if (torrents.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(bottom = 64.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 36.dp),
                    ) {
                        Surface(
                            modifier = Modifier.size(72.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.SwapVert,
                                    contentDescription = null,
                                    modifier = Modifier.size(32.dp),
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = "No torrents yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Tap + to add a magnet link, open a .torrent file, or create a new torrent",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(torrents, key = { it.infoHash }) { item ->
                        TorrentCard(
                            item = item,
                            onClick = { selectedTorrentHash = item.infoHash },
                            onTogglePause = {
                                view.slightHapticFeedback()
                                if (item.isPaused) viewModel.resume(item.infoHash)
                                else viewModel.pause(item.infoHash)
                            },
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddTorrentDialog(
            initialMagnet = initialMagnetForDialog,
            defaultSavePath = settings.defaultSavePath,
            onDismiss = { showAddDialog = false },
            onAddMagnet = { magnet, savePath, seq, paused, tag ->
                viewModel.addMagnet(magnet, savePath, seq, paused, tag) { res ->
                    res.onSuccess {
                        showAddDialog = false
                        Toast.makeText(context, "Torrent added", Toast.LENGTH_SHORT).show()
                    }.onFailure {
                        Toast.makeText(context, it.message ?: "Failed", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onPickTorrentFile = { uri, savePath, seq, paused, tag ->
                viewModel.addTorrentFile(uri, savePath, seq, paused, tag) { res ->
                    res.onSuccess {
                        showAddDialog = false
                        Toast.makeText(context, "Torrent added", Toast.LENGTH_SHORT).show()
                    }.onFailure {
                        Toast.makeText(context, it.message ?: "Failed", Toast.LENGTH_SHORT).show()
                    }
                }
            },
        )
    }

    if (showCreateDialog) {
        CreateTorrentDialog(
            defaultSavePath = settings.defaultSavePath,
            onDismiss = { showCreateDialog = false },
            onCreate = { src, out, trackers, comment, priv, pieceKb, seed ->
                viewModel.createTorrent(src, out, trackers, comment, priv, pieceKb, seed) { res ->
                    res.onSuccess {
                        showCreateDialog = false
                        Toast.makeText(context, "Created: $it", Toast.LENGTH_LONG).show()
                    }.onFailure {
                        Toast.makeText(context, it.message ?: "Create failed", Toast.LENGTH_SHORT).show()
                    }
                }
            },
        )
    }

    if (showSettingsDialog) {
        TorrentSettingsDialog(
            current = settings,
            onDismiss = { showSettingsDialog = false },
            onSave = { updated ->
                viewModel.updateSettings(updated)
                showSettingsDialog = false
                Toast.makeText(context, "Torrent settings saved", Toast.LENGTH_SHORT).show()
            },
        )
    }

    if (showRssDialog) {
        RssFeedsDialog(
            feeds = rssFeeds,
            onDismiss = { showRssDialog = false },
            onAddFeed = { name, url -> viewModel.addRssFeed(name, url, false) },
            onRemoveFeed = { id -> viewModel.removeRssFeed(id) },
            onFetchFeed = { feed, cb -> viewModel.fetchRssFeed(feed, cb) },
            onDownloadItem = { link ->
                if (link.startsWith("magnet:", ignoreCase = true)) {
                    viewModel.addMagnet(link, settings.defaultSavePath, false, false, "RSS") { res ->
                        res.onSuccess {
                            Toast.makeText(context, "Added from RSS", Toast.LENGTH_SHORT).show()
                        }
                    }
                } else {
                    initialMagnetForDialog = link
                    showRssDialog = false
                    showAddDialog = true
                }
            },
        )
    }

    if (selectedTorrent != null) {
        TorrentDetailSheet(
            torrent = selectedTorrent,
            pieceStates = viewModel.getPieceStates(selectedTorrent.infoHash),
            onDismiss = { selectedTorrentHash = null },
            onPauseResume = {
                if (selectedTorrent.isPaused) viewModel.resume(selectedTorrent.infoHash)
                else viewModel.pause(selectedTorrent.infoHash)
            },
            onForceRecheck = { viewModel.forceRecheck(selectedTorrent.infoHash) },
            onForceReannounce = { viewModel.forceReannounce(selectedTorrent.infoHash) },
            onSetSequential = { viewModel.setSequential(selectedTorrent.infoHash, it) },
            onSetFirstLast = { viewModel.setFirstLastPriority(selectedTorrent.infoHash, it) },
            onSetFilePriority = { idx, lvl ->
                viewModel.setFilePriority(selectedTorrent.infoHash, idx, lvl)
            },
            onSetSpeedLimits = { dl, ul ->
                viewModel.setSpeedLimits(selectedTorrent.infoHash, dl, ul)
            },
            onSetTag = { viewModel.setTag(selectedTorrent.infoHash, it) },
            onAddTracker = { viewModel.addTracker(selectedTorrent.infoHash, it) },
            onRemoveTracker = { viewModel.removeTracker(selectedTorrent.infoHash, it) },
            onRemove = { deleteFiles ->
                viewModel.remove(selectedTorrent.infoHash, deleteFiles)
                selectedTorrentHash = null
            },
        )
    }
}

@Composable
private fun TorrentCard(
    item: TorrentItemState,
    onClick: () -> Unit,
    onTogglePause: () -> Unit,
) {
    val stateLabel =
        when (item.state) {
            TorrentStateCode.CHECKING_FILES -> "Checking"
            TorrentStateCode.DOWNLOADING_METADATA -> "Fetching metadata"
            TorrentStateCode.DOWNLOADING -> "Downloading"
            TorrentStateCode.FINISHED -> "Finished"
            TorrentStateCode.SEEDING -> "Seeding"
            TorrentStateCode.PAUSED -> "Paused"
            TorrentStateCode.ERROR -> "Error"
            TorrentStateCode.QUEUED -> "Queued"
        }

    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text =
                            "$stateLabel • ${formatBytes(item.totalDone)} / ${formatBytes(item.totalWanted)} (${(item.progress * 100).toInt()}%)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledTonalIconButton(
                    onClick = onTogglePause,
                    modifier = Modifier.size(38.dp),
                    colors =
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                ) {
                    Icon(
                        imageVector = if (item.isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                        contentDescription = if (item.isPaused) "Resume" else "Pause",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { item.progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(5.dp),
                strokeCap = StrokeCap.Round,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text =
                        "↓ ${formatSpeed(item.downloadRate)} • ↑ ${formatSpeed(item.uploadRate)} • ETA ${formatEta(item.etaSeconds)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "S:${item.seeds} P:${item.peers} • R:${String.format("%.2f", item.shareRatio)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (item.tag.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                ) {
                    Text(
                        text = "#${item.tag}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}
