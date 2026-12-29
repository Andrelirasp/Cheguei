package dev.carloslira.cheguei.ui.editor

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.carloslira.cheguei.R
import dev.carloslira.cheguei.domain.geo.formatDistance
import dev.carloslira.cheguei.domain.model.TriggerMode
import dev.carloslira.cheguei.domain.schedule.ScheduleDays
import dev.carloslira.cheguei.domain.schedule.formatMinutes
import dev.carloslira.cheguei.ui.permissions.MonitoringPermissionRationaleDialog
import dev.carloslira.cheguei.ui.permissions.areMonitoringPermissionsGranted
import dev.carloslira.cheguei.ui.permissions.hasMonitoringPermissions
import dev.carloslira.cheguei.ui.permissions.requiredMonitoringPermissions
import dev.carloslira.cheguei.ui.theme.CalmCyanContainer
import dev.carloslira.cheguei.ui.theme.CalmCyanOnContainer
import dev.carloslira.cheguei.ui.theme.CalmCyanOnPrimary
import dev.carloslira.cheguei.ui.theme.CalmCyanPrimary
import dev.carloslira.cheguei.ui.theme.CalmError
import dev.carloslira.cheguei.ui.theme.NightOutline
import dev.carloslira.cheguei.ui.theme.NightSurfaceElevated
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmEditorSheet(
    target: EditorTarget,
    onDismiss: () -> Unit,
    viewModel: AlarmEditorViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    var showPermissionRationale by remember { mutableStateOf(false) }
    var editingTimeKind by remember { mutableStateOf<ScheduleTimeField?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val allGranted = areMonitoringPermissionsGranted(context, grants)
        viewModel.onSaveClick(permissionsGranted = allGranted, onSaved = onDismiss)
    }

    LaunchedEffect(target) {
        viewModel.openFor(target)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
        ) {
            Text(
                text = stringResource(
                    if (uiState.isEditing) R.string.editor_title_edit else R.string.editor_title_create,
                ),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = viewModel::onSearchQueryChanged,
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(text = stringResource(R.string.editor_search_placeholder))
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                trailingIcon = {
                    when {
                        uiState.isSearchingAddress -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
                        }
                        uiState.searchQuery.isNotBlank() -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = viewModel::onSearchAddressSubmit) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = stringResource(R.string.editor_search_submit_cd),
                                        tint = CalmCyanPrimary,
                                    )
                                }
                                IconButton(onClick = { viewModel.onSearchQueryChanged("") }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.editor_search_clear_cd),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Search,
                ),
                keyboardActions = KeyboardActions(
                    onSearch = { viewModel.onSearchAddressSubmit() },
                ),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CalmCyanPrimary,
                    unfocusedBorderColor = NightOutline,
                    focusedContainerColor = NightSurfaceElevated,
                    unfocusedContainerColor = NightSurfaceElevated,
                ),
            )

            if (uiState.searchError) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.editor_search_no_results),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (uiState.searchResults.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = NightSurfaceElevated,
                    border = BorderStroke(1.dp, NightOutline),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        uiState.searchResults.forEachIndexed { index, result ->
                            if (index > 0) {
                                HorizontalDivider(color = NightOutline.copy(alpha = 0.6f))
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.onSearchResultSelected(result) }
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Place,
                                    contentDescription = null,
                                    tint = CalmCyanPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = result.displayAddress,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            MapLibreEditorView(
                latitude = uiState.latitude,
                longitude = uiState.longitude,
                radiusMeters = uiState.radiusMeters,
                hasLocationPermission = uiState.hasLocationPermission,
                onMapTap = viewModel::onCoordinateSelected,
                onCenterOnUserClick = viewModel::onCenterOnUserLocation,
            )

            Spacer(modifier = Modifier.height(12.dp))

            val addressStatusText = when {
                uiState.isGeocoding -> stringResource(R.string.editor_geocoding_loading)
                uiState.address.isNotBlank() -> uiState.address
                else -> stringResource(
                    R.string.editor_coordinates_fallback,
                    formatCoordinates(uiState.latitude, uiState.longitude),
                )
            }
            Text(
                text = addressStatusText,
                style = MaterialTheme.typography.bodyLarge,
                color = if (uiState.address.isNotBlank() && !uiState.isGeocoding) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            if (!uiState.isEditing) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.editor_map_empty_prompt),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.editor_radius_label),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = formatDistance(uiState.radiusMeters.toFloat()),
                    style = MaterialTheme.typography.titleLarge,
                    color = CalmCyanPrimary,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Slider(
                value = uiState.sliderStepIndex,
                onValueChange = viewModel::onRadiusStepChanged,
                valueRange = 0f..AlarmEditorUiState.MAX_SLIDER_STEP.toFloat(),
                steps = AlarmEditorUiState.MAX_SLIDER_STEP - 1,
                colors = SliderDefaults.colors(
                    thumbColor = CalmCyanPrimary,
                    activeTrackColor = CalmCyanPrimary,
                    inactiveTrackColor = NightSurfaceElevated,
                ),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.editor_radius_min),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.editor_radius_max),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            OutlinedTextField(
                value = uiState.label,
                onValueChange = viewModel::onLabelChanged,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.editor_nickname_label)) },
                placeholder = { Text(stringResource(R.string.editor_nickname_placeholder)) },
                isError = uiState.labelError,
                supportingText = if (uiState.labelError) {
                    {
                        Text(
                            text = stringResource(R.string.editor_nickname_error),
                            color = CalmError,
                        )
                    }
                } else {
                    null
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = NightSurfaceElevated,
                    unfocusedContainerColor = NightSurfaceElevated,
                    focusedBorderColor = CalmCyanPrimary,
                    unfocusedBorderColor = NightOutline,
                    errorBorderColor = CalmError,
                ),
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = stringResource(R.string.editor_trigger_mode_label),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = uiState.triggerMode == TriggerMode.ENTER,
                    onClick = { viewModel.onTriggerModeChanged(TriggerMode.ENTER) },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                    label = { Text(stringResource(R.string.editor_trigger_enter)) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = NightSurfaceElevated,
                        selectedContainerColor = CalmCyanContainer,
                        selectedLabelColor = CalmCyanOnContainer,
                    ),
                )
                FilterChip(
                    selected = uiState.triggerMode == TriggerMode.EXIT,
                    onClick = { viewModel.onTriggerModeChanged(TriggerMode.EXIT) },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                    label = { Text(stringResource(R.string.editor_trigger_exit)) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = NightSurfaceElevated,
                        selectedContainerColor = CalmCyanContainer,
                        selectedLabelColor = CalmCyanOnContainer,
                    ),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            EditorSwitchRow(
                label = stringResource(R.string.editor_gradual_volume),
                checked = uiState.gradualVolume,
                onCheckedChange = viewModel::onGradualVolumeChanged,
            )

            EditorSwitchRow(
                label = stringResource(R.string.editor_vibration),
                checked = uiState.vibrationEnabled,
                onCheckedChange = viewModel::onVibrationChanged,
            )

            EditorSwitchRow(
                label = stringResource(R.string.editor_headphone_only),
                subtitle = stringResource(R.string.editor_headphone_only_subtitle),
                checked = uiState.headphoneOnly,
                onCheckedChange = viewModel::onHeadphoneOnlyChanged,
            )

            EditorSwitchRow(
                label = stringResource(R.string.editor_schedule_toggle),
                subtitle = stringResource(R.string.editor_schedule_subtitle),
                checked = uiState.scheduleEnabled,
                onCheckedChange = viewModel::onScheduleEnabledChanged,
            )

            AnimatedVisibility(visible = uiState.scheduleEnabled) {
                ScheduleConfigSection(
                    daysMask = uiState.scheduleDaysMask,
                    startMinutes = uiState.scheduleStartMinutes,
                    endMinutes = uiState.scheduleEndMinutes,
                    daysError = uiState.scheduleDaysError,
                    timeError = uiState.scheduleTimeError,
                    onPresetSelected = viewModel::onSchedulePresetSelected,
                    onDayToggled = viewModel::onScheduleDayToggled,
                    onStartTimeClick = { editingTimeKind = ScheduleTimeField.START },
                    onEndTimeClick = { editingTimeKind = ScheduleTimeField.END },
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    val hasInvalidSchedule = uiState.scheduleEnabled &&
                        (uiState.scheduleDaysMask == 0 || uiState.scheduleStartMinutes == uiState.scheduleEndMinutes)
                    val willPotentiallyMonitor = uiState.alarmId == null || uiState.isEnabled || uiState.scheduleEnabled
                    if (uiState.label.trim().isEmpty() ||
                        hasInvalidSchedule ||
                        !willPotentiallyMonitor ||
                        hasMonitoringPermissions(context)
                    ) {
                        viewModel.onSaveClick(
                            permissionsGranted = !willPotentiallyMonitor || hasMonitoringPermissions(context),
                            onSaved = onDismiss,
                        )
                    } else {
                        showPermissionRationale = true
                    }
                },
                enabled = !uiState.isSaving && !uiState.isDeleting,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CalmCyanPrimary,
                    contentColor = CalmCyanOnPrimary,
                ),
            ) {
                Text(
                    text = stringResource(R.string.editor_save),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            if (uiState.alarmId != null) {
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = viewModel::onDeleteRequest,
                    enabled = !uiState.isSaving && !uiState.isDeleting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = CalmError,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.editor_delete),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }

    if (uiState.showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = viewModel::onDeleteDismiss,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = stringResource(R.string.editor_delete_dialog_title),
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.editor_delete_dialog_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            dismissButton = {
                TextButton(onClick = viewModel::onDeleteDismiss) {
                    Text(stringResource(R.string.editor_delete_cancel))
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.onDeleteConfirm(onDeleted = onDismiss) },
                    colors = ButtonDefaults.textButtonColors(contentColor = CalmError),
                ) {
                    Text(stringResource(R.string.editor_delete_confirm))
                }
            },
        )
    }

    if (showPermissionRationale) {
        MonitoringPermissionRationaleDialog(
            onContinue = {
                showPermissionRationale = false
                permissionLauncher.launch(requiredMonitoringPermissions())
            },
            onDismiss = {
                showPermissionRationale = false
                viewModel.onSaveClick(permissionsGranted = false, onSaved = onDismiss)
            },
        )
    }

    editingTimeKind?.let { field ->
        val initialMinutes = when (field) {
            ScheduleTimeField.START -> uiState.scheduleStartMinutes
            ScheduleTimeField.END -> uiState.scheduleEndMinutes
        }
        ScheduleTimePickerDialog(
            title = stringResource(
                when (field) {
                    ScheduleTimeField.START -> R.string.editor_schedule_picker_start_title
                    ScheduleTimeField.END -> R.string.editor_schedule_picker_end_title
                },
            ),
            initialMinutes = initialMinutes,
            onDismiss = { editingTimeKind = null },
            onConfirm = { totalMinutes ->
                when (field) {
                    ScheduleTimeField.START -> viewModel.onScheduleStartMinutesChanged(totalMinutes)
                    ScheduleTimeField.END -> viewModel.onScheduleEndMinutesChanged(totalMinutes)
                }
                editingTimeKind = null
            },
        )
    }
}

