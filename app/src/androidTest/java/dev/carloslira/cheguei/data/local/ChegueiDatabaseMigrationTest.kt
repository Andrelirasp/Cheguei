package dev.carloslira.cheguei.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChegueiDatabaseMigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        ChegueiDatabase::class.java.canonicalName!!,
        FrameworkSQLiteOpenHelperFactory(),
    )

    @Test
    fun migrate1To2_preservesExistingAlarmsAndAddsDefaultColumns() {
        helper.createDatabase(TEST_DB, 1).apply {
            execSQL(
                """
                INSERT INTO location_alarms (
                    id, label, address, latitude, longitude, radius_meters,
                    trigger_mode, is_enabled, gradual_volume, vibration_enabled, created_at
                ) VALUES (
                    1, 'Trabalho', 'Av. Paulista, 1000', -23.5614, -46.6559, 500,
                    'ENTER', 1, 1, 1, 1700000000000
                )
                """.trimIndent(),
            )
            close()
        }

        val migratedDb = helper.runMigrationsAndValidate(
            TEST_DB,
            2,
            true,
            ChegueiDatabase.MIGRATION_1_2,
        )

        migratedDb.query("SELECT * FROM location_alarms WHERE id = 1").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Trabalho", cursor.getString(cursor.getColumnIndexOrThrow("label")))
            assertEquals(0, cursor.getInt(cursor.getColumnIndexOrThrow("headphone_only")))
            assertEquals(0, cursor.getInt(cursor.getColumnIndexOrThrow("schedule_enabled")))
            assertEquals(0, cursor.getInt(cursor.getColumnIndexOrThrow("schedule_days_mask")))
            assertEquals(0, cursor.getInt(cursor.getColumnIndexOrThrow("schedule_start_minutes")))
            assertEquals(0, cursor.getInt(cursor.getColumnIndexOrThrow("schedule_end_minutes")))
            assertEquals(0, cursor.getInt(cursor.getColumnIndexOrThrow("armed_by_schedule")))
        }
    }

    private companion object {
        const val TEST_DB = "cheguei-migration-test"
    }
}
