package com.tools.app.video

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.tools.app.MainActivity
import com.tools.app.R
import com.tools.app.Route
import com.tools.app.music.LiveUpdate
import com.tools.app.ui.t
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Keeps the process alive while the Video downloader saves, and shows its progress as a notification (a Live Update
 * on Android 16), like the Music downloader's [com.tools.app.music.DownloadService].
 */
class VideoDownloadService : Service() {
    private val scope = MainScope()
    private var job: Job? = null
    private val nm by lazy { getSystemService(NotificationManager::class.java) }

    private data class Snapshot(val phase: VPhase, val title: String, val current: Int, val total: Int, val permille: Int)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            VideoDownloader.cancel()
            return START_NOT_STICKY
        }
        nm.createNotificationChannel(NotificationChannel(CHANNEL, t(R.string.video_downloads_channel), NotificationManager.IMPORTANCE_LOW))
        ServiceCompat.startForeground(
            this, NOTIF_PROGRESS, build(snapshot(VideoDownloader.state.value)), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
        if (job == null) job = scope.launch {
            VideoDownloader.state.map(::snapshot).distinctUntilChanged().collect { snap ->
                if (snap.phase == VPhase.Downloading) nm.notify(NOTIF_PROGRESS, build(snap))
                else {
                    if (snap.phase == VPhase.Finished) nm.notify(NOTIF_DONE, finished(VideoDownloader.state.value))
                    ServiceCompat.stopForeground(this@VideoDownloadService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        VideoDownloader.cancel()
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun snapshot(s: VState): Snapshot {
        val info = s.info
        // The video being saved (a post with several), or the post's own title.
        val title = info?.items?.getOrNull(s.current - 1)?.title?.takeIf { info.multi } ?: info?.title.orEmpty()
        return Snapshot(s.phase, title, s.current, s.total, (s.progress * 200).toInt() * 5)
    }

    private val openTool by lazy {
        PendingIntent.getActivity(
            this, 0, MainActivity.openTool(this, Route.VideoDownloader), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun build(snap: Snapshot): Notification {
        val cancel = PendingIntent.getService(
            this, 1, Intent(this, VideoDownloadService::class.java).setAction(ACTION_CANCEL), PendingIntent.FLAG_IMMUTABLE,
        )
        val text = if (snap.total > 1) t(R.string.reader_of, snap.current, snap.total) else t(R.string.video_downloading_2)
        return LiveUpdate.progress(this, CHANNEL, snap.title.ifBlank { t(R.string.video_starting) }, text, snap.permille, openTool, cancel)
    }

    private fun finished(s: VState): Notification =
        NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_spool)
            .setContentTitle(s.info?.title ?: t(R.string.music_download_finished))
            .setContentText(s.savedLabel)
            .setAutoCancel(true)
            .setContentIntent(openTool)
            .build()

    companion object {
        private const val CHANNEL = "video_downloads"
        private const val NOTIF_PROGRESS = 11
        private const val NOTIF_DONE = 12
        private const val ACTION_CANCEL = "com.tools.app.video.CANCEL"
    }
}
