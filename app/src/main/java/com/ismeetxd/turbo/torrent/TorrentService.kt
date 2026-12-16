package com.ismeetxd.turbo.torrent

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.ismeetxd.turbo.MainActivity
import com.ismeetxd.turbo.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

private const val TORRENT_CHANNEL_ID = "torrent_service_channel"
private const val TORRENT_NOTIFICATION_ID = 4242
private const val ACTION_PAUSE_ALL = "com.ismeetxd.turbo.TORRENT_PAUSE_ALL"
private const val ACTION_RESUME_ALL = "com.ismeetxd.turbo.TORRENT_RESUME_ALL"

class TorrentService : Service() {

    private val torrentEngine: TorrentEngine by inject()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var statsJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(TORRENT_NOTIFICATION_ID, buildNotification(TorrentGlobalStats()))
        statsJob =
            serviceScope.launch {
                torrentEngine.globalStats.collectLatest { stats ->
                    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.notify(TORRENT_NOTIFICATION_ID, buildNotification(stats))
                }
            }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE_ALL -> torrentEngine.pauseAll()
            ACTION_RESUME_ALL -> torrentEngine.resumeAll()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        statsJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel =
                NotificationChannel(
                        TORRENT_CHANNEL_ID,
                        "Torrent Engine",
                        NotificationManager.IMPORTANCE_LOW,
                    )
                    .apply { description = "Shows active torrent downloads and seeding status" }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(stats: TorrentGlobalStats): Notification {
        val openIntent =
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE,
            )
        val pauseIntent =
            PendingIntent.getService(
                this,
                1,
                Intent(this, TorrentService::class.java).setAction(ACTION_PAUSE_ALL),
                PendingIntent.FLAG_IMMUTABLE,
            )
        val resumeIntent =
            PendingIntent.getService(
                this,
                2,
                Intent(this, TorrentService::class.java).setAction(ACTION_RESUME_ALL),
                PendingIntent.FLAG_IMMUTABLE,
            )

        val content =
            "Active: ${stats.activeCount} • ↓ ${formatSpeed(stats.totalDownloadRate)} • ↑ ${formatSpeed(stats.totalUploadRate)}"

        return NotificationCompat.Builder(this, TORRENT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_pull)
            .setContentTitle("Incogni Torrent Engine")
            .setContentText(content)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(0, "Pause All", pauseIntent)
            .addAction(0, "Resume All", resumeIntent)
            .build()
    }
}
