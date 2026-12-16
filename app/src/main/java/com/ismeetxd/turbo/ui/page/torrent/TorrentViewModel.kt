package com.ismeetxd.turbo.ui.page.torrent

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ismeetxd.turbo.torrent.FilePriorityLevel
import com.ismeetxd.turbo.torrent.RssFeedConfig
import com.ismeetxd.turbo.torrent.RssFeedItem
import com.ismeetxd.turbo.torrent.TorrentEngine
import com.ismeetxd.turbo.torrent.TorrentFilter
import com.ismeetxd.turbo.torrent.TorrentGlobalStats
import com.ismeetxd.turbo.torrent.TorrentItemState
import com.ismeetxd.turbo.torrent.TorrentSettings
import com.ismeetxd.turbo.torrent.TorrentSortField
import com.ismeetxd.turbo.torrent.TorrentStateCode
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TorrentViewModel(private val engine: TorrentEngine) : ViewModel() {

    init {
        viewModelScope.launch(Dispatchers.IO) { engine.ensureStarted() }
    }

    val globalStats: StateFlow<TorrentGlobalStats> = engine.globalStats
    val settings: StateFlow<TorrentSettings> = engine.settings
    val rssFeeds: StateFlow<List<RssFeedConfig>> = engine.rssFeeds

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow(TorrentFilter.ALL)
    val selectedFilter: StateFlow<TorrentFilter> = _selectedFilter.asStateFlow()

    private val _selectedTag = MutableStateFlow("")
    val selectedTag: StateFlow<String> = _selectedTag.asStateFlow()

    private val _sortField = MutableStateFlow(TorrentSortField.ADDED_DESC)
    val sortField: StateFlow<TorrentSortField> = _sortField.asStateFlow()

    private val _pendingMagnet = MutableStateFlow<String?>(null)
    val pendingMagnet: StateFlow<String?> = _pendingMagnet.asStateFlow()

    private val _pendingTorrentUri = MutableStateFlow<Uri?>(null)
    val pendingTorrentUri: StateFlow<Uri?> = _pendingTorrentUri.asStateFlow()

    val allTorrents: StateFlow<List<TorrentItemState>> = engine.torrents

    val filteredTorrents: StateFlow<List<TorrentItemState>> =
        combine(
                engine.torrents,
                _searchQuery,
                _selectedFilter,
                _selectedTag,
                _sortField,
            ) { list, query, filter, tag, sort ->
                list
                    .filter { item ->
                        val matchesQuery =
                            query.isBlank() ||
                                item.name.contains(query, ignoreCase = true) ||
                                item.infoHash.contains(query, ignoreCase = true)
                        val matchesFilter =
                            when (filter) {
                                TorrentFilter.ALL -> true
                                TorrentFilter.DOWNLOADING ->
                                    item.state == TorrentStateCode.DOWNLOADING ||
                                        item.state == TorrentStateCode.DOWNLOADING_METADATA ||
                                        item.state == TorrentStateCode.CHECKING_FILES
                                TorrentFilter.SEEDING -> item.state == TorrentStateCode.SEEDING
                                TorrentFilter.PAUSED -> item.state == TorrentStateCode.PAUSED
                                TorrentFilter.FINISHED -> item.state == TorrentStateCode.FINISHED
                                TorrentFilter.ERROR -> item.state == TorrentStateCode.ERROR
                            }
                        val matchesTag = tag.isBlank() || item.tag.equals(tag, ignoreCase = true)
                        matchesQuery && matchesFilter && matchesTag
                    }
                    .let { items ->
                        when (sort) {
                            TorrentSortField.ADDED_DESC -> items.sortedByDescending { it.addedAt }
                            TorrentSortField.NAME_ASC -> items.sortedBy { it.name.lowercase() }
                            TorrentSortField.SIZE_DESC -> items.sortedByDescending { it.totalWanted }
                            TorrentSortField.PROGRESS_DESC -> items.sortedByDescending { it.progress }
                            TorrentSortField.DOWNLOAD_SPEED_DESC ->
                                items.sortedByDescending { it.downloadRate }
                            TorrentSortField.ETA_ASC ->
                                items.sortedBy {
                                    if (it.etaSeconds < 0L) Long.MAX_VALUE else it.etaSeconds
                                }
                        }
                    }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun setFilter(filter: TorrentFilter) {
        _selectedFilter.value = filter
    }

    fun setSelectedTag(tag: String) {
        _selectedTag.value = tag
    }

    fun setSortField(sort: TorrentSortField) {
        _sortField.value = sort
    }

    fun setPendingMagnet(uri: String?) {
        _pendingMagnet.value = uri
    }

    fun setPendingTorrentUri(uri: Uri?) {
        _pendingTorrentUri.value = uri
    }

    fun addMagnet(
        magnetOrHash: String,
        savePath: String,
        sequential: Boolean,
        paused: Boolean,
        tag: String,
        onResult: (Result<String>) -> Unit,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = engine.addMagnet(magnetOrHash, savePath, sequential, paused, tag)
            withContext(Dispatchers.Main) { onResult(res) }
        }
    }

    fun addTorrentFile(
        uri: Uri,
        savePath: String,
        sequential: Boolean,
        paused: Boolean,
        tag: String,
        onResult: (Result<String>) -> Unit,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = engine.addTorrentFile(uri, savePath, sequential, paused, tag)
            withContext(Dispatchers.Main) { onResult(res) }
        }
    }

    fun createTorrent(
        sourceFileOrDir: File,
        outputTorrentFile: File,
        trackers: List<String>,
        comment: String,
        isPrivate: Boolean,
        pieceSizeKb: Int,
        seedAfterCreate: Boolean,
        onResult: (Result<String>) -> Unit,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val res =
                engine.createTorrent(
                    sourceFileOrDir,
                    outputTorrentFile,
                    trackers,
                    comment,
                    isPrivate,
                    pieceSizeKb,
                    seedAfterCreate,
                )
            withContext(Dispatchers.Main) { onResult(res) }
        }
    }

    fun pause(hash: String) = engine.pause(hash)

    fun resume(hash: String) = engine.resume(hash)

    fun pauseAll() = engine.pauseAll()

    fun resumeAll() = engine.resumeAll()

    fun remove(hash: String, deleteFiles: Boolean) = engine.remove(hash, deleteFiles)

    fun forceRecheck(hash: String) = engine.forceRecheck(hash)

    fun forceReannounce(hash: String) = engine.forceReannounce(hash)

    fun setSequential(hash: String, enabled: Boolean) = engine.setSequential(hash, enabled)

    fun setFirstLastPriority(hash: String, enabled: Boolean) =
        engine.setFirstLastPiecePriority(hash, enabled)

    fun setFilePriority(hash: String, fileIndex: Int, level: FilePriorityLevel) =
        engine.setFilePriority(hash, fileIndex, level)

    fun setSpeedLimits(hash: String, dlKb: Int, ulKb: Int) =
        engine.setSpeedLimits(hash, dlKb, ulKb)

    fun setTag(hash: String, tag: String) = engine.setTag(hash, tag)

    fun addTracker(hash: String, url: String) = engine.addTracker(hash, url)

    fun removeTracker(hash: String, url: String) = engine.removeTracker(hash, url)

    fun getPieceStates(hash: String): BooleanArray = engine.getPieceStates(hash)

    fun updateSettings(newSettings: TorrentSettings) = engine.updateSettings(newSettings)

    fun addRssFeed(name: String, url: String, autoDownload: Boolean) =
        engine.addRssFeed(name, url, autoDownload)

    fun removeRssFeed(id: String) = engine.removeRssFeed(id)

    fun fetchRssFeed(feed: RssFeedConfig, onResult: (Result<List<RssFeedItem>>) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = engine.fetchRssFeed(feed)
            withContext(Dispatchers.Main) { onResult(res) }
        }
    }
}
