package dev.carloslira.cheguei.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [AlarmEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class ChegueiDatabase : RoomDatabase() {
    abstract fun alarmDao(): AlarmDao
}
