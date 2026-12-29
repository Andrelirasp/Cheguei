package dev.carloslira.cheguei.ui.trigger

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.carloslira.cheguei.data.repository.AlarmRepository
import dev.carloslira.cheguei.service.AlarmAudioController
import dev.carloslira.cheguei.service.LocationServiceController
import dev.carloslira.cheguei.service.MonitorStateHolder
import dev.carloslira.cheguei.service.MonitoringNotificationHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Orchestrates safe alarm dismissal when the user completes [SlideToDismiss]:
 * stops audio/vibration, cancels the arrival notification, disables the alarm in Room,
 * syncs the foreground service, and resets [MonitorStateHolder].
 */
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

    fun dismissAlarm(alarmId: Long) {
        if (isDismissing || _isDismissed.value) {
            return
        }
        isDismissing = true
        alarmAudioController.stop()
        monitoringNotificationHelper.cancelArrivalNotification(alarmId)

        viewModelScope.launch {
            if (alarmId > 0L) {
                alarmRepository.setEnabled(alarmId, false)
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
