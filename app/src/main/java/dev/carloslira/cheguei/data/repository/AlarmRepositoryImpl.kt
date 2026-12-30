package dev.carloslira.cheguei.data.repository

import dev.carloslira.cheguei.data.local.AlarmDao
import dev.carloslira.cheguei.data.local.AlarmEntity
import dev.carloslira.cheguei.domain.model.AlarmConstraints
import dev.carloslira.cheguei.domain.model.LocationAlarm
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlarmRepositoryImpl @Inject constructor(
    private val alarmDao: AlarmDao,
) : AlarmRepository {

    override fun observeAlarms(): Flow<List<LocationAlarm>> =
        alarmDao.observeAllAlarms().map { entities ->
            entities.map { it.toDomain() }
        }

    override suspend fun getById(id: Long): LocationAlarm? =
        alarmDao.getById(id)?.toDomain()

    override suspend fun upsert(alarm: LocationAlarm): Long {
        val sanitizedLabel = alarm.label.trim().take(AlarmConstraints.MAX_LABEL_LENGTH)
        require(sanitizedLabel.isNotEmpty()) { "Alarm label must not be blank" }
        val sanitizedAddress = alarm.address.trim().take(AlarmConstraints.MAX_ADDRESS_LENGTH)

        return alarmDao.upsert(
            alarm.copy(
                label = sanitizedLabel,
                address = sanitizedAddress,
            ).toEntity(),
        )
    }

    override suspend fun setEnabled(id: Long, enabled: Boolean) {
        alarmDao.setEnabled(id, enabled)
    }

    override suspend fun disableAll() {
        alarmDao.disableAll()
    }

    override suspend fun armBySchedule(id: Long) {
        alarmDao.armBySchedule(id)
    }

    override suspend fun disarmIfArmedBySchedule(id: Long) {
        alarmDao.disarmIfArmedBySchedule(id)
    }

    override suspend fun getScheduledAlarms(): List<LocationAlarm> =
        alarmDao.getScheduledAlarms().map { it.toDomain() }

    override suspend fun hasEnabledAlarms(): Boolean =
        alarmDao.observeAllAlarms().firstOrNull().orEmpty().any { it.isEnabled }

    override suspend fun deleteById(id: Long) {
        alarmDao.deleteById(id)
    }
}

private fun AlarmEntity.toDomain(): LocationAlarm = LocationAlarm(
    id = id,
    label = label,
    address = address,
    latitude = latitude,
    longitude = longitude,
    radiusMeters = radiusMeters,
    triggerMode = triggerMode,
    isEnabled = isEnabled,
    gradualVolume = gradualVolume,
    vibrationEnabled = vibrationEnabled,
    headphoneOnly = headphoneOnly,
    scheduleEnabled = scheduleEnabled,
    scheduleDaysMask = scheduleDaysMask,
    scheduleStartMinutes = scheduleStartMinutes,
    scheduleEndMinutes = scheduleEndMinutes,
    armedBySchedule = armedBySchedule,
    createdAt = createdAt,
)

private fun LocationAlarm.toEntity(): AlarmEntity = AlarmEntity(
    id = id,
    label = label,
    address = address,
    latitude = latitude,
    longitude = longitude,
    radiusMeters = radiusMeters,
    triggerMode = triggerMode,
    isEnabled = isEnabled,
    gradualVolume = gradualVolume,
    vibrationEnabled = vibrationEnabled,
    headphoneOnly = headphoneOnly,
    scheduleEnabled = scheduleEnabled,
    scheduleDaysMask = scheduleDaysMask,
    scheduleStartMinutes = scheduleStartMinutes,
    scheduleEndMinutes = scheduleEndMinutes,
    armedBySchedule = armedBySchedule,
    createdAt = createdAt,
)
