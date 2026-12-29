package dev.carloslira.cheguei.ui.home

import android.content.Context
import android.os.PowerManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.carloslira.cheguei.data.local.PreferencesDataStore
import dev.carloslira.cheguei.data.repository.AlarmRepository
import dev.carloslira.cheguei.domain.model.MonitorState
import dev.carloslira.cheguei.service.LocationServiceController
import dev.carloslira.cheguei.service.MonitorStateHolder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel internal constructor(
    private val alarmRepository: AlarmRepository,
    monitorStateHolder: MonitorStateHolder,
    private val preferencesDataStore: PreferencesDataStore,
    private val locationServiceController: LocationServiceController,
    private val isIgnoringBatteryOptimizationsProvider: () -> Boolean,
) : ViewModel() {

    @Inject
    constructor(
        alarmRepository: AlarmRepository,
        monitorStateHolder: MonitorStateHolder,
        preferencesDataStore: PreferencesDataStore,
        locationServiceController: LocationServiceController,
        @ApplicationContext context: Context,
    ) : this(
        alarmRepository = alarmRepository,
        monitorStateHolder = monitorStateHolder,
        preferencesDataStore = preferencesDataStore,
        locationServiceController = locationServiceController,
        isIgnoringBatteryOptimizationsProvider = {
            readIsIgnoringBatteryOptimizations(context)
        },
    )

    private val _editorTarget = MutableStateFlow<EditorTarget?>(null)
    private val _isIgnoringBatteryOptimizations =
        MutableStateFlow(isIgnoringBatteryOptimizationsProvider())

    val uiState: StateFlow<HomeUiState> = combine(
        alarmRepository.observeAlarms(),
        monitorStateHolder.state,
        _editorTarget,
        preferencesDataStore.batteryPromptDismissed,
        _isIgnoringBatteryOptimizations,
    ) { alarms, monitorState, editorTarget, batteryDismissed, isIgnoringBattery ->
        val enabledAlarms = alarms.filter { it.isEnabled }
        val activeBanner = when (monitorState) {
            is MonitorState.Monitoring -> ActiveMonitorBanner(
                label = monitorState.nearestAlarmLabel,
                activeAlarmsCount = monitorState.activeAlarmsCount,
                remainingDistanceText = formatDistance(monitorState.remainingMeters),
                isWeakSignal = monitorState.isWeakSignal,
            )
            else -> enabledAlarms.firstOrNull()?.let { firstEnabled ->
                ActiveMonitorBanner(
                    label = firstEnabled.label,
                    activeAlarmsCount = enabledAlarms.size,
                    remainingDistanceText = null,
                    isWeakSignal = false,
                )
            }
        }
        val showBatteryBanner =
            enabledAlarms.isNotEmpty() && !isIgnoringBattery && !batteryDismissed
        HomeUiState(
            alarms = alarms,
            activeBanner = activeBanner,
            editorTarget = editorTarget,
            showBatteryOptimizationBanner = showBatteryBanner,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    fun refreshBatteryOptimizationStatus() {
        _isIgnoringBatteryOptimizations.value = isIgnoringBatteryOptimizationsProvider()
    }

    fun onDismissBatteryBanner() {
        viewModelScope.launch {
            preferencesDataStore.setBatteryPromptDismissed(true)
        }
    }

    fun onToggleAlarm(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            alarmRepository.setEnabled(id, enabled)
            val hasActiveAfterToggle = enabled ||
                alarmRepository.observeAlarms().firstOrNull().orEmpty()
                    .any { it.id != id && it.isEnabled }
            locationServiceController.syncMonitoring(hasActiveAfterToggle)
        }
    }

    fun onCreateAlarmClick() {
        _editorTarget.value = EditorTarget.Create
    }

    fun onEditAlarmClick(alarmId: Long) {
        _editorTarget.value = EditorTarget.Edit(alarmId)
    }

    fun onDismissEditor() {
        _editorTarget.value = null
    }

    fun onDismissEditorPlaceholder() {
        onDismissEditor()
    }

    companion object {
        private fun readIsIgnoringBatteryOptimizations(context: Context): Boolean {
            val powerManager =
                context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
            return powerManager.isIgnoringBatteryOptimizations(context.packageName)
        }
    }
}
