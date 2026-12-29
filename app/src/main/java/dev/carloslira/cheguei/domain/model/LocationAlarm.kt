package dev.carloslira.cheguei.domain.model

data class LocationAlarm(
    val id: Long = 0L,
    val label: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Int,
    val triggerMode: TriggerMode = TriggerMode.ENTER,
    val isEnabled: Boolean = true,
    val gradualVolume: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val headphoneOnly: Boolean = false,
    val scheduleEnabled: Boolean = false,
    val scheduleDaysMask: Int = 0,
    val scheduleStartMinutes: Int = 0,
    val scheduleEndMinutes: Int = 0,
    val armedBySchedule: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)
