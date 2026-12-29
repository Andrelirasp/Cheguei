package dev.carloslira.cheguei.ui.home

import dev.carloslira.cheguei.domain.model.LocationAlarm
import dev.carloslira.cheguei.domain.model.MonitorState
import java.util.Locale
import kotlin.math.roundToInt

sealed interface EditorTarget {
    data object Create : EditorTarget
    data class Edit(val alarmId: Long) : EditorTarget
}

data class HomeUiState(
    val alarms: List<LocationAlarm> = emptyList(),
    val isWeakSignal: Boolean = false,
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
