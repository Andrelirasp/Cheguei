package dev.carloslira.cheguei.ui.home

import dev.carloslira.cheguei.domain.model.LocationAlarm
import dev.carloslira.cheguei.domain.model.MonitorState
import java.util.Locale
import kotlin.math.roundToInt

data class ActiveMonitorBanner(
    val label: String,
    val activeAlarmsCount: Int,
    val remainingDistanceText: String?,
    val isWeakSignal: Boolean,
)

sealed interface EditorTarget {
    data object Create : EditorTarget
    data class Edit(val alarmId: Long) : EditorTarget
}

data class HomeUiState(
    val alarms: List<LocationAlarm> = emptyList(),
    val activeBanner: ActiveMonitorBanner? = null,
    val editorTarget: EditorTarget? = null,
    val showBatteryOptimizationBanner: Boolean = false,
    val showFullScreenIntentBanner: Boolean = false,
    val triggeredAlarm: MonitorState.Triggered? = null,
)

fun formatDistance(meters: Float): String {
    val safeMeters = meters.coerceAtLeast(0f)
    return if (safeMeters < 1000f) {
        "${safeMeters.roundToInt()} m"
    } else {
        String.format(Locale.US, "%.1f km", safeMeters / 1000f)
    }
}
