package dev.carloslira.cheguei.ui.home

import dev.carloslira.cheguei.domain.model.LocationAlarm
import dev.carloslira.cheguei.domain.model.MonitorState
import dev.carloslira.cheguei.ui.editor.EditorTarget

data class HomeUiState(
    val alarms: List<LocationAlarm> = emptyList(),
    val isWeakSignal: Boolean = false,
    val editorTarget: EditorTarget? = null,
    val showBatteryOptimizationBanner: Boolean = false,
    val showFullScreenIntentBanner: Boolean = false,
    val triggeredAlarm: MonitorState.Triggered? = null,
)