private enum class ScheduleTimeField {
    START,
    END,
}

private val SCHEDULE_WEEKDAY_CHIPS = listOf(
    ScheduleDays.MONDAY to "S",
    ScheduleDays.TUESDAY to "T",
    ScheduleDays.WEDNESDAY to "Q",
    ScheduleDays.THURSDAY to "Q",
    ScheduleDays.FRIDAY to "S",
    ScheduleDays.SATURDAY to "S",
    ScheduleDays.SUNDAY to "D",
)

@Composable
private fun ScheduleConfigSection(
    daysMask: Int,
    startMinutes: Int,
    endMinutes: Int,
    daysError: Boolean,
    timeError: Boolean,
    onPresetSelected: (Int) -> Unit,
    onDayToggled: (Int) -> Unit,
    onStartTimeClick: () -> Unit,
    onEndTimeClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = daysMask == ScheduleDays.WEEKDAYS_MASK,
                onClick = { onPresetSelected(ScheduleDays.WEEKDAYS_MASK) },
                modifier = Modifier.weight(1f),
                label = { Text(stringResource(R.string.editor_schedule_preset_weekdays)) },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = NightSurfaceElevated,
                    selectedContainerColor = CalmCyanContainer,
                    selectedLabelColor = CalmCyanOnContainer,
                ),
            )
            FilterChip(
                selected = daysMask == ScheduleDays.WEEKENDS_MASK,
                onClick = { onPresetSelected(ScheduleDays.WEEKENDS_MASK) },
                modifier = Modifier.weight(1f),
                label = { Text(stringResource(R.string.editor_schedule_preset_weekends)) },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = NightSurfaceElevated,
                    selectedContainerColor = CalmCyanContainer,
                    selectedLabelColor = CalmCyanOnContainer,
                ),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SCHEDULE_WEEKDAY_CHIPS.forEach { (dayBit, label) ->
                val selected = (daysMask and dayBit) != 0
                Surface(
                    onClick = { onDayToggled(dayBit) },
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                    shape = CircleShape,
                    color = if (selected) CalmCyanContainer else NightSurfaceElevated,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (selected) CalmCyanPrimary else NightOutline,
                    ),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) {
                                CalmCyanOnContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }

        if (daysError) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.editor_schedule_days_error),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onStartTimeClick,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, NightOutline),
            ) {
                Text(
                    text = "${stringResource(R.string.editor_schedule_start_label)}: ${formatMinutes(startMinutes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            OutlinedButton(
                onClick = onEndTimeClick,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, NightOutline),
            ) {
                Text(
                    text = "${stringResource(R.string.editor_schedule_end_label)}: ${formatMinutes(endMinutes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        if (startMinutes > endMinutes) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.editor_schedule_overnight_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (timeError) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.editor_schedule_time_error),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleTimePickerDialog(
    title: String,
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val clamped = initialMinutes.coerceIn(0, 1439)
    val timePickerState = rememberTimePickerState(
        initialHour = clamped / 60,
        initialMinute = clamped % 60,
        is24Hour = true,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            TimePicker(state = timePickerState)
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.editor_delete_cancel))
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(timePickerState.hour * 60 + timePickerState.minute)
                },
            ) {
                Text(stringResource(R.string.editor_schedule_picker_confirm))
            }
        },
    )
}

@Composable
private fun EditorSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

private fun formatCoordinates(latitude: Double, longitude: Double): String =
    String.format(Locale.US, "%.4f, %.4f", latitude, longitude)
