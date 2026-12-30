package dev.carloslira.cheguei.data.local

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PreferencesDataStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var dataStoreScope: CoroutineScope
    private lateinit var preferencesDataStore: PreferencesDataStore

    @Before
    fun setup() {
        dataStoreScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { File(tempFolder.newFolder(), "test_prefs.preferences_pb") },
        )
        preferencesDataStore = PreferencesDataStore(dataStore)
    }

    @After
    fun tearDown() {
        dataStoreScope.cancel()
    }

    @Test
    fun `set get and clear schedule suppressed window start round-trips and isolates per alarmId`() = runTest {
        assertNull(preferencesDataStore.getScheduleSuppressedWindowStart(1L))
        assertNull(preferencesDataStore.getScheduleSuppressedWindowStart(2L))

        preferencesDataStore.setScheduleSuppressedWindowStart(1L, 1_700_000_000_000L)
        preferencesDataStore.setScheduleSuppressedWindowStart(2L, 1_700_000_999_000L)

        assertEquals(1_700_000_000_000L, preferencesDataStore.getScheduleSuppressedWindowStart(1L))
        assertEquals(1_700_000_999_000L, preferencesDataStore.getScheduleSuppressedWindowStart(2L))

        preferencesDataStore.clearScheduleSuppressedWindowStart(1L)

        assertNull(preferencesDataStore.getScheduleSuppressedWindowStart(1L))
        assertEquals(1_700_000_999_000L, preferencesDataStore.getScheduleSuppressedWindowStart(2L))
    }
}
