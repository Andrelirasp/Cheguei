package dev.carloslira.cheguei.ui.debug

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import dev.carloslira.cheguei.BuildConfig
import dev.carloslira.cheguei.domain.geo.GeoUtils
import dev.carloslira.cheguei.domain.model.LocationAlarm
import dev.carloslira.cheguei.domain.model.TriggerMode
import dev.carloslira.cheguei.service.LocationMonitorService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class SimulatedStep(
    val label: String,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val resetValidator: Boolean,
    val delayAfterMs: Long,
    val speedMps: Float = 0f,
    val bearingDegrees: Double = 0.0,
)

object MockRouteSimulator {

    private const val DEFAULT_ACCURACY_METERS = 12f
    private const val STEP_DELAY_MS = 1_200L
    const val TUNNEL_BLACKOUT_DELAY_MS = 14_000L
    private const val TUNNEL_APPROACH_SPEED_MPS = 15f
    private val simulatorScope: CoroutineScope by lazy {
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    }
    private var activeSimulationJob: Job? = null

    fun buildSteppedApproach(alarm: LocationAlarm): List<SimulatedStep> {
        val accuracy = DEFAULT_ACCURACY_METERS.coerceAtMost((alarm.radiusMeters / 2f).coerceAtLeast(1f))
        return when (alarm.triggerMode) {
            TriggerMode.ENTER -> listOf(
                SimulatedStep(
                    label = "2 km do destino",
                    latitude = offsetNorthMeters(alarm.latitude, 2_000.0),
                    longitude = alarm.longitude,
                    accuracyMeters = accuracy,
                    resetValidator = true,
                    delayAfterMs = STEP_DELAY_MS,
                ),
                SimulatedStep(
                    label = "800 m do destino",
                    latitude = offsetNorthMeters(alarm.latitude, 800.0),
                    longitude = alarm.longitude,
                    accuracyMeters = accuracy,
                    resetValidator = true,
                    delayAfterMs = STEP_DELAY_MS,
                ),
                SimulatedStep(
                    label = "Dentro do raio (leitura 1/2)",
                    latitude = alarm.latitude,
                    longitude = alarm.longitude,
                    accuracyMeters = accuracy,
                    resetValidator = true,
                    delayAfterMs = STEP_DELAY_MS,
                ),
                SimulatedStep(
                    label = "Dentro do raio (leitura 2/2)",
                    latitude = alarm.latitude,
                    longitude = alarm.longitude,
                    accuracyMeters = accuracy,
                    resetValidator = false,
                    delayAfterMs = 0L,
                ),
            )

            TriggerMode.EXIT -> listOf(
                SimulatedStep(
                    label = "Dentro do raio",
                    latitude = alarm.latitude,
                    longitude = alarm.longitude,
                    accuracyMeters = accuracy,
                    resetValidator = true,
                    delayAfterMs = STEP_DELAY_MS,
                ),
                SimulatedStep(
                    label = "Próximo à borda (${(alarm.radiusMeters * 0.8f).toInt()} m)",
                    latitude = offsetNorthMeters(alarm.latitude, alarm.radiusMeters * 0.8),
                    longitude = alarm.longitude,
                    accuracyMeters = accuracy,
                    resetValidator = true,
                    delayAfterMs = STEP_DELAY_MS,
                ),
                SimulatedStep(
                    label = "Fora do raio (leitura 1/2)",
                    latitude = offsetNorthMeters(alarm.latitude, alarm.radiusMeters + 250.0),
                    longitude = alarm.longitude,
                    accuracyMeters = accuracy,
                    resetValidator = true,
                    delayAfterMs = STEP_DELAY_MS,
                ),
                SimulatedStep(
                    label = "Fora do raio (leitura 2/2)",
                    latitude = offsetNorthMeters(alarm.latitude, alarm.radiusMeters + 300.0),
                    longitude = alarm.longitude,
                    accuracyMeters = accuracy,
                    resetValidator = false,
                    delayAfterMs = 0L,
                ),
            )
        }
    }

    fun buildTunnelApproach(alarm: LocationAlarm): List<SimulatedStep> {
        val accuracy = DEFAULT_ACCURACY_METERS.coerceAtMost((alarm.radiusMeters / 2f).coerceAtLeast(1f))
        val arrivalLat = if (alarm.triggerMode == TriggerMode.ENTER) {
            alarm.latitude
        } else {
            offsetNorthMeters(alarm.latitude, alarm.radiusMeters + 250.0)
        }
        val arrivalLatSecond = if (alarm.triggerMode == TriggerMode.ENTER) {
            alarm.latitude
        } else {
            offsetNorthMeters(alarm.latitude, alarm.radiusMeters + 300.0)
        }

        return listOf(
            SimulatedStep(
                label = "1.5 km do destino (em movimento)",
                latitude = offsetNorthMeters(alarm.latitude, 1_500.0),
                longitude = alarm.longitude,
                accuracyMeters = accuracy,
                resetValidator = true,
                delayAfterMs = STEP_DELAY_MS,
                speedMps = TUNNEL_APPROACH_SPEED_MPS,
                bearingDegrees = 180.0,
            ),
            SimulatedStep(
                label = "Túnel sem GPS (14 s)",
                latitude = offsetNorthMeters(alarm.latitude, 1_200.0),
                longitude = alarm.longitude,
                accuracyMeters = accuracy,
                resetValidator = false,
                delayAfterMs = TUNNEL_BLACKOUT_DELAY_MS,
                speedMps = TUNNEL_APPROACH_SPEED_MPS,
                bearingDegrees = 180.0,
            ),
            SimulatedStep(
                label = "Saída do túnel (leitura 1/2)",
                latitude = arrivalLat,
                longitude = alarm.longitude,
                accuracyMeters = accuracy,
                resetValidator = false,
                delayAfterMs = STEP_DELAY_MS,
                speedMps = TUNNEL_APPROACH_SPEED_MPS,
                bearingDegrees = 180.0,
            ),
            SimulatedStep(
                label = "Saída do túnel (leitura 2/2)",
                latitude = arrivalLatSecond,
                longitude = alarm.longitude,
                accuracyMeters = accuracy,
                resetValidator = false,
                delayAfterMs = 0L,
                speedMps = TUNNEL_APPROACH_SPEED_MPS,
                bearingDegrees = 180.0,
            ),
        )
    }

