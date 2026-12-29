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
)

object MockRouteSimulator {

    private const val DEFAULT_ACCURACY_METERS = 12f
    private const val STEP_DELAY_MS = 1_200L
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

    fun isValidCoordinate(lat: Double, lng: Double): Boolean =
        lat.isFinite() && lng.isFinite() && lat in -90.0..90.0 && lng in -180.0..180.0

    fun injectCoordinate(
        context: Context,
        latitude: Double,
        longitude: Double,
        accuracyMeters: Float = DEFAULT_ACCURACY_METERS,
        resetValidator: Boolean = false,
    ) {
        if (!BuildConfig.DEBUG) return
        if (!isValidCoordinate(latitude, longitude)) return

        val intent = Intent(context, LocationMonitorService::class.java).apply {
            action = LocationMonitorService.ACTION_INJECT_MOCK_LOCATION
            putExtra(LocationMonitorService.EXTRA_LATITUDE, latitude)
            putExtra(LocationMonitorService.EXTRA_LONGITUDE, longitude)
            putExtra(LocationMonitorService.EXTRA_ACCURACY, accuracyMeters)
            putExtra(LocationMonitorService.EXTRA_RESET_VALIDATOR, resetValidator)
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

    suspend fun runSteppedSimulation(
        context: Context,
        alarm: LocationAlarm,
        onStepProgress: (String) -> Unit,
    ) {
        if (!BuildConfig.DEBUG) return
        val appContext = context.applicationContext
        val steps = buildSteppedApproach(alarm)
        for (step in steps) {
            onStepProgress(step.label)
            injectCoordinate(
                context = appContext,
                latitude = step.latitude,
                longitude = step.longitude,
                accuracyMeters = step.accuracyMeters,
                resetValidator = step.resetValidator,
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
