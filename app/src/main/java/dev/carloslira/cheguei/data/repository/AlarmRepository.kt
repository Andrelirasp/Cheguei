package dev.carloslira.cheguei.data.repository

import dev.carloslira.cheguei.domain.model.LocationAlarm
import kotlinx.coroutines.flow.Flow

interface AlarmRepository {
    fun observeAlarms(): Flow<List<LocationAlarm>>

    suspend fun getById(id: Long): LocationAlarm?

    suspend fun upsert(alarm: LocationAlarm): Long

    suspend fun setEnabled(id: Long, enabled: Boolean)

    suspend fun disableAll()

    suspend fun deleteById(id: Long)
}