    fun isValidCoordinate(lat: Double, lng: Double): Boolean =
        lat.isFinite() && lng.isFinite() && lat in -90.0..90.0 && lng in -180.0..180.0

    fun injectCoordinate(
        context: Context,
        latitude: Double,
        longitude: Double,
        accuracyMeters: Float = DEFAULT_ACCURACY_METERS,
        resetValidator: Boolean = false,
        speedMps: Float = 0f,
        bearingDegrees: Double = 0.0,
    ) {
        if (!BuildConfig.DEBUG) return
        if (!isValidCoordinate(latitude, longitude)) return

        val intent = Intent(context, LocationMonitorService::class.java).apply {
            action = LocationMonitorService.ACTION_INJECT_MOCK_LOCATION
            putExtra(LocationMonitorService.EXTRA_LATITUDE, latitude)
            putExtra(LocationMonitorService.EXTRA_LONGITUDE, longitude)
            putExtra(LocationMonitorService.EXTRA_ACCURACY, accuracyMeters)
            putExtra(LocationMonitorService.EXTRA_RESET_VALIDATOR, resetValidator)
            if (speedMps > 0f && speedMps.isFinite()) {
                putExtra(LocationMonitorService.EXTRA_SPEED_MPS, speedMps)
            }
            if (bearingDegrees.isFinite() && speedMps > 0f) {
                putExtra(LocationMonitorService.EXTRA_BEARING_DEGREES, bearingDegrees)
            }
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun startSteppedSimulation(
        context: Context,
        alarm: LocationAlarm,
        onStepProgress: (String) -> Unit,
        onFinished: () -> Unit = {},
    ) {
        if (!BuildConfig.DEBUG) return
        val appContext = context.applicationContext
        activeSimulationJob?.cancel()
        activeSimulationJob = simulatorScope.launch {
            try {
                runSteppedSimulation(
                    context = appContext,
                    alarm = alarm,
                    onStepProgress = onStepProgress,
                )
            } finally {
                onFinished()
            }
        }
    }

    fun startTunnelSimulation(
        context: Context,
        alarm: LocationAlarm,
        onStepProgress: (String) -> Unit,
        onFinished: () -> Unit = {},
    ) {
        if (!BuildConfig.DEBUG) return
        val appContext = context.applicationContext
        activeSimulationJob?.cancel()
        activeSimulationJob = simulatorScope.launch {
            try {
                runTunnelSimulation(
                    context = appContext,
                    alarm = alarm,
                    onStepProgress = onStepProgress,
                )
            } finally {
                onFinished()
            }
        }
    }

    suspend fun runSteppedSimulation(
        context: Context,
        alarm: LocationAlarm,
        onStepProgress: (String) -> Unit,
    ) {
        runSimulationSteps(
            context = context,
            steps = buildSteppedApproach(alarm),
            onStepProgress = onStepProgress,
        )
    }

    suspend fun runTunnelSimulation(
        context: Context,
        alarm: LocationAlarm,
        onStepProgress: (String) -> Unit,
    ) {
        runSimulationSteps(
            context = context,
            steps = buildTunnelApproach(alarm),
            onStepProgress = onStepProgress,
        )
    }

    private suspend fun runSimulationSteps(
        context: Context,
        steps: List<SimulatedStep>,
        onStepProgress: (String) -> Unit,
    ) {
        if (!BuildConfig.DEBUG) return
        val appContext = context.applicationContext
        for (step in steps) {
            onStepProgress(step.label)
            injectCoordinate(
                context = appContext,
                latitude = step.latitude,
                longitude = step.longitude,
                accuracyMeters = step.accuracyMeters,
                resetValidator = step.resetValidator,
                speedMps = step.speedMps,
                bearingDegrees = step.bearingDegrees,
            )
            if (step.delayAfterMs > 0L) {
                delay(step.delayAfterMs)
            }
        }
    }

    private fun offsetNorthMeters(latitude: Double, meters: Double): Double {
        val deltaDegrees = Math.toDegrees(meters / GeoUtils.EARTH_RADIUS_METERS)
        return (latitude + deltaDegrees).coerceIn(-90.0, 90.0)
    }
}
