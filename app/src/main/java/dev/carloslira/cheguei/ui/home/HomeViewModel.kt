package dev.carloslira.cheguei.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.carloslira.cheguei.data.repository.AlarmRepository
import dev.carloslira.cheguei.domain.model.MonitorState
import dev.carloslira.cheguei.service.MonitorStateHolder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val alarmRepository: AlarmRepository,
    monitorStateHolder: MonitorStateHolder,
) : ViewModel() {

    private val _editorTarget = MutableStateFlow<EditorTarget?>(null)

    val uiState: StateFlow<HomeUiState> = combine(
        alarmRepository.observeAlarms(),
        monitorStateHolder.state,
        _editorTarget,
    ) { alarms, monitorState, editorTarget ->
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
        HomeUiState(
            alarms = alarms,
            activeBanner = activeBanner,
            editorTarget = editorTarget,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    fun onToggleAlarm(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            alarmRepository.setEnabled(id, enabled)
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
}
