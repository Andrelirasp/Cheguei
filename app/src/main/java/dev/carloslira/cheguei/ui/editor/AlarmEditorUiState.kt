package dev.carloslira.cheguei.ui.editor

import dev.carloslira.cheguei.data.geo.AddressSearchResult
import dev.carloslira.cheguei.domain.model.TriggerMode
import kotlin.math.roundToInt

data class AlarmEditorUiState(
    val alarmId: Long? = null,
    val label: String = "",
    val address: String = "",
    val searchQuery: String = "",
    val isSearchingAddress: Boolean = false,
    val searchResults: List<AddressSearchResult> = emptyList(),
    val searchError: Boolean = false,
    val latitude: Double = DEFAULT_LATITUDE,
    val longitude: Double = DEFAULT_LONGITUDE,
    val radiusMeters: Int = DEFAULT_RADIUS_METERS,
    val triggerMode: TriggerMode = TriggerMode.ENTER,
    val gradualVolume: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val isEnabled: Boolean = true,
    val createdAt: Long? = null,
    val isGeocoding: Boolean = false,
    val isSaving: Boolean = false,
    val isDeleting: Boolean = false,
    val showDeleteConfirmation: Boolean = false,
    val labelError: Boolean = false,
    val hasLocationPermission: Boolean = false,
) {
    val isEditing: Boolean
        get() = alarmId != null

    val sliderStepIndex: Float
        get() = radiusToStepIndex(radiusMeters)

    companion object {
        const val DEFAULT_LATITUDE = -23.5505
        const val DEFAULT_LONGITUDE = -46.6333
        const val MIN_RADIUS_METERS = 200
        const val MAX_RADIUS_METERS = 5000
        const val DEFAULT_RADIUS_METERS = 500
        const val MAX_LABEL_LENGTH = 60
        const val MAX_ADDRESS_LENGTH = 140
        const val MAX_SLIDER_STEP = 56
        const val TRANSITION_STEP_INDEX = 16
        const val TRANSITION_RADIUS_METERS = 1000
    }
}

fun stepIndexToRadius(index: Float): Int {
    val step = index.roundToInt().coerceIn(0, AlarmEditorUiState.MAX_SLIDER_STEP)
    return if (step <= AlarmEditorUiState.TRANSITION_STEP_INDEX) {
        AlarmEditorUiState.MIN_RADIUS_METERS + step * 50
    } else {
        AlarmEditorUiState.TRANSITION_RADIUS_METERS +
            (step - AlarmEditorUiState.TRANSITION_STEP_INDEX) * 100
    }
}

fun radiusToStepIndex(meters: Int): Float {
    val clamped = meters.coerceIn(
        AlarmEditorUiState.MIN_RADIUS_METERS,
        AlarmEditorUiState.MAX_RADIUS_METERS,
    )
    return if (clamped <= AlarmEditorUiState.TRANSITION_RADIUS_METERS) {
        ((clamped - AlarmEditorUiState.MIN_RADIUS_METERS) / 50f)
    } else {
        AlarmEditorUiState.TRANSITION_STEP_INDEX +
            ((clamped - AlarmEditorUiState.TRANSITION_RADIUS_METERS) / 100f)
    }
}
