package dev.carloslira.cheguei.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PreferencesDataStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val defaultRadiusMeters: Flow<Int> = dataStore.data.map { prefs ->
        prefs[KEY_DEFAULT_RADIUS_METERS] ?: DEFAULT_RADIUS_METERS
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

    suspend fun setDefaultRadiusMeters(radiusMeters: Int) {
        dataStore.edit { prefs ->
            prefs[KEY_DEFAULT_RADIUS_METERS] = radiusMeters
        }
    }

    suspend fun setBatteryPromptDismissed(dismissed: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_BATTERY_PROMPT_DISMISSED] = dismissed
        }
    }

    suspend fun setGradualVolumeDefault(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_GRADUAL_VOLUME_DEFAULT] = enabled
        }
    }

    suspend fun setVibrationDefault(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_VIBRATION_DEFAULT] = enabled
        }
    }

    companion object {
        const val DEFAULT_RADIUS_METERS = 500
        private val KEY_DEFAULT_RADIUS_METERS = intPreferencesKey("default_radius_meters")
        private val KEY_BATTERY_PROMPT_DISMISSED = booleanPreferencesKey("battery_prompt_dismissed")
        private val KEY_GRADUAL_VOLUME_DEFAULT = booleanPreferencesKey("gradual_volume_default")
        private val KEY_VIBRATION_DEFAULT = booleanPreferencesKey("vibration_default")
    }
}
