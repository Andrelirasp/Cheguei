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
    val createdAt: Long = System.currentTimeMillis(),
)
