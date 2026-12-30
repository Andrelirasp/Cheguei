package dev.carloslira.cheguei.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PreferencesDataStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val batteryPromptDismissed: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_BATTERY_PROMPT_DISMISSED] ?: false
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

    companion object {
        private val KEY_BATTERY_PROMPT_DISMISSED = booleanPreferencesKey("battery_prompt_dismissed")
        private val KEY_LAST_UPDATE_CHECK_EPOCH_MS = longPreferencesKey("last_update_check_epoch_ms")
        private val KEY_DISMISSED_UPDATE_VERSION = stringPreferencesKey("dismissed_update_version")
    }
}
