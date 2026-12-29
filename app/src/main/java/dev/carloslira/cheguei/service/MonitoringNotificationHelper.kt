package dev.carloslira.cheguei.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.carloslira.cheguei.MainActivity
import dev.carloslira.cheguei.R
import dev.carloslira.cheguei.ui.home.formatDistance
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages notification channels, persistent foreground monitoring notifications with the
 * "Parar monitoramento" action, and Phase 3 temporary arrival preview notifications.
 */
@Singleton
class MonitoringNotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val notificationManager: NotificationManager?
        get() = context.getSystemService(NotificationManager::class.java)

    private var lastMonitoringText: String? = null

    fun ensureChannels() {
        val manager = notificationManager ?: return
        val monitoringChannel = NotificationChannel(
            CHANNEL_ID_MONITORING,
            context.getString(R.string.notification_channel_monitoring_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.notification_channel_monitoring_description)
            setShowBadge(false)
        }

        val arrivalChannel = NotificationChannel(
            CHANNEL_ID_ARRIVAL_PREVIEW,
            context.getString(R.string.notification_channel_arrival_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notification_channel_arrival_description)
        }

        manager.createNotificationChannels(listOf(monitoringChannel, arrivalChannel))
    }

    fun buildMonitoringNotification(
        label: String,
        remainingMeters: Float?,
        isWeakSignal: Boolean,
    ): Notification {
        ensureChannels()
        val contentText = formatMonitoringText(
            label = label,
            remainingMeters = remainingMeters,
            isWeakSignal = isWeakSignal,
        )
        lastMonitoringText = contentText

        return NotificationCompat.Builder(context, CHANNEL_ID_MONITORING)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(createOpenAppPendingIntent())
            .addAction(
                0,
                context.getString(R.string.notification_action_stop),
                createStopPendingIntent(),
            )
            .build()
    }

    fun updateMonitoringNotification(
        label: String,
        remainingMeters: Float?,
        isWeakSignal: Boolean,
    ) {
        val contentText = formatMonitoringText(
            label = label,
            remainingMeters = remainingMeters,
            isWeakSignal = isWeakSignal,
        )
        if (contentText == lastMonitoringText) {
            return
        }
        if (!canPostNotifications()) {
            return
        }
        val notification = buildMonitoringNotification(
            label = label,
            remainingMeters = remainingMeters,
            isWeakSignal = isWeakSignal,
        )
        notificationManager?.notify(NOTIFICATION_ID_MONITORING, notification)
    }

    fun resetMonitoringNotificationCache() {
        lastMonitoringText = null
    }

    fun showArrivalPreviewNotification(alarmId: Long, label: String) {
        ensureChannels()
        if (!canPostNotifications()) {
            return
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID_ARRIVAL_PREVIEW)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.notification_arrival_title, label))
            .setContentText(context.getString(R.string.notification_arrival_body, label))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(createOpenAppPendingIntent())
            .build()

        notificationManager?.notify(notificationIdForArrival(alarmId), notification)
    }

    fun cancelArrivalPreviewNotification(alarmId: Long) {
        notificationManager?.cancel(notificationIdForArrival(alarmId))
    }

    internal fun formatMonitoringText(
        label: String,
        remainingMeters: Float?,
        isWeakSignal: Boolean,
    ): String {
        return when {
            isWeakSignal -> "Sinal de GPS fraco • $label"
            remainingMeters != null -> "Monitorando • Faltam ${formatDistance(remainingMeters)} para $label"
            else -> "Monitorando • $label"
        }
    }

    private fun createOpenAppPendingIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            REQUEST_CODE_OPEN_APP,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun createStopPendingIntent(): PendingIntent {
        val intent = Intent(context, LocationMonitorService::class.java).apply {
            action = LocationMonitorService.ACTION_STOP_MONITORING
        }
        return PendingIntent.getService(
            context,
            REQUEST_CODE_STOP_MONITORING,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return true
        }
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun notificationIdForArrival(alarmId: Long): Int {
        return NOTIFICATION_ID_ARRIVAL_BASE + (alarmId and 0x7FFF).toInt()
    }

    companion object {
        const val CHANNEL_ID_MONITORING = "monitoring_channel"
        const val CHANNEL_ID_ARRIVAL_PREVIEW = "arrival_channel"
        const val NOTIFICATION_ID_MONITORING = 1001
        private const val NOTIFICATION_ID_ARRIVAL_BASE = 2000
        private const val REQUEST_CODE_OPEN_APP = 100
        private const val REQUEST_CODE_STOP_MONITORING = 101
    }
}
