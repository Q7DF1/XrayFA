package com.android.xrayfa.helper

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.SystemClock
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.android.xrayfa.MainActivity
import com.android.xrayfa.R
import com.android.xrayfa.common.core.VpnStartupStateStore
import com.android.xrayfa.core.XrayBaseService
import com.android.xrayfa.core.XrayCoreManager
import com.android.xrayfa.datastore.SettingsRepository
import com.android.xrayfa.shared.ui.theme.danger
import com.android.xrayfa.ui.theme.resolveAndroidColorScheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class NotificationHelper(
    settingsRepository: SettingsRepository,
    backgroundScope: CoroutineScope,
    private val context: Context,
    private val core: XrayCoreManager,
    private val startupStateStore: VpnStartupStateStore,
) {
    companion object {
        const val CHANNEL_ID = "foreground_service_v2rayFA_channel_notification_id"
        const val NOTIFICATION_ID = 1

        fun canPostPromotionsEnabled(context: Context): Boolean =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA &&
                NotificationManagerCompat.from(context).canPostPromotedNotifications()
    }

    private var visible = false
    private var unpinned = false
    private var liveUpdate = true
    private var connectedBefore = false
    private var lastNodeName: String? = null

    init {
        backgroundScope.launch {
            combine(
                settingsRepository.settingsFlow.map { it.liveUpdateNotification }.distinctUntilChanged(),
                XrayBaseService.activeSession,
                core.sessionTraffic,
                startupStateStore.state,
            ) { enabled, _, _, _ -> enabled }.collect { enabled ->
                synchronized(this@NotificationHelper) {
                    liveUpdate = enabled
                    refreshNotification()
                }
            }
        }
    }

    @Synchronized
    fun showNotification(service: Service) {
        val channel = NotificationChannel(CHANNEL_ID, "Foreground Service Channel",
            NotificationManager.IMPORTANCE_DEFAULT).apply {
            setShowBadge(false)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        if (!visible) {
            unpinned = false
            connectedBefore = false
            lastNodeName = null
        }
        service.startForeground(NOTIFICATION_ID, makeNotification())
        visible = true
    }

    @Synchronized
    fun hideNotification(service: Service) {
        // Gate flow updates before removing foreground status, then cancel the notification.
        visible = false
        service.stopForeground(Service.STOP_FOREGROUND_REMOVE)
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    /** Demote this session only; keep the VPN and its foreground notification running. */
    @Synchronized
    fun unpin() {
        if (!visible) return
        unpinned = true
        refreshNotification()
    }

    @Synchronized
    fun refreshNotification() {
        // Settings and core flows outlive the service. Never recreate a stopped notification.
        if (visible && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED) {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, makeNotification())
        }
    }

    private fun activityIntent(requestCode: Int, screen: String): PendingIntent = PendingIntent.getActivity(
        context, requestCode, Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("shortcut_action", screen)
        }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun makeNotification(): Notification {
        val session = XrayBaseService.activeSession.value
        val traffic = core.sessionTraffic.value
        val pending = startupStateStore.state.value.pending
        if (session != null) {
            connectedBefore = true
            lastNodeName = session.nodeName?.takeIf { it.isNotBlank() }
        }
        val state = context.getString(when {
            pending && connectedBefore -> R.string.notification_reconnecting
            pending || session == null -> R.string.notification_connecting
            else -> R.string.connected
        })
        val title = listOfNotNull(lastNodeName, state).joinToString(" · ")
        val hasTraffic = session != null && traffic.available && !pending
        val speed = if (hasTraffic) {
            "↑ ${formatNotificationBytes(traffic.uploadBytesPerSecond)}/s · ↓ ${formatNotificationBytes(traffic.downloadBytesPerSecond)}/s"
        } else context.getString(if (pending || session == null) R.string.notification_waiting else R.string.notification_traffic_unavailable)
        val total = if (hasTraffic) context.getString(R.string.notification_session_traffic,
            formatNotificationBytes(traffic.uploadedBytes.toDouble()),
            formatNotificationBytes(traffic.downloadedBytes.toDouble())) else null
        val promoted = liveUpdate && !unpinned && canPostPromotionsEnabled(context)
        val stop = PendingIntent.getService(context, 1,
            Intent(context, XrayBaseService::class.java).setAction(XrayBaseService.DISCONNECT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val demote = PendingIntent.getBroadcast(context, 2,
            Intent(context, NotificationActionReceiver::class.java).setAction(NotificationActionReceiver.UNPIN),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(speed)
            .setStyle(NotificationCompat.BigTextStyle().bigText(listOfNotNull(speed, total).joinToString("\n")))
            .setSmallIcon(R.drawable.ic_small_notification)
            .setContentIntent(activityIntent(0, MainActivity.ACTION_WIDGET_HOME))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setRequestPromotedOngoing(promoted)
            .setShortCriticalText(if (hasTraffic) formatNotificationChip(traffic.downloadBytesPerSecond) else "XrayFA")
            .setShowWhen(false)
            .addAction(0, styledDangerActionLabel(context.getString(R.string.notification_disconnect)), stop)
            .addAction(0, context.getString(R.string.notification_switch_node), activityIntent(3, MainActivity.ACTION_WIDGET_NODES))
        if (session != null && !pending && traffic.startedAtElapsed > 0) {
            builder.setWhen(System.currentTimeMillis() - (SystemClock.elapsedRealtime() - traffic.startedAtElapsed))
                .setShowWhen(true).setUsesChronometer(true)
        }
        if (promoted) builder.addAction(0, context.getString(R.string.notification_unpin), demote)
        // A system dismissal must also prevent the next traffic sample from promoting it again.
        builder.setDeleteIntent(demote)
        return builder.build()
    }

    private fun styledDangerActionLabel(label: String): CharSequence {
        // Notification shade follows system night mode, not the app's in-app theme override.
        val systemDark =
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        val dangerArgb = resolveAndroidColorScheme(context, darkTheme = systemDark).danger.content.toArgb()
        return styleDangerNotificationAction(label, dangerArgb)
    }
}

internal fun styleDangerNotificationAction(label: CharSequence, colorArgb: Int): SpannableString =
    SpannableString(label).apply {
        setSpan(ForegroundColorSpan(colorArgb), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
