package dev.carloslira.cheguei.ui.debug

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.carloslira.cheguei.domain.geo.GeoUtils
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.carloslira.cheguei.BuildConfig
import dev.carloslira.cheguei.R
import dev.carloslira.cheguei.domain.model.LocationAlarm

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DebugSimulatorSheet(
    alarms: List<LocationAlarm>,
    onDismiss: () -> Unit,
) {
    if (!BuildConfig.DEBUG) return

    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activeAlarms = remember(alarms) { alarms.filter { it.isEnabled } }

    var selectedAlarmId by remember(activeAlarms) {
        mutableStateOf(activeAlarms.firstOrNull()?.id)
    }
    val selectedAlarm = activeAlarms.firstOrNull { it.id == selectedAlarmId } ?: activeAlarms.firstOrNull()

    var latText by remember { mutableStateOf(selectedAlarm?.latitude?.toString().orEmpty()) }
    var lngText by remember { mutableStateOf(selectedAlarm?.longitude?.toString().orEmpty()) }
    var stepProgress by remember { mutableStateOf<String?>(null) }
    var isSimulating by remember { mutableStateOf(false) }
    var coordinateError by remember { mutableStateOf(false) }
    var manualInjectCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(selectedAlarm?.id) {
        if (selectedAlarm != null) {
            latText = selectedAlarm.latitude.toString()
            lngText = selectedAlarm.longitude.toString()
            coordinateError = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.debug_simulator_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            if (activeAlarms.isEmpty() || selectedAlarm == null) {
                Text(
                    text = stringResource(R.string.debug_simulator_no_active),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    activeAlarms.forEach { alarm ->
                        FilterChip(
                            selected = alarm.id == selectedAlarm.id,
                            onClick = { selectedAlarmId = alarm.id },
                            label = { Text(text = alarm.label) },
                        )
                    }
                }

                Button(
                    onClick = {
                        if (isSimulating) return@Button
                        isSimulating = true
                        MockRouteSimulator.startSteppedSimulation(
                            context = context,
                            alarm = selectedAlarm,
                            onStepProgress = { progress ->
                                stepProgress = progress
                            },
                            onFinished = {
                                isSimulating = false
                            },
                        )
                    },
                    enabled = !isSimulating,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(text = stringResource(R.string.debug_simulator_run_stepped))
                }

                FilledTonalButton(
                    onClick = {
                        if (isSimulating) return@FilledTonalButton
                        isSimulating = true
                        MockRouteSimulator.startTunnelSimulation(
                            context = context,
                            alarm = selectedAlarm,
                            onStepProgress = { progress ->
                                stepProgress = progress
                            },
                            onFinished = {
                                isSimulating = false
                            },
                        )
                    },
                    enabled = !isSimulating,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(text = stringResource(R.string.debug_simulator_run_tunnel))
                }

                stepProgress?.let { progress ->
                    Text(
                        text = progress,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = stringResource(R.string.debug_simulator_manual_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        value = latText,
                        onValueChange = {
                            latText = it
                            coordinateError = false
                        },
                        label = { Text("Lat") },
                        singleLine = true,
                        isError = coordinateError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = lngText,
                        onValueChange = {
                            lngText = it
                            coordinateError = false
                        },
                        label = { Text("Lng") },
                        singleLine = true,
                        isError = coordinateError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                }

                if (coordinateError) {
                    Text(
                        text = "Coordenadas inválidas (-90..90, -180..180).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                FilledTonalButton(
                    onClick = {
                        val lat = latText.trim().replace(',', '.').toDoubleOrNull()
                        val lng = lngText.trim().replace(',', '.').toDoubleOrNull()
                        if (lat == null || lng == null || !GeoUtils.isValidCoordinate(lat, lng)) {
                            coordinateError = true
                            return@FilledTonalButton
                        }
                        coordinateError = false
                        val shouldReset = manualInjectCount == 0
                        manualInjectCount += 1
                        MockRouteSimulator.injectCoordinate(
                            context = context,
                            latitude = lat,
                            longitude = lng,
                            resetValidator = shouldReset,
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(text = stringResource(R.string.debug_simulator_inject))
                }
            }
        }
    }
}
