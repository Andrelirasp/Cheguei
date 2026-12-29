package dev.carloslira.cheguei.data.local

import androidx.sqlite.db.SupportSQLiteDatabase
import io.mockk.mockk
import io.mockk.verifyOrder
import org.junit.Assert.assertEquals
import org.junit.Test

class ChegueiDatabaseMigrationTest {

    @Test
    fun `MIGRATION_1_2 has version 1 to 2`() {
        assertEquals(1, ChegueiDatabase.MIGRATION_1_2.startVersion)
        assertEquals(2, ChegueiDatabase.MIGRATION_1_2.endVersion)
    }

    @Test
    fun `MIGRATION_1_2 adds headphone_only and all 5 schedule columns with NOT NULL DEFAULT 0`() {
        val db = mockk<SupportSQLiteDatabase>(relaxed = true)

        ChegueiDatabase.MIGRATION_1_2.migrate(db)

        verifyOrder {
            db.execSQL("ALTER TABLE location_alarms ADD COLUMN headphone_only INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE location_alarms ADD COLUMN schedule_enabled INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE location_alarms ADD COLUMN schedule_days_mask INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE location_alarms ADD COLUMN schedule_start_minutes INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE location_alarms ADD COLUMN schedule_end_minutes INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE location_alarms ADD COLUMN armed_by_schedule INTEGER NOT NULL DEFAULT 0")
        }
    }
}
