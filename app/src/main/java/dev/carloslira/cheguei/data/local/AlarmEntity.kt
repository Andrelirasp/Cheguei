package dev.carloslira.cheguei.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import dev.carloslira.cheguei.domain.model.TriggerMode

@Entity(tableName = "location_alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val label: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    @ColumnInfo(name = "radius_meters")
    val radiusMeters: Int,
    @ColumnInfo(name = "trigger_mode")
    val triggerMode: TriggerMode = TriggerMode.ENTER,
    @ColumnInfo(name = "is_enabled")
    val isEnabled: Boolean = true,
    @ColumnInfo(name = "gradual_volume")
    val gradualVolume: Boolean = true,
    @ColumnInfo(name = "vibration_enabled")
    val vibrationEnabled: Boolean = true,
    @ColumnInfo(name = "headphone_only")
    val headphoneOnly: Boolean = false,
    @ColumnInfo(name = "schedule_enabled")
    val scheduleEnabled: Boolean = false,
    @ColumnInfo(name = "schedule_days_mask")
    val scheduleDaysMask: Int = 0,
    @ColumnInfo(name = "schedule_start_minutes")
    val scheduleStartMinutes: Int = 0,
    @ColumnInfo(name = "schedule_end_minutes")
    val scheduleEndMinutes: Int = 0,
    @ColumnInfo(name = "armed_by_schedule")
    val armedBySchedule: Boolean = false,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
)
