package dev.carloslira.cheguei.domain.model

sealed interface MonitorState {
    data object Idle : MonitorState

    data class Monitoring(
        val nearestAlarmId: Long,
        val nearestAlarmLabel: String,
        val activeAlarmsCount: Int,
        val remainingMeters: Float,
        val isWeakSignal: Boolean = false,
        val isDeadReckoning: Boolean = false,
    ) : MonitorState

    data class Triggered(
        val alarmId: Long,
        val label: String,
        val triggerMode: TriggerMode = TriggerMode.ENTER,
    ) : MonitorState
}
