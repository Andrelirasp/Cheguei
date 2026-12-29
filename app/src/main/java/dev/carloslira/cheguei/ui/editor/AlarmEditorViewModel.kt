package dev.carloslira.cheguei.ui.editor

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.carloslira.cheguei.data.geo.AddressSearchResult
import dev.carloslira.cheguei.data.geo.ReverseGeocoder
import dev.carloslira.cheguei.data.local.PreferencesDataStore
import dev.carloslira.cheguei.data.repository.AlarmRepository
import dev.carloslira.cheguei.domain.model.LocationAlarm
import dev.carloslira.cheguei.domain.model.TriggerMode
import dev.carloslira.cheguei.domain.schedule.ScheduleWindowCalculator
import dev.carloslira.cheguei.service.LocationServiceController
import dev.carloslira.cheguei.service.ScheduleAlarmManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.ZonedDateTime
import javax.inject.Inject

@HiltViewModel
class AlarmEditorViewModel internal constructor(
    private val alarmRepository: AlarmRepository,
    private val preferencesDataStore: PreferencesDataStore,
    private val reverseGeocoder: ReverseGeocoder,
    private val locationServiceController: LocationServiceController,
    private val scheduleAlarmManager: ScheduleAlarmManager,
    private val scheduleWindowCalculator: ScheduleWindowCalculator,
    private val clock: () -> ZonedDateTime = { ZonedDateTime.now() },
    private val hasLocationPermissionProvider: () -> Boolean,
    private val lastKnownLocationProvider: () -> Pair<Double, Double>?,
) : ViewModel() {

    @Inject
    constructor(
        alarmRepository: AlarmRepository,
        preferencesDataStore: PreferencesDataStore,
        reverseGeocoder: ReverseGeocoder,
        locationServiceController: LocationServiceController,
        scheduleAlarmManager: ScheduleAlarmManager,
        scheduleWindowCalculator: ScheduleWindowCalculator,
        @ApplicationContext context: Context,
    ) : this(
        alarmRepository = alarmRepository,
        preferencesDataStore = preferencesDataStore,
        reverseGeocoder = reverseGeocoder,
        locationServiceController = locationServiceController,
        scheduleAlarmManager = scheduleAlarmManager,
        scheduleWindowCalculator = scheduleWindowCalculator,
        clock = { ZonedDateTime.now() },
        hasLocationPermissionProvider = {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
        },
        lastKnownLocationProvider = {
            readLastKnownLocation(context)
        },
    )

    private val _uiState = MutableStateFlow(AlarmEditorUiState())
    val uiState: StateFlow<AlarmEditorUiState> = _uiState.asStateFlow()

    private var openJob: Job? = null
    private var geocodeJob: Job? = null
    private var searchJob: Job? = null

    fun openFor(target: EditorTarget) {
        openJob?.cancel()
        geocodeJob?.cancel()
        searchJob?.cancel()

        val hasPermission = hasLocationPermissionProvider()
        openJob = viewModelScope.launch {
            when (target) {
                is EditorTarget.Create -> {
                    val defaultRadius = preferencesDataStore.defaultRadiusMeters.first()
                        .coerceIn(
                            AlarmEditorUiState.MIN_RADIUS_METERS,
                            AlarmEditorUiState.MAX_RADIUS_METERS,
                        )
                    val gradualVolume = preferencesDataStore.gradualVolumeDefault.first()
                    val vibrationEnabled = preferencesDataStore.vibrationDefault.first()

                    val initialCoords = if (hasPermission) {
                        lastKnownLocationProvider()
                    } else {
                        null
                    }
                    val lat = initialCoords?.first ?: AlarmEditorUiState.DEFAULT_LATITUDE
                    val lng = initialCoords?.second ?: AlarmEditorUiState.DEFAULT_LONGITUDE

                    _uiState.value = AlarmEditorUiState(
                        latitude = lat,
                        longitude = lng,
                        radiusMeters = defaultRadius,
                        gradualVolume = gradualVolume,
                        vibrationEnabled = vibrationEnabled,
                        isEnabled = true,
                        hasLocationPermission = hasPermission,
                    )
                    startReverseGeocode(lat, lng)
                }

                is EditorTarget.Edit -> {
                    val alarm = alarmRepository.getById(target.alarmId) ?: return@launch
                    _uiState.value = AlarmEditorUiState(
                        alarmId = alarm.id,
                        label = alarm.label.take(AlarmEditorUiState.MAX_LABEL_LENGTH),
                        address = alarm.address.take(AlarmEditorUiState.MAX_ADDRESS_LENGTH),
                        latitude = alarm.latitude,
                        longitude = alarm.longitude,
                        radiusMeters = alarm.radiusMeters.coerceIn(
                            AlarmEditorUiState.MIN_RADIUS_METERS,
                            AlarmEditorUiState.MAX_RADIUS_METERS,
                        ),
                        triggerMode = alarm.triggerMode,
                        gradualVolume = alarm.gradualVolume,
                        vibrationEnabled = alarm.vibrationEnabled,
                        headphoneOnly = alarm.headphoneOnly,
                        scheduleEnabled = alarm.scheduleEnabled,
                        scheduleDaysMask = alarm.scheduleDaysMask,
                        scheduleStartMinutes = alarm.scheduleStartMinutes,
                        scheduleEndMinutes = alarm.scheduleEndMinutes,
                        armedBySchedule = alarm.armedBySchedule,
                        isEnabled = alarm.isEnabled,
                        createdAt = alarm.createdAt,
                        hasLocationPermission = hasPermission,
                    )
                }
            }
        }
    }

    fun onCoordinateSelected(latitude: Double, longitude: Double) {
        _uiState.update {
            it.copy(
                latitude = latitude,
                longitude = longitude,
            )
        }
        startReverseGeocode(latitude, longitude)
    }

    fun onCenterOnUserLocation() {
        if (!hasLocationPermissionProvider()) return
        val coords = lastKnownLocationProvider() ?: return
        onCoordinateSelected(coords.first, coords.second)
    }

    fun onSearchQueryChanged(query: String) {
        val isBlank = query.isBlank()
        if (isBlank) {
            searchJob?.cancel()
        }
        _uiState.update {
            it.copy(
                searchQuery = query.take(AlarmEditorUiState.MAX_ADDRESS_LENGTH),
                searchError = false,
                isSearchingAddress = if (isBlank) false else it.isSearchingAddress,
                searchResults = if (isBlank) emptyList() else it.searchResults,
            )
        }
    }

    fun onSearchAddressSubmit() {
        val query = _uiState.value.searchQuery.trim()
        if (query.isEmpty()) return

        searchJob?.cancel()
        _uiState.update {
            it.copy(
                isSearchingAddress = true,
                searchError = false,
            )
        }
        searchJob = viewModelScope.launch {
            val results = reverseGeocoder.searchAddresses(query)
            _uiState.update {
                it.copy(
                    isSearchingAddress = false,
                    searchResults = results,
                    searchError = results.isEmpty(),
                )
            }
        }
    }

    fun onSearchResultSelected(result: AddressSearchResult) {
        geocodeJob?.cancel()
        searchJob?.cancel()
        _uiState.update {
            it.copy(
                latitude = result.latitude,
                longitude = result.longitude,
                address = result.displayAddress.take(AlarmEditorUiState.MAX_ADDRESS_LENGTH),
                searchQuery = "",
                searchResults = emptyList(),
                searchError = false,
                isSearchingAddress = false,
                isGeocoding = false,
            )
        }
    }

    fun onLabelChanged(value: String) {
        _uiState.update {
            it.copy(
                label = value.take(AlarmEditorUiState.MAX_LABEL_LENGTH),
                labelError = false,
            )
        }
    }

    fun onRadiusStepChanged(stepIndex: Float) {
        val radius = stepIndexToRadius(stepIndex)
        _uiState.update {
            it.copy(radiusMeters = radius)
        }
    }

    fun onTriggerModeChanged(mode: TriggerMode) {
        _uiState.update {
            it.copy(triggerMode = mode)
        }
    }

    fun onGradualVolumeChanged(enabled: Boolean) {
        _uiState.update {
            it.copy(gradualVolume = enabled)
        }
    }

    fun onVibrationChanged(enabled: Boolean) {
        _uiState.update {
            it.copy(vibrationEnabled = enabled)
        }
    }

    fun onHeadphoneOnlyChanged(enabled: Boolean) {
        _uiState.update {
            it.copy(headphoneOnly = enabled)
        }
    }

    fun onScheduleEnabledChanged(enabled: Boolean) {
        _uiState.update { state ->
            val shouldInitTimes = enabled &&
                state.scheduleStartMinutes == 0 &&
                state.scheduleEndMinutes == 0
            state.copy(
                scheduleEnabled = enabled,
                scheduleStartMinutes = if (shouldInitTimes) {
                    AlarmEditorUiState.DEFAULT_SCHEDULE_START_MINUTES
                } else {
                    state.scheduleStartMinutes
                },
                scheduleEndMinutes = if (shouldInitTimes) {
                    AlarmEditorUiState.DEFAULT_SCHEDULE_END_MINUTES
                } else {
                    state.scheduleEndMinutes
                },
                scheduleDaysError = false,
                scheduleTimeError = false,
            )
        }
    }

    fun onScheduleDayToggled(dayBit: Int) {
        _uiState.update {
            it.copy(
                scheduleDaysMask = it.scheduleDaysMask xor dayBit,
                scheduleDaysError = false,
            )
        }
    }

    fun onSchedulePresetSelected(mask: Int) {
        _uiState.update {
            it.copy(
                scheduleDaysMask = mask,
                scheduleDaysError = false,
            )
        }
    }

    fun onScheduleStartMinutesChanged(minutes: Int) {
        _uiState.update {
            it.copy(
                scheduleStartMinutes = minutes.coerceIn(0, 1439),
                scheduleTimeError = false,
            )
        }
    }

    fun onScheduleEndMinutesChanged(minutes: Int) {
        _uiState.update {
            it.copy(
                scheduleEndMinutes = minutes.coerceIn(0, 1439),
                scheduleTimeError = false,
            )
        }
    }

    fun onSaveClick(
        permissionsGranted: Boolean = true,
        onSaved: () -> Unit,
    ) {
        val current = _uiState.value
        if (current.isSaving || current.isDeleting) return

        val sanitizedLabel = current.label.trim().take(AlarmEditorUiState.MAX_LABEL_LENGTH)
        if (sanitizedLabel.isEmpty()) {
            _uiState.update { it.copy(labelError = true) }
            return
        }

        if (current.scheduleEnabled) {
            if (current.scheduleDaysMask == 0) {
                _uiState.update { it.copy(scheduleDaysError = true) }
                return
            }
            if (current.scheduleStartMinutes == current.scheduleEndMinutes) {
                _uiState.update { it.copy(scheduleTimeError = true) }
                return
            }
        }

        val sanitizedAddress = current.address.trim().take(AlarmEditorUiState.MAX_ADDRESS_LENGTH)
        val isNewAlarm = current.alarmId == null
        val (targetEnabled, targetArmedBySchedule) = if (current.scheduleEnabled) {
            val inside = scheduleWindowCalculator.isInsideWindow(
                daysMask = current.scheduleDaysMask,
                startMinutes = current.scheduleStartMinutes,
                endMinutes = current.scheduleEndMinutes,
                now = clock(),
            )
            inside to inside
        } else {
            (if (isNewAlarm) true else current.isEnabled) to false
        }
        val finalEnabled = if (permissionsGranted) targetEnabled else false
        val finalArmedBySchedule = if (permissionsGranted) targetArmedBySchedule else false
        val alarm = LocationAlarm(
            id = current.alarmId ?: 0L,
            label = sanitizedLabel,
            address = sanitizedAddress,
            latitude = current.latitude,
            longitude = current.longitude,
            radiusMeters = current.radiusMeters.coerceIn(
                AlarmEditorUiState.MIN_RADIUS_METERS,
                AlarmEditorUiState.MAX_RADIUS_METERS,
            ),
            triggerMode = current.triggerMode,
            isEnabled = finalEnabled,
            gradualVolume = current.gradualVolume,
            vibrationEnabled = current.vibrationEnabled,
            headphoneOnly = current.headphoneOnly,
            scheduleEnabled = current.scheduleEnabled,
            scheduleDaysMask = current.scheduleDaysMask,
            scheduleStartMinutes = current.scheduleStartMinutes,
            scheduleEndMinutes = current.scheduleEndMinutes,
            armedBySchedule = finalArmedBySchedule,
            createdAt = current.createdAt ?: System.currentTimeMillis(),
        )

        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            try {
                val savedId = alarmRepository.upsert(alarm)
                val savedAlarm = alarm.copy(id = if (alarm.id == 0L) savedId else alarm.id)
                scheduleAlarmManager.scheduleForAlarm(savedAlarm)
                val hasActiveAlarms = finalEnabled ||
                    alarmRepository.observeAlarms().firstOrNull().orEmpty()
                        .any { it.id != savedAlarm.id && it.isEnabled }
                locationServiceController.syncMonitoring(hasActiveAlarms)
                onSaved()
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }

    fun onDeleteRequest() {
        if (_uiState.value.alarmId == null) return
        _uiState.update { it.copy(showDeleteConfirmation = true) }
    }

    fun onDeleteDismiss() {
        _uiState.update { it.copy(showDeleteConfirmation = false) }
    }

    fun onDeleteConfirm(onDeleted: () -> Unit) {
        val current = _uiState.value
        val alarmId = current.alarmId ?: return
        if (current.isSaving || current.isDeleting) return

        _uiState.update {
            it.copy(
                isDeleting = true,
                showDeleteConfirmation = false,
            )
        }
        viewModelScope.launch {
            try {
                alarmRepository.deleteById(alarmId)
                scheduleAlarmManager.cancelForAlarm(alarmId)
                val hasActiveAlarms = alarmRepository.observeAlarms().firstOrNull().orEmpty()
                    .any { it.id != alarmId && it.isEnabled }
                locationServiceController.syncMonitoring(hasActiveAlarms)
                onDeleted()
            } finally {
                _uiState.update { it.copy(isDeleting = false) }
            }
        }
    }

    private fun startReverseGeocode(latitude: Double, longitude: Double) {
        geocodeJob?.cancel()
        _uiState.update { it.copy(isGeocoding = true) }
        geocodeJob = viewModelScope.launch {
            val resolvedAddress = reverseGeocoder.reverseGeocode(latitude, longitude)
                ?.trim()
                ?.take(AlarmEditorUiState.MAX_ADDRESS_LENGTH)
                .orEmpty()
            _uiState.update { state ->
                if (state.latitude == latitude && state.longitude == longitude) {
                    state.copy(
                        address = resolvedAddress,
                        isGeocoding = false,
                    )
                } else {
                    state.copy(isGeocoding = false)
                }
            }
        }
    }

    companion object {
        private fun readLastKnownLocation(context: Context): Pair<Double, Double>? {
            val hasFineLocation = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasFineLocation) return null

            val locationManager =
                context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                    ?: return null

            return try {
                val location = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                    ?: locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                location?.let { it.latitude to it.longitude }
            } catch (_: SecurityException) {
                null
            }
        }
    }
}
