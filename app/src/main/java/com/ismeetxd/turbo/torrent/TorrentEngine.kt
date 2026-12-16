package com.ismeetxd.turbo.torrent

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.util.Log
import com.ismeetxd.turbo.util.NotificationUtil
import com.tencent.mmkv.MMKV
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.libtorrent4j.AddTorrentParams
import org.libtorrent4j.AlertListener
import org.libtorrent4j.AnnounceEntry
import org.libtorrent4j.Entry
import org.libtorrent4j.Priority
import org.libtorrent4j.SessionManager
import org.libtorrent4j.SessionParams
import org.libtorrent4j.SettingsPack
import org.libtorrent4j.Sha1Hash
import org.libtorrent4j.TorrentBuilder
import org.libtorrent4j.TorrentFlags
import org.libtorrent4j.TorrentHandle
import org.libtorrent4j.TorrentInfo
import org.libtorrent4j.TorrentStatus
import org.libtorrent4j.alerts.Alert
import org.libtorrent4j.alerts.AlertType
import org.libtorrent4j.alerts.MetadataReceivedAlert
import org.libtorrent4j.alerts.SaveResumeDataAlert
import org.libtorrent4j.alerts.TorrentErrorAlert
import org.libtorrent4j.alerts.TorrentFinishedAlert
import org.libtorrent4j.swig.settings_pack
import org.libtorrent4j.swig.torrent_flags_t
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

private const val TAG = "TorrentEngine"
private const val KEY_TORRENT_RECORDS = "turbo_torrent_records_v1"
private const val KEY_TORRENT_SETTINGS = "turbo_torrent_settings_v1"
private const val KEY_RSS_FEEDS = "turbo_torrent_rss_feeds_v1"

