package dev.carloslira.cheguei.ui.trigger

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.carloslira.cheguei.data.repository.AlarmRepository
import dev.carloslira.cheguei.service.AlarmAudioController
import dev.carloslira.cheguei.service.LocationServiceController
import dev.carloslira.cheguei.service.MonitorStateHolder
import dev.carloslira.cheguei.service.MonitoringNotificationHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AlarmTriggerViewModel @Inject constructor(
    private val alarmRepository: AlarmRepository,
    private val alarmAudioController: AlarmAudioController,
    private val monitoringNotificationHelper: MonitoringNotificationHelper,
    private val locationServiceController: LocationServiceController,
    private val monitorStateHolder: MonitorStateHolder,
) : ViewModel() {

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
                alarmRepository.setEnabled(alarmId, false)
            }
            locationServiceController.syncMonitoring(alarmRepository.hasEnabledAlarms())
            monitorStateHolder.reset()
            _isDismissed.value = true
        }
    }
}
