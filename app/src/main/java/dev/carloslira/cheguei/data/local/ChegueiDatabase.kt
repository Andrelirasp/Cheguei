package dev.carloslira.cheguei.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [AlarmEntity::class],
    version = 2,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class ChegueiDatabase : RoomDatabase() {
    abstract fun alarmDao(): AlarmDao

    companion object {
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE location_alarms ADD COLUMN headphone_only INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE location_alarms ADD COLUMN schedule_enabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE location_alarms ADD COLUMN schedule_days_mask INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE location_alarms ADD COLUMN schedule_start_minutes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE location_alarms ADD COLUMN schedule_end_minutes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE location_alarms ADD COLUMN armed_by_schedule INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}
