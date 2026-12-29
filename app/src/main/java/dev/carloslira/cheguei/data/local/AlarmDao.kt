package dev.carloslira.cheguei.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface AlarmDao {
    @Query("SELECT * FROM location_alarms ORDER BY is_enabled DESC, created_at DESC, id DESC")
    fun observeAllAlarms(): Flow<List<AlarmEntity>>

    @Query("SELECT * FROM location_alarms WHERE id = :id")
    suspend fun getById(id: Long): AlarmEntity?

    @Upsert
    suspend fun upsert(entity: AlarmEntity): Long

    @Query("UPDATE location_alarms SET is_enabled = :enabled, armed_by_schedule = 0 WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE location_alarms SET is_enabled = 0, armed_by_schedule = 0 WHERE is_enabled = 1")
    suspend fun disableAll()

    @Query("UPDATE location_alarms SET is_enabled = 1, armed_by_schedule = 1 WHERE id = :id")
    suspend fun armBySchedule(id: Long)

    @Query("UPDATE location_alarms SET is_enabled = 0, armed_by_schedule = 0 WHERE id = :id AND armed_by_schedule = 1")
    suspend fun disarmIfArmedBySchedule(id: Long)

    @Query("SELECT * FROM location_alarms WHERE schedule_enabled = 1")
    suspend fun getScheduledAlarms(): List<AlarmEntity>

    @Query("DELETE FROM location_alarms WHERE id = :id")
    suspend fun deleteById(id: Long)
}
