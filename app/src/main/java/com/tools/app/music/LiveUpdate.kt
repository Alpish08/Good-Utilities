package com.tools.app.music

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import com.tools.app.R
import com.tools.app.ui.t

/**
 * A download's progress notification. On Android 16 it asks to be a Live Update (a "promoted ongoing" notification):
 * a progress bar style the system can lift into the status bar chip, the lock screen and One UI's Now Bar, with the
 * percentage as its short text. Older Android gets the plain progress notification.
 */
object LiveUpdate {
    /**
     * One UI's own Live notifications (status bar chip and Now Bar), which it draws from these extras instead of Android
     * 16's promoted notifications. The app opts in with the `com.samsung.android.support.ongoing_activity` meta-data;
     * One UI's notification settings then let you allow it. Read on the phone from the system's notification service:
     * any non-zero style marks it as an ongoing activity.
     */
    private fun samsungExtras(context: Context, title: String, text: String, permille: Int, percent: String) = android.os.Bundle().apply {
        val chip = android.graphics.drawable.Icon.createWithResource(context, R.drawable.ic_stat_spool)
        putInt("android.ongoingActivityNoti.style", 1)
        putString("android.ongoingActivityNoti.primaryInfo", title)
        putString("android.ongoingActivityNoti.secondaryInfo", text)
        putString("android.ongoingActivityNoti.nowbarPrimaryInfo", title)
        putString("android.ongoingActivityNoti.nowbarSecondaryInfo", percent)
        putParcelable("android.ongoingActivityNoti.chipIcon", chip)
        putParcelable("android.ongoingActivityNoti.nowbarIcon", chip)
        putInt("android.ongoingActivityNoti.chipBgColor", 0xFF3E91FF.toInt())
        putInt("android.ongoingActivityNoti.progress", permille.coerceIn(0, 1000))
        putInt("android.ongoingActivityNoti.progressMax", 1000)
        putString("android.ongoingActivityExpandedChipText", percent)
    }

    fun progress(
        context: Context, channel: String, title: String, text: String, permille: Int,
        open: PendingIntent, cancel: PendingIntent,
    ): Notification {
        val percent = "${(permille / 10).coerceIn(0, 100)}%"
        if (Build.VERSION.SDK_INT >= 36) {
            val style = Notification.ProgressStyle()
                .setProgressSegments(listOf(Notification.ProgressStyle.Segment(1000)))
                .setProgress(permille.coerceIn(0, 1000))
                .setStyledByProgress(true)
            return Notification.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_stat_spool)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(style)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(open)
                .addAction(Notification.Action.Builder(null, t(R.string.ui_cancel), cancel).build())
                .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
                .setRequestPromotedOngoing(true)
                .setShortCriticalText(percent)
                .addExtras(samsungExtras(context, title, text, permille, percent))
                .build()
        }
        return NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_spool)
            .setContentTitle(title)
            .setContentText(text)
            .setProgress(1000, permille, false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(open)
            .addAction(0, t(R.string.ui_cancel), cancel)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addExtras(samsungExtras(context, title, text, permille, percent))
            .build()
    }
}
