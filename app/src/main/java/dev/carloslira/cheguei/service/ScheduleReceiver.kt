package dev.carloslira.cheguei.service

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import dev.carloslira.cheguei.data.local.PreferencesDataStore
import dev.carloslira.cheguei.data.repository.AlarmRepository
import dev.carloslira.cheguei.domain.model.MonitorState
import dev.carloslira.cheguei.domain.schedule.ScheduleTransitionType
import dev.carloslira.cheguei.domain.schedule.ScheduleWindowCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.ZonedDateTime
import javax.inject.Inject

@AndroidEntryPoint
class ScheduleReceiver : BroadcastReceiver() {

    @Inject
    lateinit var alarmRepository: AlarmRepository

    @Inject
    lateinit var scheduleAlarmManager: ScheduleAlarmManager

    @Inject
    lateinit var locationServiceController: LocationServiceController

    @Inject
    lateinit var monitoringNotificationHelper: MonitoringNotificationHelper

    @Inject
    lateinit var scheduleWindowCalculator: ScheduleWindowCalculator

    @Inject
    lateinit var monitorStateHolder: MonitorStateHolder

    @Inject
    lateinit var alarmAudioController: AlarmAudioController

    @Inject
    lateinit var preferencesDataStore: PreferencesDataStore

    internal var clock: () -> ZonedDateTime = { ZonedDateTime.now() }

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null) return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(RECEIVER_TIMEOUT_MS) {
                    handleIntent(intent)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    internal suspend fun handleIntent(intent: Intent) {
        when (intent.action) {
            ACTION_SCHEDULE_TRANSITION -> handleScheduleTransition(intent)
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
            -> handleRescheduleAll()
        }
    }

    private suspend fun handleScheduleTransition(intent: Intent) {
        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1L)
        if (alarmId <= 0L) return

        val transitionType = intent.getStringExtra(EXTRA_TRANSITION_TYPE)
            ?.let { raw -> runCatching { ScheduleTransitionType.valueOf(raw) }.getOrNull() }
            ?: return

        val alarm = alarmRepository.getById(alarmId)
        if (alarm == null || !alarm.scheduleEnabled) {
            scheduleAlarmManager.cancelForAlarm(alarmId)
            return
        }

        when (transitionType) {
            ScheduleTransitionType.START -> {
                preferencesDataStore.clearScheduleSuppressedWindowStart(alarmId)
                alarmRepository.armBySchedule(alarmId)
                val started = locationServiceController.tryStartMonitoringFromSchedule()
                if (!started) {
                    monitoringNotificationHelper.showScheduleTapToStartNotification(alarm.label)
                }
                scheduleAlarmManager.scheduleForAlarm(alarm)
            }

            ScheduleTransitionType.END -> {
                disarmAndClearTriggerIfNeeded(alarmId)
                val hasActive = alarmRepository.observeAlarms().first().any { it.isEnabled }
                if (!hasActive) {
                    locationServiceController.syncMonitoring(false)
                    monitoringNotificationHelper.cancelScheduleTapToStartNotification()
                }
                scheduleAlarmManager.scheduleForAlarm(alarm)
            }
        }
    }

    private suspend fun handleRescheduleAll() {
        val scheduledAlarms = alarmRepository.getScheduledAlarms()
        scheduleAlarmManager.rescheduleAll(scheduledAlarms)

        val now = clock()
        var tapToStartLabel: String? = null
        for (alarm in scheduledAlarms) {
            val windowStartMs = scheduleWindowCalculator.activeWindowStartMillis(
                daysMask = alarm.scheduleDaysMask,
                startMinutes = alarm.scheduleStartMinutes,
                endMinutes = alarm.scheduleEndMinutes,
                now = now,
            )
            if (windowStartMs != null) {
                if (!alarm.isEnabled) {
                    val suppressedWindow = preferencesDataStore.getScheduleSuppressedWindowStart(alarm.id)
                    if (suppressedWindow != windowStartMs) {
                        if (suppressedWindow != null) {
                            preferencesDataStore.clearScheduleSuppressedWindowStart(alarm.id)
                        }
                        alarmRepository.armBySchedule(alarm.id)
                        tapToStartLabel = tapToStartLabel ?: alarm.label
                    }
                } else {
                    tapToStartLabel = tapToStartLabel ?: alarm.label
                }
            } else {
                preferencesDataStore.clearScheduleSuppressedWindowStart(alarm.id)
                if (alarm.armedBySchedule) {
                    disarmAndClearTriggerIfNeeded(alarm.id)
                }
            }
        }

        val enabledAlarms = alarmRepository.observeAlarms().first().filter { it.isEnabled }
        if (enabledAlarms.isNotEmpty() || tapToStartLabel != null) {
            val started = locationServiceController.tryStartMonitoringFromSchedule()
            if (!started) {
                monitoringNotificationHelper.showScheduleTapToStartNotification(
                    tapToStartLabel ?: enabledAlarms.first().label,
                )
            }
        } else {
            locationServiceController.syncMonitoring(false)
            monitoringNotificationHelper.cancelScheduleTapToStartNotification()
        }
    }

    private suspend fun disarmAndClearTriggerIfNeeded(alarmId: Long) {
        alarmRepository.disarmIfArmedBySchedule(alarmId)
        val triggered = monitorStateHolder.state.value as? MonitorState.Triggered
        if (triggered?.alarmId == alarmId) {
            alarmAudioController.stop()
            monitoringNotificationHelper.cancelArrivalNotification(alarmId)
            monitorStateHolder.reset()
        }
    }

    companion object {
        const val ACTION_SCHEDULE_TRANSITION = "dev.carloslira.cheguei.action.SCHEDULE_TRANSITION"
        const val EXTRA_ALARM_ID = "extra_alarm_id"
        const val EXTRA_TRANSITION_TYPE = "extra_transition_type"
        private const val RECEIVER_TIMEOUT_MS = 8_000L
    }
}
