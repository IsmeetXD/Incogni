package com.ismeetxd.turbo.torrent

import kotlinx.serialization.Serializable

enum class TorrentStateCode {
    CHECKING_FILES,
    DOWNLOADING_METADATA,
    DOWNLOADING,
    FINISHED,
    SEEDING,
    PAUSED,
    ERROR,
    QUEUED,
}

enum class FilePriorityLevel(val label: String, val weight: Int) {
    SKIP("Skip", 0),
    LOW("Low", 1),
    NORMAL("Normal", 4),
    HIGH("High", 7),
}

enum class TorrentSortField(val label: String) {
    ADDED_DESC("Newest first"),
    NAME_ASC("Name (A–Z)"),
    SIZE_DESC("Size"),
    PROGRESS_DESC("Progress"),
    DOWNLOAD_SPEED_DESC("Download speed"),
    ETA_ASC("ETA"),
}

enum class TorrentFilter(val label: String) {
    ALL("All"),
    DOWNLOADING("Downloading"),
    SEEDING("Seeding"),
    PAUSED("Paused"),
    FINISHED("Finished"),
    ERROR("Error"),
}

enum class EncryptionMode(val label: String) {
    ENABLED("Enabled"),
    PREFER("Prefer encrypted"),
    FORCED("Forced"),
}

enum class ProxyMode(val label: String) {
    NONE("None"),
    SOCKS5("SOCKS5"),
    HTTP("HTTP"),
}

@Serializable
data class TorrentRecord(
    val infoHash: String,
    val name: String,
    val magnetUri: String,
    val savePath: String,
    val torrentFilePath: String? = null,
    val addedAt: Long = System.currentTimeMillis(),
    val paused: Boolean = false,
    val sequential: Boolean = false,
    val firstLastPriority: Boolean = false,
    val tag: String = "",
    val downloadLimitKb: Int = 0,
    val uploadLimitKb: Int = 0,
)

@Serializable
data class TorrentSettings(
    val defaultSavePath: String = "",
    val dhtEnabled: Boolean = true,
    val lsdEnabled: Boolean = true,
    val utpEnabled: Boolean = true,
    val upnpEnabled: Boolean = true,
    val anonymousMode: Boolean = false,
    val encryptionMode: EncryptionMode = EncryptionMode.ENABLED,
    val listenPort: Int = 6881,
    val maxActiveDownloads: Int = 4,
    val maxActiveSeeds: Int = 4,
    val maxConnections: Int = 200,
    val globalDownloadLimitKb: Int = 0,
    val globalUploadLimitKb: Int = 0,
    val stopAtRatio: Float = 0f,
    val wifiOnly: Boolean = false,
    val proxyMode: ProxyMode = ProxyMode.NONE,
    val proxyHost: String = "",
    val proxyPort: Int = 1080,
    val proxyUser: String = "",
    val proxyPassword: String = "",
)

@Serializable
data class RssFeedConfig(
    val id: String,
    val name: String,
    val url: String,
    val autoDownload: Boolean = false,
    val lastUpdated: Long = 0L,
)

data class RssFeedItem(
    val title: String,
    val link: String,
    val pubDate: String = "",
    val sizeText: String = "",
)

data class TorrentFileItem(
    val index: Int,
    val path: String,
    val name: String,
    val size: Long,
    val downloaded: Long,
    val priority: FilePriorityLevel,
) {
    val progress: Float
        get() = if (size > 0L) (downloaded.toFloat() / size.toFloat()).coerceIn(0f, 1f) else 0f
}

data class TorrentTrackerItem(
    val url: String,
    val tier: Int,
    val message: String,
    val working: Boolean,
)

data class TorrentPeerItem(
    val ip: String,
    val client: String,
    val downloadSpeed: Long,
    val uploadSpeed: Long,
    val progress: Float,
    val flags: String,
)

data class TorrentItemState(
    val infoHash: String,
    val name: String,
    val magnetUri: String,
    val savePath: String,
    val state: TorrentStateCode,
    val progress: Float,
    val totalWanted: Long,
    val totalDone: Long,
    val totalUploaded: Long,
    val downloadRate: Long,
    val uploadRate: Long,
    val seeds: Int,
    val totalSeeds: Int,
    val peers: Int,
    val totalPeers: Int,
    val etaSeconds: Long,
    val shareRatio: Float,
    val totalPieces: Int,
    val completedPieces: Int,
    val pieceLength: Int,
    val addedAt: Long,
    val errorMessage: String? = null,
    val isPaused: Boolean = false,
    val isSequential: Boolean = false,
    val isFirstLastPriority: Boolean = false,
    val tag: String = "",
    val downloadLimitKb: Int = 0,
    val uploadLimitKb: Int = 0,
    val files: List<TorrentFileItem> = emptyList(),
    val trackers: List<TorrentTrackerItem> = emptyList(),
    val peerList: List<TorrentPeerItem> = emptyList(),
)

data class TorrentGlobalStats(
    val totalDownloadRate: Long = 0L,
    val totalUploadRate: Long = 0L,
    val activeCount: Int = 0,
    val dhtNodes: Long = 0L,
)
