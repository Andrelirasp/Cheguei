package dev.carloslira.cheguei.ui.trigger

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.carloslira.cheguei.data.local.PreferencesDataStore
import dev.carloslira.cheguei.data.repository.AlarmRepository
import dev.carloslira.cheguei.domain.schedule.ScheduleWindowCalculator
import dev.carloslira.cheguei.service.AlarmAudioController
import dev.carloslira.cheguei.service.LocationServiceController
import dev.carloslira.cheguei.service.MonitorStateHolder
import dev.carloslira.cheguei.service.MonitoringNotificationHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.time.ZonedDateTime
import javax.inject.Inject

/**
 * Orchestrates safe alarm dismissal when the user completes [SlideToDismiss]:
 * stops audio/vibration, cancels the arrival notification, disables the alarm in Room,
 * syncs the foreground service, and resets [MonitorStateHolder].
 */
@HiltViewModel
class AlarmTriggerViewModel internal constructor(
    private val alarmRepository: AlarmRepository,
    private val alarmAudioController: AlarmAudioController,
    private val monitoringNotificationHelper: MonitoringNotificationHelper,
    private val locationServiceController: LocationServiceController,
    private val monitorStateHolder: MonitorStateHolder,
    private val preferencesDataStore: PreferencesDataStore,
    private val scheduleWindowCalculator: ScheduleWindowCalculator = ScheduleWindowCalculator(),
    private val clock: () -> ZonedDateTime = { ZonedDateTime.now() },
) : ViewModel() {

    @Inject
    constructor(
        alarmRepository: AlarmRepository,
        alarmAudioController: AlarmAudioController,
        monitoringNotificationHelper: MonitoringNotificationHelper,
        locationServiceController: LocationServiceController,
        monitorStateHolder: MonitorStateHolder,
        preferencesDataStore: PreferencesDataStore,
        scheduleWindowCalculator: ScheduleWindowCalculator,
    ) : this(
        alarmRepository = alarmRepository,
        alarmAudioController = alarmAudioController,
        monitoringNotificationHelper = monitoringNotificationHelper,
        locationServiceController = locationServiceController,
        monitorStateHolder = monitorStateHolder,
        preferencesDataStore = preferencesDataStore,
        scheduleWindowCalculator = scheduleWindowCalculator,
        clock = { ZonedDateTime.now() },
    )

    private val _isDismissed = MutableStateFlow(false)
    val isDismissed: StateFlow<Boolean> = _isDismissed.asStateFlow()

    private var isDismissing = false
    private var observedAlarmId: Long = -1L
    private var observerJob: Job? = null

    fun observeAlarm(alarmId: Long) {
        if (alarmId <= 0L || observedAlarmId == alarmId) {
            return
        }
        observedAlarmId = alarmId
        observerJob?.cancel()
        observerJob = viewModelScope.launch {
            alarmRepository.observeAlarms().collect { alarms ->
                val alarm = alarms.firstOrNull { it.id == alarmId }
                if ((alarm == null || !alarm.isEnabled) && !isDismissing && !_isDismissed.value) {
                    finishTrigger(alarmId = alarmId, disableInRepo = false)
                }
            }
        }
    }

    fun dismissAlarm(alarmId: Long) {
        finishTrigger(alarmId = alarmId, disableInRepo = true)
    }

    private fun finishTrigger(alarmId: Long, disableInRepo: Boolean) {
        if (isDismissing || _isDismissed.value) {
            return
        }
        isDismissing = true
        observerJob?.cancel()
        alarmAudioController.stop()
        monitoringNotificationHelper.cancelArrivalNotification(alarmId)

        viewModelScope.launch {
            if (disableInRepo && alarmId > 0L) {
                val alarm = alarmRepository.getById(alarmId)
                alarmRepository.setEnabled(alarmId, false)
                if (alarm?.scheduleEnabled == true) {
                    val windowStartMs = scheduleWindowCalculator.activeWindowStartMillis(
                        daysMask = alarm.scheduleDaysMask,
                        startMinutes = alarm.scheduleStartMinutes,
                        endMinutes = alarm.scheduleEndMinutes,
                        now = clock(),
                    )
                    if (windowStartMs != null) {
                        preferencesDataStore.setScheduleSuppressedWindowStart(alarmId, windowStartMs)
                    }
                }
            }
            val hasOtherActive = alarmRepository.observeAlarms()
                .firstOrNull()
                .orEmpty()
                .any { it.id != alarmId && it.isEnabled }
            locationServiceController.syncMonitoring(hasOtherActive)
            monitorStateHolder.reset()
            _isDismissed.value = true
        }
    }
}
