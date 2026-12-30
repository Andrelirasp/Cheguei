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
import dev.carloslira.cheguei.domain.geo.formatDistance
import dev.carloslira.cheguei.domain.model.TriggerMode
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages notification channels, persistent foreground monitoring notifications with the
 * "Parar monitoramento" action, and silent [NotificationCompat.Builder.setFullScreenIntent]
 * arrival alarm notifications.
 */
@Singleton
class MonitoringNotificationHelper @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val notificationManager: NotificationManager?
        get() = context.getSystemService(NotificationManager::class.java)

    private var lastMonitoringText: String? = null

    fun ensureChannels() {
        val manager = notificationManager ?: return
        manager.deleteNotificationChannel(LEGACY_CHANNEL_ID_ARRIVAL)

        val monitoringChannel = NotificationChannel(
            CHANNEL_ID_MONITORING,
            context.getString(R.string.notification_channel_monitoring_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.notification_channel_monitoring_description)
            setShowBadge(false)
        }

        val arrivalChannel = NotificationChannel(
            CHANNEL_ID_ARRIVAL_ALARM,
            context.getString(R.string.notification_channel_arrival_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notification_channel_arrival_description)
            setSound(null, null)
            enableVibration(false)
        }

        manager.createNotificationChannels(listOf(monitoringChannel, arrivalChannel))
    }

    fun buildMonitoringNotification(
        label: String,
        remainingMeters: Float?,
        isWeakSignal: Boolean,
        isDeadReckoning: Boolean = false,
    ): Notification {
        ensureChannels()
        val contentText = formatMonitoringText(
            label = label,
            remainingMeters = remainingMeters,
            isWeakSignal = isWeakSignal,
            isDeadReckoning = isDeadReckoning,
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
        isDeadReckoning: Boolean = false,
    ) {
        val contentText = formatMonitoringText(
            label = label,
            remainingMeters = remainingMeters,
            isWeakSignal = isWeakSignal,
            isDeadReckoning = isDeadReckoning,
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
            isDeadReckoning = isDeadReckoning,
        )
        notificationManager?.notify(NOTIFICATION_ID_MONITORING, notification)
    }

    fun resetMonitoringNotificationCache() {
        lastMonitoringText = null
    }

    fun showArrivalAlarmNotification(
        alarmId: Long,
        label: String,
        triggerMode: TriggerMode,
    ) {
        val manager = notificationManager ?: return
        ensureChannels()
        if (!canPostNotifications()) {
            return
        }
        val fullScreenPendingIntent = createFullScreenTriggerPendingIntent(
            alarmId = alarmId,
            label = label,
            triggerMode = triggerMode,
        )
        val (titleRes, bodyRes) = when (triggerMode) {
            TriggerMode.ENTER -> R.string.notification_arrival_title to R.string.notification_arrival_body
            TriggerMode.EXIT -> R.string.notification_exit_title to R.string.notification_exit_body
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID_ARRIVAL_ALARM)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(titleRes, label))
            .setContentText(context.getString(bodyRes, label))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenPendingIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .build()

        manager.notify(notificationIdForArrival(alarmId), notification)
    }

    fun cancelArrivalNotification(alarmId: Long) {
        notificationManager?.cancel(notificationIdForArrival(alarmId))
    }

    fun showScheduleTapToStartNotification(alarmLabel: String) {
        val manager = notificationManager ?: return
        ensureChannels()
        if (!canPostNotifications()) {
            return
        }
        val openAppIntent = createOpenAppPendingIntent()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID_ARRIVAL_ALARM)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.notification_schedule_tap_title))
            .setContentText(context.getString(R.string.notification_schedule_tap_body, alarmLabel))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .build()

        manager.notify(NOTIFICATION_ID_SCHEDULE_TAP_TO_START, notification)
    }

    fun cancelScheduleTapToStartNotification() {
        notificationManager?.cancel(NOTIFICATION_ID_SCHEDULE_TAP_TO_START)
    }

    internal fun formatMonitoringText(
        label: String,
        remainingMeters: Float?,
        isWeakSignal: Boolean,
        isDeadReckoning: Boolean = false,
    ): String {
        return when {
            isDeadReckoning -> "Sinal de GPS perdido • $label"
            isWeakSignal -> "Sinal de GPS fraco • $label"
            remainingMeters != null -> "Faltam ${formatDistance(remainingMeters)} para $label"
            else -> label
        }
    }

    private fun createFullScreenTriggerPendingIntent(
        alarmId: Long,
        label: String,
        triggerMode: TriggerMode,
    ): PendingIntent {
        val intent = Intent().apply {
            setClassName(context.packageName, ALARM_TRIGGER_ACTIVITY_CLASS)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_ALARM_LABEL, label)
            putExtra(EXTRA_TRIGGER_MODE, triggerMode.name)
        }
        return PendingIntent.getActivity(
            context,
            notificationIdForArrival(alarmId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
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
        const val LEGACY_CHANNEL_ID_ARRIVAL = "arrival_channel"
        const val CHANNEL_ID_ARRIVAL_ALARM = "arrival_alarm_channel"
        const val NOTIFICATION_ID_MONITORING = 1001
        const val NOTIFICATION_ID_SCHEDULE_TAP_TO_START = 1002
        const val ALARM_TRIGGER_ACTIVITY_CLASS = "dev.carloslira.cheguei.ui.trigger.AlarmTriggerActivity"
        const val EXTRA_ALARM_ID = "extra_alarm_id"
        const val EXTRA_ALARM_LABEL = "extra_alarm_label"
        const val EXTRA_TRIGGER_MODE = "extra_trigger_mode"
        private const val NOTIFICATION_ID_ARRIVAL_BASE = 2000
        private const val REQUEST_CODE_OPEN_APP = 100
        private const val REQUEST_CODE_STOP_MONITORING = 101
    }
}