class TorrentEngine(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val mmkv: MMKV by lazy { MMKV.defaultMMKV() }
    private val httpClient: OkHttpClient by lazy { OkHttpClient() }

    private val torrentsDir by lazy { File(appContext.filesDir, "torrents").apply { mkdirs() } }
    private val sessionManager by lazy { SessionManager() }
    private val records = ConcurrentHashMap<String, TorrentRecord>()
    @Volatile private var started = false
    private var pollJob: Job? = null
    private var serviceRunning = false

    private val _torrents = MutableStateFlow<List<TorrentItemState>>(emptyList())
    val torrents: StateFlow<List<TorrentItemState>> = _torrents.asStateFlow()

    private val _globalStats = MutableStateFlow(TorrentGlobalStats())
    val globalStats: StateFlow<TorrentGlobalStats> = _globalStats.asStateFlow()

    private val _settings = MutableStateFlow(TorrentSettings())
    val settings: StateFlow<TorrentSettings> = _settings.asStateFlow()

    private val _rssFeeds = MutableStateFlow<List<RssFeedConfig>>(emptyList())
    val rssFeeds: StateFlow<List<RssFeedConfig>> = _rssFeeds.asStateFlow()

    private val alertListener =
        object : AlertListener {
            override fun types(): IntArray? = null

            override fun alert(alert: Alert<*>) {
                when (alert.type()) {
                    AlertType.METADATA_RECEIVED -> {
                        val a = alert as? MetadataReceivedAlert ?: return
                        val th = a.handle()
                        if (th.isValid) {
                            val hash = th.infoHash().toHex().lowercase()
                            val ti = th.torrentFile()
                            if (ti != null) {
                                records[hash]?.let { rec ->
                                    records[hash] = rec.copy(name = ti.name().ifBlank { rec.name })
                                    persistRecords()
                                }
                            }
                            th.saveResumeData(TorrentHandle.SAVE_INFO_DICT)
                        }
                    }
                    AlertType.SAVE_RESUME_DATA -> {
                        val a = alert as? SaveResumeDataAlert ?: return
                        val th = a.handle()
                        if (th.isValid) {
                            val hash = th.infoHash().toHex().lowercase()
                            runCatching {
                                val data =
                                    org.libtorrent4j.Vectors.byte_vector2bytes(
                                        org.libtorrent4j.swig.libtorrent
                                            .write_resume_data(a.params().swig())
                                            .bencode()
                                    )
                                File(torrentsDir, "$hash.resume").writeBytes(data)
                            }
                        }
                    }
                    AlertType.TORRENT_FINISHED -> {
                        val a = alert as? TorrentFinishedAlert ?: return
                        val th = a.handle()
                        if (th.isValid) {
                            th.saveResumeData(TorrentHandle.SAVE_INFO_DICT)
                            val name = th.torrentFile()?.name()?.ifBlank { "Torrent" } ?: "Torrent"
                            NotificationUtil.finishNotification(
                                notificationId = th.infoHash().toHex().hashCode(),
                                title = name,
                                text = "Torrent download finished",
                                intent = null,
                            )
                        }
                    }
                    AlertType.TORRENT_ERROR -> {
                        val a = alert as? TorrentErrorAlert ?: return
                        Log.w(TAG, "Torrent error: ${a.message()}")
                    }
                    else -> {}
                }
            }
        }

    @Synchronized
    fun ensureStarted() {
        if (started) return
        started = true
        runCatching {
            _settings.value = loadSettings()
            _rssFeeds.value = loadRssFeeds()
            sessionManager.addListener(alertListener)
            val sp = buildSettingsPack(_settings.value)
            sessionManager.start(SessionParams(sp))
            restoreSavedTorrents()
            startPolling()
        }.onFailure {
            Log.e(TAG, "Failed to start libtorrent4j session", it)
            started = false
        }
    }

    private fun defaultSaveDirectory(): File {
        val downloads =
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        return File(downloads, "Turbo/Torrents").apply { mkdirs() }
    }

    private fun loadSettings(): TorrentSettings {
        val raw = mmkv.decodeString(KEY_TORRENT_SETTINGS, null)
        val parsed =
            if (!raw.isNullOrBlank()) {
                runCatching { json.decodeFromString<TorrentSettings>(raw) }.getOrNull()
            } else {
                null
            }
        val base = parsed ?: TorrentSettings()
        return if (base.defaultSavePath.isBlank()) {
            base.copy(defaultSavePath = defaultSaveDirectory().absolutePath)
        } else {
            base
        }
    }

    private fun saveSettings(s: TorrentSettings) {
        mmkv.encode(KEY_TORRENT_SETTINGS, json.encodeToString(s))
    }

    fun updateSettings(newSettings: TorrentSettings) {
        val normalized =
            if (newSettings.defaultSavePath.isBlank()) {
                newSettings.copy(defaultSavePath = defaultSaveDirectory().absolutePath)
            } else {
                newSettings
            }
        _settings.value = normalized
        saveSettings(normalized)
        if (started) {
            runCatching { sessionManager.applySettings(buildSettingsPack(normalized)) }
        }
    }

    private fun buildSettingsPack(s: TorrentSettings): SettingsPack {
        return SettingsPack().apply {
            setEnableDht(s.dhtEnabled)
            setEnableLsd(s.lsdEnabled)
            setBoolean(settings_pack.bool_types.enable_incoming_utp.swigValue(), s.utpEnabled)
            setBoolean(settings_pack.bool_types.enable_outgoing_utp.swigValue(), s.utpEnabled)
            setBoolean(settings_pack.bool_types.enable_upnp.swigValue(), s.upnpEnabled)
            setBoolean(settings_pack.bool_types.enable_natpmp.swigValue(), s.upnpEnabled)
            anonymousMode(s.anonymousMode)
            activeDownloads(s.maxActiveDownloads.coerceAtLeast(1))
            activeSeeds(s.maxActiveSeeds.coerceAtLeast(1))
            connectionsLimit(s.maxConnections.coerceIn(20, 2000))
            downloadRateLimit(if (s.globalDownloadLimitKb > 0) s.globalDownloadLimitKb * 1024 else 0)
            uploadRateLimit(if (s.globalUploadLimitKb > 0) s.globalUploadLimitKb * 1024 else 0)
            val port = s.listenPort.coerceIn(1024, 65535)
            setString(
                settings_pack.string_types.listen_interfaces.swigValue(),
                "0.0.0.0:$port,[::]:$port",
            )
            val encPolicy =
                when (s.encryptionMode) {
                    EncryptionMode.ENABLED -> settings_pack.enc_policy.pe_enabled.swigValue()
                    EncryptionMode.PREFER -> settings_pack.enc_policy.pe_enabled.swigValue()
                    EncryptionMode.FORCED -> settings_pack.enc_policy.pe_forced.swigValue()
                }
            setInteger(settings_pack.int_types.out_enc_policy.swigValue(), encPolicy)
            setInteger(settings_pack.int_types.in_enc_policy.swigValue(), encPolicy)

            if (s.proxyMode != ProxyMode.NONE && s.proxyHost.isNotBlank()) {
                val proxyType =
                    when (s.proxyMode) {
                        ProxyMode.SOCKS5 ->
                            if (s.proxyUser.isNotBlank())
                                settings_pack.proxy_type_t.socks5_pw.swigValue()
                            else settings_pack.proxy_type_t.socks5.swigValue()
                        ProxyMode.HTTP ->
                            if (s.proxyUser.isNotBlank())
                                settings_pack.proxy_type_t.http_pw.swigValue()
                            else settings_pack.proxy_type_t.http.swigValue()
                        ProxyMode.NONE -> settings_pack.proxy_type_t.none.swigValue()
                    }
                setInteger(settings_pack.int_types.proxy_type.swigValue(), proxyType)
                setString(settings_pack.string_types.proxy_hostname.swigValue(), s.proxyHost)
                setInteger(settings_pack.int_types.proxy_port.swigValue(), s.proxyPort)
                if (s.proxyUser.isNotBlank()) {
                    setString(settings_pack.string_types.proxy_username.swigValue(), s.proxyUser)
                    setString(settings_pack.string_types.proxy_password.swigValue(), s.proxyPassword)
                }
            } else {
                setInteger(
                    settings_pack.int_types.proxy_type.swigValue(),
                    settings_pack.proxy_type_t.none.swigValue(),
                )
            }
        }
    }

    private fun restoreSavedTorrents() {
        val raw = mmkv.decodeString(KEY_TORRENT_RECORDS, null) ?: return
        val saved =
            runCatching { json.decodeFromString<List<TorrentRecord>>(raw) }.getOrNull() ?: return
        saved.forEach { rec ->
            records[rec.infoHash] = rec
            addHandleFromRecord(rec)
        }
        refreshSnapshot()
    }

    private fun persistRecords() {
        mmkv.encode(KEY_TORRENT_RECORDS, json.encodeToString(records.values.toList()))
    }

    private fun addHandleFromRecord(rec: TorrentRecord) {
        val saveDir = File(rec.savePath).apply { mkdirs() }
        val torrentFile = rec.torrentFilePath?.let { File(it) }?.takeIf { it.exists() }
        val resumeFile = File(torrentsDir, "${rec.infoHash}.resume").takeIf { it.exists() }
        var flags = torrent_flags_t()
        if (rec.paused) flags = flags.or_(TorrentFlags.PAUSED)
        if (rec.sequential) flags = flags.or_(TorrentFlags.SEQUENTIAL_DOWNLOAD)

        runCatching {
            if (torrentFile != null) {
                val ti = TorrentInfo(torrentFile)
                sessionManager.download(ti, saveDir, resumeFile, null, null, flags)
            } else if (resumeFile != null) {
                val bv = org.libtorrent4j.Vectors.bytes2byte_vector(resumeFile.readBytes())
                val ec = org.libtorrent4j.swig.error_code()
                val n = org.libtorrent4j.swig.bdecode_node()
                org.libtorrent4j.swig.bdecode_node.bdecode(bv, n, ec)
                val swigAtp =
                    if (ec.value() == 0) org.libtorrent4j.swig.libtorrent.read_resume_data(n, ec)
                    else null
                if (swigAtp != null && ec.value() == 0) {
                    swigAtp.setSave_path(saveDir.absolutePath)
                    swigAtp.setFlags(flags)
                    sessionManager.swig().async_add_torrent(swigAtp)
                } else if (rec.magnetUri.isNotBlank()) {
                    val atp = AddTorrentParams.parseMagnetUri(rec.magnetUri)
                    atp.swig().setSave_path(saveDir.absolutePath)
                    atp.swig().setFlags(flags)
                    sessionManager.swig().async_add_torrent(atp.swig())
                }
            } else if (rec.magnetUri.isNotBlank()) {
                val atp = AddTorrentParams.parseMagnetUri(rec.magnetUri)
                atp.swig().setSave_path(saveDir.absolutePath)
                atp.swig().setFlags(flags)
                sessionManager.swig().async_add_torrent(atp.swig())
            }
            findHandle(rec.infoHash)?.let { th ->
                if (rec.downloadLimitKb > 0) th.setDownloadLimit(rec.downloadLimitKb * 1024)
                if (rec.uploadLimitKb > 0) th.setUploadLimit(rec.uploadLimitKb * 1024)
            }
        }.onFailure { Log.e(TAG, "Failed restoring torrent ${rec.infoHash}", it) }
    }

    fun addMagnet(
        magnetOrHash: String,
        savePath: String = _settings.value.defaultSavePath,
        sequential: Boolean = false,
        paused: Boolean = false,
        tag: String = "",
    ): Result<String> {
        ensureStarted()
        val trimmed = magnetOrHash.trim()
        val uri =
            if (trimmed.startsWith("magnet:", ignoreCase = true)) trimmed
            else if (trimmed.matches(Regex("^[0-9a-fA-F]{40}$"))) "magnet:?xt=urn:btih:$trimmed"
            else return Result.failure(IllegalArgumentException("Invalid magnet link or SHA-1 hash"))

        return runCatching {
            val atp = AddTorrentParams.parseMagnetUri(uri)
            val hash = atp.swig().getInfo_hashes().get_best().to_hex().lowercase()
            val name = atp.swig().getName().ifBlank { "Torrent $hash" }
            val dir = File(savePath.ifBlank { _settings.value.defaultSavePath }).apply { mkdirs() }
            val rec =
                TorrentRecord(
                    infoHash = hash,
                    name = name,
                    magnetUri = uri,
                    savePath = dir.absolutePath,
                    paused = paused,
                    sequential = sequential,
                    tag = tag,
                )
            records[hash] = rec
            persistRecords()
            addHandleFromRecord(rec)
            refreshSnapshot()
            hash
        }
    }

    fun addTorrentFile(
        uri: Uri,
        savePath: String = _settings.value.defaultSavePath,
        sequential: Boolean = false,
        paused: Boolean = false,
        tag: String = "",
    ): Result<String> {
        ensureStarted()
        return runCatching {
            val bytes =
                appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Cannot read .torrent file")
            val ti = TorrentInfo.bdecode(bytes)
            val hash = ti.infoHash().toHex().lowercase()
            val outTorrent = File(torrentsDir, "$hash.torrent")
            outTorrent.writeBytes(bytes)
            val dir = File(savePath.ifBlank { _settings.value.defaultSavePath }).apply { mkdirs() }
            val rec =
                TorrentRecord(
                    infoHash = hash,
                    name = ti.name().ifBlank { "Torrent $hash" },
                    magnetUri = "magnet:?xt=urn:btih:$hash",
                    savePath = dir.absolutePath,
                    torrentFilePath = outTorrent.absolutePath,
                    paused = paused,
                    sequential = sequential,
                    tag = tag,
                )
            records[hash] = rec
            persistRecords()
            addHandleFromRecord(rec)
            refreshSnapshot()
            hash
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
    ): Result<String> {
        ensureStarted()
        return runCatching {
            val builder = TorrentBuilder()
            builder.path(sourceFileOrDir)
            if (pieceSizeKb > 0) {
                builder.pieceSize(pieceSizeKb * 1024)
            }
            trackers.filter { it.isNotBlank() }.forEachIndexed { idx, tr ->
                builder.addTracker(tr.trim(), idx)
            }
            if (comment.isNotBlank()) builder.comment(comment)
            builder.setPrivate(isPrivate)
            val result = builder.generate()
            val entryBytes = result.entry().bencode()
            outputTorrentFile.parentFile?.mkdirs()
            outputTorrentFile.writeBytes(entryBytes)

            val ti = TorrentInfo.bdecode(entryBytes)
            val hash = ti.infoHash().toHex().lowercase()
            if (seedAfterCreate) {
                val internalTorrent = File(torrentsDir, "$hash.torrent")
                internalTorrent.writeBytes(entryBytes)
                val saveDir = sourceFileOrDir.parentFile ?: sourceFileOrDir
                val rec =
                    TorrentRecord(
                        infoHash = hash,
                        name = ti.name().ifBlank { sourceFileOrDir.name },
                        magnetUri = "magnet:?xt=urn:btih:$hash",
                        savePath = saveDir.absolutePath,
                        torrentFilePath = internalTorrent.absolutePath,
                        paused = false,
                    )
                records[hash] = rec
                persistRecords()
                addHandleFromRecord(rec)
                refreshSnapshot()
            }
            outputTorrentFile.absolutePath
        }
    }

    private fun findHandle(infoHash: String): TorrentHandle? {
        return runCatching { sessionManager.find(Sha1Hash.parseHex(infoHash)) }.getOrNull()
            ?.takeIf { it.isValid }
    }

    fun pause(infoHash: String) {
        findHandle(infoHash)?.pause()
        records[infoHash]?.let {
            records[infoHash] = it.copy(paused = true)
            persistRecords()
        }
        refreshSnapshot()
    }

    fun resume(infoHash: String) {
        findHandle(infoHash)?.resume()
        records[infoHash]?.let {
            records[infoHash] = it.copy(paused = false)
            persistRecords()
        }
        refreshSnapshot()
    }

    fun pauseAll() {
        sessionManager.pause()
        records.keys.forEach { k -> records[k]?.let { records[k] = it.copy(paused = true) } }
        persistRecords()
        refreshSnapshot()
    }

    fun resumeAll() {
        sessionManager.resume()
        records.keys.forEach { k -> records[k]?.let { records[k] = it.copy(paused = false) } }
        persistRecords()
        refreshSnapshot()
    }

    fun forceRecheck(infoHash: String) {
        findHandle(infoHash)?.forceRecheck()
    }

    fun forceReannounce(infoHash: String) {
        findHandle(infoHash)?.forceReannounce()
    }

    fun setSequential(infoHash: String, enabled: Boolean) {
        findHandle(infoHash)?.let { th ->
            if (enabled) th.setFlags(TorrentFlags.SEQUENTIAL_DOWNLOAD)
            else th.unsetFlags(TorrentFlags.SEQUENTIAL_DOWNLOAD)
        }
        records[infoHash]?.let {
            records[infoHash] = it.copy(sequential = enabled)
            persistRecords()
        }
        refreshSnapshot()
    }

    fun setFirstLastPiecePriority(infoHash: String, enabled: Boolean) {
        findHandle(infoHash)?.let { th ->
            val ti = th.torrentFile() ?: return@let
            val numPieces = ti.numPieces()
            if (numPieces > 1) {
                val p = if (enabled) Priority.TOP_PRIORITY else Priority.DEFAULT
                th.piecePriority(0, p)
                th.piecePriority(numPieces - 1, p)
            }
        }
        records[infoHash]?.let {
            records[infoHash] = it.copy(firstLastPriority = enabled)
            persistRecords()
        }
        refreshSnapshot()
    }

    fun setFilePriority(infoHash: String, fileIndex: Int, level: FilePriorityLevel) {
        findHandle(infoHash)?.let { th ->
            val priority =
                when (level) {
                    FilePriorityLevel.SKIP -> Priority.IGNORE
                    FilePriorityLevel.LOW -> Priority.LOW
                    FilePriorityLevel.NORMAL -> Priority.DEFAULT
                    FilePriorityLevel.HIGH -> Priority.TOP_PRIORITY
                }
            th.filePriority(fileIndex, priority)
        }
        refreshSnapshot()
    }

    fun setSpeedLimits(infoHash: String, downloadLimitKb: Int, uploadLimitKb: Int) {
        findHandle(infoHash)?.let { th ->
            th.setDownloadLimit(if (downloadLimitKb > 0) downloadLimitKb * 1024 else 0)
            th.setUploadLimit(if (uploadLimitKb > 0) uploadLimitKb * 1024 else 0)
        }
        records[infoHash]?.let {
            records[infoHash] =
                it.copy(downloadLimitKb = downloadLimitKb, uploadLimitKb = uploadLimitKb)
            persistRecords()
        }
        refreshSnapshot()
    }

    fun setTag(infoHash: String, tag: String) {
        records[infoHash]?.let {
            records[infoHash] = it.copy(tag = tag.trim())
            persistRecords()
        }
        refreshSnapshot()
    }

    fun addTracker(infoHash: String, trackerUrl: String) {
        val clean = trackerUrl.trim()
        if (clean.isBlank()) return
        findHandle(infoHash)?.addTracker(AnnounceEntry(clean))
        refreshSnapshot()
    }

    fun removeTracker(infoHash: String, trackerUrl: String) {
        val th = findHandle(infoHash) ?: return
        val updated = th.trackers().filter { it.url() != trackerUrl }
        th.replaceTrackers(updated)
        refreshSnapshot()
    }

    fun remove(infoHash: String, deleteFiles: Boolean) {
        findHandle(infoHash)?.let { th ->
            if (deleteFiles) {
                sessionManager.remove(th, org.libtorrent4j.swig.session_handle.delete_files)
            } else {
                sessionManager.remove(th)
            }
        }
        records.remove(infoHash)
        File(torrentsDir, "$infoHash.torrent").delete()
        File(torrentsDir, "$infoHash.resume").delete()
        persistRecords()
        refreshSnapshot()
    }

    fun getPieceStates(infoHash: String): BooleanArray {
        val th = findHandle(infoHash) ?: return BooleanArray(0)
        val ti = th.torrentFile() ?: return BooleanArray(0)
        val count = ti.numPieces()
        val bitfield = th.status(TorrentHandle.QUERY_PIECES).pieces()
        return BooleanArray(count) { idx -> bitfield.getBit(idx) }
    }

    // --- RSS Feed support ---

    private fun loadRssFeeds(): List<RssFeedConfig> {
        val raw = mmkv.decodeString(KEY_RSS_FEEDS, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<RssFeedConfig>>(raw) }.getOrDefault(emptyList())
    }

    private fun saveRssFeeds(list: List<RssFeedConfig>) {
        mmkv.encode(KEY_RSS_FEEDS, json.encodeToString(list))
    }

    fun addRssFeed(name: String, url: String, autoDownload: Boolean = false) {
        val list =
            _rssFeeds.value +
                RssFeedConfig(
                    id = UUID.randomUUID().toString(),
                    name = name.ifBlank { url },
                    url = url.trim(),
                    autoDownload = autoDownload,
                )
        _rssFeeds.value = list
        saveRssFeeds(list)
    }

    fun removeRssFeed(id: String) {
        val list = _rssFeeds.value.filterNot { it.id == id }
        _rssFeeds.value = list
        saveRssFeeds(list)
    }

    fun fetchRssFeed(feed: RssFeedConfig): Result<List<RssFeedItem>> {
        return runCatching {
            val req = Request.Builder().url(feed.url).build()
            val xml =
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    resp.body?.string() ?: ""
                }
            val factory = XmlPullParserFactory.newInstance()
            val parser = factory.newPullParser()
            parser.setInput(xml.reader())

            val items = mutableListOf<RssFeedItem>()
            var inItem = false
            var title = ""
            var link = ""
            var pubDate = ""
            var sizeText = ""
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                val tagName = parser.name?.lowercase()
                when (event) {
                    XmlPullParser.START_TAG -> {
                        if (tagName == "item" || tagName == "entry") {
                            inItem = true
                            title = ""
                            link = ""
                            pubDate = ""
                            sizeText = ""
                        } else if (inItem) {
                            when (tagName) {
                                "title" -> title = parser.nextText().trim()
                                "link" -> {
                                    val href = parser.getAttributeValue(null, "href")
                                    link = href?.takeIf { it.isNotBlank() } ?: parser.nextText().trim()
                                }
                                "enclosure" -> {
                                    val urlAttr = parser.getAttributeValue(null, "url")
                                    val lenAttr = parser.getAttributeValue(null, "length")?.toLongOrNull()
                                    if (!urlAttr.isNullOrBlank()) link = urlAttr
                                    if (lenAttr != null && lenAttr > 0) sizeText = formatBytes(lenAttr)
                                }
                                "pubdate", "updated" -> pubDate = parser.nextText().trim()
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if ((tagName == "item" || tagName == "entry") && inItem) {
                            inItem = false
                            if (title.isNotBlank() && link.isNotBlank()) {
                                items.add(RssFeedItem(title, link, pubDate, sizeText))
                            }
                        }
                    }
                }
                event = parser.next()
            }
            _rssFeeds.value =
                _rssFeeds.value.map {
                    if (it.id == feed.id) it.copy(lastUpdated = System.currentTimeMillis()) else it
                }
            saveRssFeeds(_rssFeeds.value)
            items
        }
    }

    private fun isOnWifi(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob =
            scope.launch {
                var tick = 0
                while (isActive) {
                    if (_settings.value.wifiOnly && !isOnWifi()) {
                        if (!sessionManager.isPaused) sessionManager.pause()
                    }
                    refreshSnapshot()
                    tick++
                    if (tick % 60 == 0) {
                        records.keys.forEach { hash ->
                            findHandle(hash)?.let { th ->
                                if (th.needSaveResumeData()) {
                                    th.saveResumeData(TorrentHandle.SAVE_INFO_DICT)
                                }
                            }
                        }
                    }
                    delay(1000L)
                }
            }
    }

    private fun refreshSnapshot() {
        val currentSettings = _settings.value
        val list =
            records.values
                .map { rec ->
                    val th = findHandle(rec.infoHash)
                    if (th == null) {
                        TorrentItemState(
                            infoHash = rec.infoHash,
                            name = rec.name,
                            magnetUri = rec.magnetUri,
                            savePath = rec.savePath,
                            state = if (rec.paused) TorrentStateCode.PAUSED else TorrentStateCode.QUEUED,
                            progress = 0f,
                            totalWanted = 0L,
                            totalDone = 0L,
                            totalUploaded = 0L,
                            downloadRate = 0L,
                            uploadRate = 0L,
                            seeds = 0,
                            totalSeeds = 0,
                            peers = 0,
                            totalPeers = 0,
                            etaSeconds = -1L,
                            shareRatio = 0f,
                            totalPieces = 0,
                            completedPieces = 0,
                            pieceLength = 0,
                            addedAt = rec.addedAt,
                            isPaused = rec.paused,
                            isSequential = rec.sequential,
                            isFirstLastPriority = rec.firstLastPriority,
                            tag = rec.tag,
                            downloadLimitKb = rec.downloadLimitKb,
                            uploadLimitKb = rec.uploadLimitKb,
                        )
                    } else {
                        val st = th.status()
                        val ti = th.torrentFile()
                        val isPaused = st.flags().and_(TorrentFlags.PAUSED).non_zero()
                        val errMsg = st.errorCode().takeIf { it.value != 0 }?.toString()
                        val stateCode =
                            when {
                                errMsg != null -> TorrentStateCode.ERROR
                                isPaused -> TorrentStateCode.PAUSED
                                st.state() == TorrentStatus.State.CHECKING_FILES ||
                                    st.state() == TorrentStatus.State.CHECKING_RESUME_DATA ->
                                    TorrentStateCode.CHECKING_FILES
                                st.state() == TorrentStatus.State.DOWNLOADING_METADATA ->
                                    TorrentStateCode.DOWNLOADING_METADATA
                                st.state() == TorrentStatus.State.SEEDING -> TorrentStateCode.SEEDING
                                st.state() == TorrentStatus.State.FINISHED -> TorrentStateCode.FINISHED
                                st.state() == TorrentStatus.State.DOWNLOADING ->
                                    TorrentStateCode.DOWNLOADING
                                else -> TorrentStateCode.QUEUED
                            }

                        val totalWanted = st.totalWanted()
                        val totalDone = st.totalWantedDone()
                        val totalUploaded = st.allTimeUpload()
                        val dlRate = st.downloadPayloadRate().toLong()
                        val ulRate = st.uploadPayloadRate().toLong()
                        val ratio =
                            if (totalDone > 0) totalUploaded.toFloat() / totalDone.toFloat() else 0f

                        if (currentSettings.stopAtRatio > 0f &&
                            stateCode == TorrentStateCode.SEEDING &&
                            ratio >= currentSettings.stopAtRatio
                        ) {
                            th.pause()
                        }

                        val remaining = (totalWanted - totalDone).coerceAtLeast(0L)
                        val eta = if (dlRate > 0L && remaining > 0L) remaining / dlRate else -1L

                        val fileItems =
                            if (ti != null) {
                                val fs = ti.files()
                                val progresses = th.fileProgress(org.libtorrent4j.swig.torrent_handle.piece_granularity)
                                val priorities = th.filePriorities()
                                (0 until ti.numFiles()).map { idx ->
                                    val fp = fs.filePath(idx)
                                    val p = priorities.getOrNull(idx) ?: Priority.DEFAULT
                                    val level =
                                        when (p) {
                                            Priority.IGNORE -> FilePriorityLevel.SKIP
                                            Priority.LOW -> FilePriorityLevel.LOW
                                            Priority.TOP_PRIORITY -> FilePriorityLevel.HIGH
                                            else -> FilePriorityLevel.NORMAL
                                        }
                                    TorrentFileItem(
                                        index = idx,
                                        path = fp,
                                        name = File(fp).name,
                                        size = fs.fileSize(idx),
                                        downloaded = progresses.getOrNull(idx) ?: 0L,
                                        priority = level,
                                    )
                                }
                            } else {
                                emptyList()
                            }

                        val trackerItems =
                            th.trackers().map { tr ->
                                TorrentTrackerItem(
                                    url = tr.url(),
                                    tier = tr.tier(),
                                    message = if (tr.isVerified) "Working" else "Announcing",
                                    working = tr.isVerified,
                                )
                            }

                        val peerItems =
                            runCatching {
                                th.peerInfo().map { pi ->
                                    TorrentPeerItem(
                                        ip = pi.ip(),
                                        client = pi.client().ifBlank { "Unknown" },
                                        downloadSpeed = pi.downSpeed().toLong(),
                                        uploadSpeed = pi.upSpeed().toLong(),
                                        progress = pi.progress(),
                                        flags = if (pi.flags() != 0) "Active" else "",
                                    )
                                }
                            }.getOrDefault(emptyList())

                        TorrentItemState(
                            infoHash = rec.infoHash,
                            name = ti?.name()?.ifBlank { rec.name } ?: rec.name,
                            magnetUri = rec.magnetUri,
                            savePath = rec.savePath,
                            state = stateCode,
                            progress = st.progress(),
                            totalWanted = totalWanted,
                            totalDone = totalDone,
                            totalUploaded = totalUploaded,
                            downloadRate = dlRate,
                            uploadRate = ulRate,
                            seeds = st.numSeeds(),
                            totalSeeds = st.listSeeds(),
                            peers = st.numPeers(),
                            totalPeers = st.listPeers(),
                            etaSeconds = eta,
                            shareRatio = ratio,
                            totalPieces = ti?.numPieces() ?: 0,
                            completedPieces = st.numPieces(),
                            pieceLength = ti?.pieceLength() ?: 0,
                            addedAt = rec.addedAt,
                            errorMessage = errMsg,
                            isPaused = isPaused,
                            isSequential = st.flags().and_(TorrentFlags.SEQUENTIAL_DOWNLOAD).non_zero(),
                            isFirstLastPriority = rec.firstLastPriority,
                            tag = rec.tag,
                            downloadLimitKb = rec.downloadLimitKb,
                            uploadLimitKb = rec.uploadLimitKb,
                            files = fileItems,
                            trackers = trackerItems,
                            peerList = peerItems,
                        )
                    }
                }
                .sortedByDescending { it.addedAt }

        _torrents.value = list
        val activeCount =
            list.count {
                it.state == TorrentStateCode.DOWNLOADING ||
                    it.state == TorrentStateCode.DOWNLOADING_METADATA ||
                    it.state == TorrentStateCode.SEEDING ||
                    it.state == TorrentStateCode.CHECKING_FILES
            }
        val stats =
            TorrentGlobalStats(
                totalDownloadRate = list.sumOf { it.downloadRate },
                totalUploadRate = list.sumOf { it.uploadRate },
                activeCount = activeCount,
                dhtNodes = runCatching { sessionManager.stats().dhtNodes() }.getOrDefault(0L),
            )
        _globalStats.value = stats
        syncServiceState(stats)
    }

    private fun syncServiceState(stats: TorrentGlobalStats) {
        val shouldRun = stats.activeCount > 0
        if (shouldRun && !serviceRunning) {
            serviceRunning = true
            val intent = Intent(appContext, TorrentService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appContext.startForegroundService(intent)
            } else {
                appContext.startService(intent)
            }
        } else if (!shouldRun && serviceRunning) {
            serviceRunning = false
            appContext.stopService(Intent(appContext, TorrentService::class.java))
        }
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var idx = 0
    while (value >= 1024.0 && idx < units.lastIndex) {
        value /= 1024.0
        idx++
    }
    return if (idx == 0) "${bytes} B" else String.format("%.2f %s", value, units[idx])
}

fun formatSpeed(bytesPerSec: Long): String = "${formatBytes(bytesPerSec)}/s"

fun formatEta(seconds: Long): String {
    if (seconds < 0L) return "∞"
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m ${s}s"
        else -> "${s}s"
    }
}
