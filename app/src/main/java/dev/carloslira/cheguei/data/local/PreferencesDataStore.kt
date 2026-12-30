package dev.carloslira.cheguei.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.carloslira.cheguei.domain.model.AlarmConstraints
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PreferencesDataStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val defaultRadiusMeters: Flow<Int> = dataStore.data.map { prefs ->
        prefs[KEY_DEFAULT_RADIUS_METERS] ?: AlarmConstraints.DEFAULT_RADIUS_METERS
    }

    val batteryPromptDismissed: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_BATTERY_PROMPT_DISMISSED] ?: false
    }

    val gradualVolumeDefault: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_GRADUAL_VOLUME_DEFAULT] ?: true
    }

    val vibrationDefault: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_VIBRATION_DEFAULT] ?: true
    }

    val lastUpdateCheckEpochMs: Flow<Long> = dataStore.data.map { prefs ->
        prefs[KEY_LAST_UPDATE_CHECK_EPOCH_MS] ?: 0L
    }

    val dismissedUpdateVersion: Flow<String?> = dataStore.data.map { prefs ->
        prefs[KEY_DISMISSED_UPDATE_VERSION]
    }

    suspend fun setBatteryPromptDismissed(dismissed: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_BATTERY_PROMPT_DISMISSED] = dismissed
        }
    }

    suspend fun setLastUpdateCheckEpochMs(epochMs: Long) {
        dataStore.edit { prefs ->
            prefs[KEY_LAST_UPDATE_CHECK_EPOCH_MS] = epochMs
        }
    }

    suspend fun setDismissedUpdateVersion(versionTag: String?) {
        dataStore.edit { prefs ->
            if (versionTag == null) {
                prefs.remove(KEY_DISMISSED_UPDATE_VERSION)
            } else {
                prefs[KEY_DISMISSED_UPDATE_VERSION] = versionTag
            }
        }
    }

    suspend fun setScheduleSuppressedWindowStart(alarmId: Long, windowStartEpochMs: Long) {
        val key = scheduleSuppressedWindowKey(alarmId)
        dataStore.edit { prefs ->
            prefs[key] = windowStartEpochMs
        }
    }

    suspend fun getScheduleSuppressedWindowStart(alarmId: Long): Long? {
        val key = scheduleSuppressedWindowKey(alarmId)
        return dataStore.data.first()[key]
    }

    suspend fun clearScheduleSuppressedWindowStart(alarmId: Long) {
        val key = scheduleSuppressedWindowKey(alarmId)
        dataStore.edit { prefs ->
            prefs.remove(key)
        }
    }

    private fun scheduleSuppressedWindowKey(alarmId: Long) =
        longPreferencesKey("schedule_suppressed_window_$alarmId")

    companion object {
        private val KEY_DEFAULT_RADIUS_METERS = intPreferencesKey("default_radius_meters")
        private val KEY_BATTERY_PROMPT_DISMISSED = booleanPreferencesKey("battery_prompt_dismissed")
        private val KEY_GRADUAL_VOLUME_DEFAULT = booleanPreferencesKey("gradual_volume_default")
        private val KEY_VIBRATION_DEFAULT = booleanPreferencesKey("vibration_default")
        private val KEY_LAST_UPDATE_CHECK_EPOCH_MS = longPreferencesKey("last_update_check_epoch_ms")
        private val KEY_DISMISSED_UPDATE_VERSION = stringPreferencesKey("dismissed_update_version")
    }
}
