package dev.carloslira.cheguei.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import dagger.hilt.android.AndroidEntryPoint
import dev.carloslira.cheguei.BuildConfig
import dev.carloslira.cheguei.R
import dev.carloslira.cheguei.data.repository.AlarmRepository
import dev.carloslira.cheguei.domain.geo.GeoUtils
import dev.carloslira.cheguei.domain.location.DeadReckoningEstimator
import dev.carloslira.cheguei.domain.location.LocationFix
import dev.carloslira.cheguei.domain.location.PollingPolicy
import dev.carloslira.cheguei.domain.location.PollingTier
import dev.carloslira.cheguei.domain.location.TriggerValidator
import dev.carloslira.cheguei.domain.location.ValidationResult
import dev.carloslira.cheguei.domain.model.LocationAlarm
import dev.carloslira.cheguei.domain.model.MonitorState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Foreground location monitoring service (`foregroundServiceType="location"`, `START_STICKY`)
 * powered by [FusedLocationProviderClient], [PollingPolicy], and [TriggerValidator].
 */
@AndroidEntryPoint
class LocationMonitorService : Service() {

    @Inject
    lateinit var alarmRepository: AlarmRepository

    @Inject
    lateinit var monitorStateHolder: MonitorStateHolder

    @Inject
    lateinit var pollingPolicy: PollingPolicy

    @Inject
    lateinit var triggerValidator: TriggerValidator

    @Inject
    lateinit var notificationHelper: MonitoringNotificationHelper

    @Inject
    lateinit var alarmAudioController: AlarmAudioController

    @Inject
    lateinit var deadReckoningEstimator: DeadReckoningEstimator

    @Inject
    lateinit var inertialSensorTracker: InertialSensorTracker

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var fusedLocationClient: FusedLocationProviderClient

    private var activeAlarms: List<LocationAlarm> = emptyList()
    private val triggeredAlarmIds = mutableSetOf<Long>()
    private var currentPollingTier: PollingTier? = null
    private var lastValidFixElapsedMs: Long = 0L
    private var lastLocation: Location? = null
    private var previousLocation: Location? = null
    private var observationJob: Job? = null
    private var weakSignalJob: Job? = null
    private var isStopping: Boolean = false
    private var isDeadReckoningActive: Boolean = false
    private var drExhaustedForCurrentGap: Boolean = false
    private var drWakeLock: PowerManager.WakeLock? = null

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            if (isStopping) return
            val location = result.lastLocation ?: return
            handleLocation(location)
        }
    }

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_MONITORING) {
            isStopping = true
            stopDeadReckoning()
            deadReckoningEstimator.reset()
            stopLocationUpdates()
            alarmAudioController.stop()
            triggeredAlarmIds.clear()
            serviceScope.launch {
                alarmRepository.disableAll()
                triggerValidator.reset()
                monitorStateHolder.reset()
                stopForegroundAndSelf()
            }
            return START_NOT_STICKY
        }

        if (!hasFineLocationPermission()) {
            isStopping = true
            triggerValidator.reset()
            monitorStateHolder.reset()
            serviceScope.launch {
                alarmRepository.disableAll()
                stopSelf()
            }
            return START_NOT_STICKY
        }

        isStopping = false
        if (lastValidFixElapsedMs == 0L) {
            lastValidFixElapsedMs = SystemClock.elapsedRealtime()
        }

        val initialLabel = activeAlarms.firstOrNull()?.label
            ?: getString(R.string.home_monitoring_badge)
        val initialNotification = notificationHelper.buildMonitoringNotification(
            label = initialLabel,
            remainingMeters = null,
            isWeakSignal = false,
        )

        val foregroundServiceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            MonitoringNotificationHelper.NOTIFICATION_ID_MONITORING,
            initialNotification,
            foregroundServiceType,
        )

        startObservingAlarmsIfNeeded()
        startWeakSignalTickerIfNeeded()

        if (BuildConfig.DEBUG && intent?.action == ACTION_INJECT_MOCK_LOCATION) {
            handleMockLocationIntent(intent)
        }

        return START_STICKY
    }

    private fun handleMockLocationIntent(intent: Intent) {
        if (!BuildConfig.DEBUG) return
        val lat = intent.getDoubleExtra(EXTRA_LATITUDE, Double.NaN)
        val lng = intent.getDoubleExtra(EXTRA_LONGITUDE, Double.NaN)
        if (!GeoUtils.isValidCoordinate(lat, lng)) return

        val accuracy = intent.getFloatExtra(EXTRA_ACCURACY, 12f).coerceAtLeast(1f)
        val resetValidator = intent.getBooleanExtra(EXTRA_RESET_VALIDATOR, false)
        if (resetValidator) {
            triggerValidator.reset()
        }

        val mockLocation = Location("mock").apply {
            latitude = lat
            longitude = lng
            this.accuracy = accuracy
            if (intent.hasExtra(EXTRA_SPEED_MPS)) {
                speed = intent.getFloatExtra(EXTRA_SPEED_MPS, 0f).coerceAtLeast(0f)
            }
            if (intent.hasExtra(EXTRA_BEARING_DEGREES)) {
                bearing = intent.getDoubleExtra(EXTRA_BEARING_DEGREES, 0.0).toFloat()
            }
            time = System.currentTimeMillis()
            elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
        }
        handleLocation(mockLocation)
    }

    override fun onDestroy() {
        stopDeadReckoning()
        deadReckoningEstimator.reset()
        stopLocationUpdates()
        alarmAudioController.stop()
        triggeredAlarmIds.clear()
        notificationHelper.resetMonitoringNotificationCache()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startObservingAlarmsIfNeeded() {
        if (observationJob != null) return
        observationJob = serviceScope.launch {
            alarmRepository.observeAlarms().collect { alarms ->
                val enabledAlarms = alarms.filter { it.isEnabled }
                val enabledIds = enabledAlarms.map { it.id }.toSet()
                triggeredAlarmIds.retainAll(enabledIds)
                if (enabledAlarms.isEmpty()) {
                    isStopping = true
                    activeAlarms = emptyList()
                    triggeredAlarmIds.clear()
                    stopDeadReckoning()
                    deadReckoningEstimator.reset()
                    stopLocationUpdates()
                    triggerValidator.reset()
                    if (monitorStateHolder.state.value !is MonitorState.Triggered) {
                        monitorStateHolder.reset()
                    }
                    stopForegroundAndSelf()
                    return@collect
                }

                isStopping = false
                activeAlarms = enabledAlarms
                if (!isDeadReckoningActive) {
                    updateMonitoringFromCurrentLocation(enabledAlarms)
                }
            }
        }
    }

    private fun startWeakSignalTickerIfNeeded() {
        if (weakSignalJob != null) return
        weakSignalJob = serviceScope.launch {
            while (isActive) {
                delay(DR_STEP_INTERVAL_MS)
                if (isStopping || activeAlarms.isEmpty()) continue
                if (monitorStateHolder.state.value is MonitorState.Triggered) continue
                val elapsedSinceFix = SystemClock.elapsedRealtime() - lastValidFixElapsedMs
                val pendingAlarms = activeAlarms.filter { !triggeredAlarmIds.contains(it.id) }
                if (pendingAlarms.isEmpty()) continue

                if (lastLocation != null && elapsedSinceFix > DR_ACTIVATION_DELAY_MS && !drExhaustedForCurrentGap) {
                    if (!isDeadReckoningActive) {
                        startDeadReckoning()
                    }
                    val estimate = deadReckoningEstimator.step(SystemClock.elapsedRealtimeNanos())
                    if (estimate == null) {
                        drExhaustedForCurrentGap = true
                        stopDeadReckoning()
                        transitionToWeakSignal(pendingAlarms)
                    } else {
                        val validationResult = triggerValidator.evaluate(estimate.fix, pendingAlarms)
                        if (validationResult is ValidationResult.Valid && validationResult.triggeredAlarms.isNotEmpty()) {
                            stopDeadReckoning()
                            deadReckoningEstimator.reset()
                            triggerAlarms(validationResult.triggeredAlarms)
                        } else {
                            updateMonitoringFromFix(
                                lat = estimate.fix.latitude,
                                lng = estimate.fix.longitude,
                                alarms = pendingAlarms,
                                isWeakSignal = false,
                                isDeadReckoning = true,
                            )
                        }
                    }
                } else if (elapsedSinceFix > WEAK_SIGNAL_THRESHOLD_MS) {
                    transitionToWeakSignal(pendingAlarms)
                }
            }
        }
    }

    private fun transitionToWeakSignal(alarms: List<LocationAlarm>) {
        when (val current = monitorStateHolder.state.value) {
            is MonitorState.Monitoring -> {
                if (!current.isWeakSignal || current.isDeadReckoning) {
                    monitorStateHolder.update(
                        current.copy(
                            isWeakSignal = true,
                            isDeadReckoning = false,
                        ),
                    )
                    notificationHelper.updateMonitoringNotification(
                        label = current.nearestAlarmLabel,
                        remainingMeters = current.remainingMeters,
                        isWeakSignal = true,
                        isDeadReckoning = false,
                    )
                }
            }
            else -> {
                val first = alarms.first()
                monitorStateHolder.update(
                    MonitorState.Monitoring(
                        nearestAlarmId = first.id,
                        nearestAlarmLabel = first.label,
                        activeAlarmsCount = alarms.size,
                        remainingMeters = 0f,
                        isWeakSignal = true,
                        isDeadReckoning = false,
                    ),
                )
                notificationHelper.updateMonitoringNotification(
                    label = first.label,
                    remainingMeters = null,
                    isWeakSignal = true,
                    isDeadReckoning = false,
                )
            }
        }
    }

    private fun handleLocation(location: Location) {
        val pendingAlarms = activeAlarms.filter { !triggeredAlarmIds.contains(it.id) }
        if (pendingAlarms.isEmpty()) return

        val fix = LocationFix(
            latitude = location.latitude,
            longitude = location.longitude,
            accuracyMeters = location.accuracy,
            hasAccuracy = location.hasAccuracy(),
            elapsedRealtimeNanos = location.elapsedRealtimeNanos,
        )

        val validationResult = triggerValidator.evaluate(fix, pendingAlarms)
        if (validationResult !is ValidationResult.Valid) {
            return
        }

        stopDeadReckoning()
        drExhaustedForCurrentGap = false
        val previous = lastLocation
        previousLocation = previous
        lastValidFixElapsedMs = SystemClock.elapsedRealtime()
        lastLocation = location

        val resolvedSpeed = resolveSpeedMps(location, previous)
        val resolvedBearing = resolveBearingDegrees(location, previous)
        deadReckoningEstimator.anchor(
            lat = location.latitude,
            lng = location.longitude,
            accuracyMeters = location.accuracy,
            speedMps = resolvedSpeed,
            bearingDegrees = resolvedBearing,
            elapsedRealtimeNanos = location.elapsedRealtimeNanos,
        )

        if (validationResult.triggeredAlarms.isNotEmpty()) {
            deadReckoningEstimator.reset()
            triggerAlarms(validationResult.triggeredAlarms)
            return
        }

        updateMonitoringFromCurrentLocation(pendingAlarms)
    }

    private fun triggerAlarms(triggeredAlarms: List<LocationAlarm>) {
        val firstTriggered = triggeredAlarms.first()
        triggeredAlarms.forEach { triggeredAlarmIds.add(it.id) }
        alarmAudioController.start(
            gradualVolume = firstTriggered.gradualVolume,
            vibrationEnabled = firstTriggered.vibrationEnabled,
            headphoneOnly = firstTriggered.headphoneOnly,
        )
        monitorStateHolder.update(
            MonitorState.Triggered(
                alarmId = firstTriggered.id,
                label = firstTriggered.label,
                triggerMode = firstTriggered.triggerMode,
            ),
        )
        notificationHelper.showArrivalAlarmNotification(
            alarmId = firstTriggered.id,
            label = firstTriggered.label,
            triggerMode = firstTriggered.triggerMode,
        )
    }

    private fun updateMonitoringFromCurrentLocation(alarms: List<LocationAlarm>) {
        if (monitorStateHolder.state.value is MonitorState.Triggered) {
            return
        }
        val location = lastLocation
        if (location == null) {
            val first = alarms.first()
            applyPollingTier(PollingTier.MEDIUM)
            notificationHelper.updateMonitoringNotification(
                label = first.label,
                remainingMeters = null,
                isWeakSignal = false,
                isDeadReckoning = false,
            )
            return
        }

        val isWeakSignal = (SystemClock.elapsedRealtime() - lastValidFixElapsedMs) > WEAK_SIGNAL_THRESHOLD_MS
        updateMonitoringFromFix(
            lat = location.latitude,
            lng = location.longitude,
            alarms = alarms,
            isWeakSignal = isWeakSignal,
            isDeadReckoning = false,
        )
    }

    private fun updateMonitoringFromFix(
        lat: Double,
        lng: Double,
        alarms: List<LocationAlarm>,
        isWeakSignal: Boolean,
        isDeadReckoning: Boolean,
    ) {
        if (monitorStateHolder.state.value is MonitorState.Triggered) {
            return
        }

        val nearestWithDistance = alarms
            .map { alarm ->
                alarm to pollingPolicy.distanceToEdgeMeters(
                    currentLat = lat,
                    currentLng = lng,
                    alarm = alarm,
                )
            }
            .minByOrNull { it.second } ?: return

        val (nearestAlarm, remainingMeters) = nearestWithDistance
        val nextTier = pollingPolicy.selectTier(
            distanceToEdgeMeters = remainingMeters,
            currentTier = currentPollingTier,
        )
        applyPollingTier(nextTier)

        monitorStateHolder.update(
            MonitorState.Monitoring(
                nearestAlarmId = nearestAlarm.id,
                nearestAlarmLabel = nearestAlarm.label,
                activeAlarmsCount = alarms.size,
                remainingMeters = remainingMeters,
                isWeakSignal = isWeakSignal,
                isDeadReckoning = isDeadReckoning,
            ),
        )
        notificationHelper.updateMonitoringNotification(
            label = nearestAlarm.label,
            remainingMeters = remainingMeters,
            isWeakSignal = isWeakSignal,
            isDeadReckoning = isDeadReckoning,
        )
    }

    private fun startDeadReckoning() {
        isDeadReckoningActive = true
        acquireDrWakeLock()
        inertialSensorTracker.start(
            onLinearAcceleration = { x, y, z, timestampNanos ->
                deadReckoningEstimator.onLinearAccelerationSample(x, y, z, timestampNanos)
            },
            onHeadingDelta = { deltaDegrees ->
                deadReckoningEstimator.updateHeadingDelta(deltaDegrees)
            },
        )
    }

    private fun stopDeadReckoning() {
        if (isDeadReckoningActive) {
            inertialSensorTracker.stop()
            isDeadReckoningActive = false
        }
        releaseDrWakeLockIfHeld()
    }

    @SuppressLint("WakelockTimeout")
    private fun acquireDrWakeLock() {
        try {
            val wakeLock = drWakeLock ?: (getSystemService(POWER_SERVICE) as? PowerManager)
                ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, DR_WAKE_LOCK_TAG)
                ?.apply { setReferenceCounted(false) }
                ?.also { drWakeLock = it }
                ?: return
            if (!wakeLock.isHeld) {
                wakeLock.acquire(DR_WAKE_LOCK_TIMEOUT_MS)
            }
        } catch (_: SecurityException) {
            // Best-effort wake lock: zero-permission builds must never crash if WAKE_LOCK is absent.
        }
    }

    private fun releaseDrWakeLockIfHeld() {
        try {
            val wakeLock = drWakeLock ?: return
            if (wakeLock.isHeld) {
                wakeLock.release()
            }
        } catch (_: SecurityException) {
            // Ignore if WAKE_LOCK permission is absent.
        } catch (_: RuntimeException) {
            // Ignore already-released wake lock edge cases.
        }
    }

    private fun resolveSpeedMps(current: Location, previous: Location?): Float {
        if (current.hasSpeed() && current.speed.isFinite() && current.speed >= 0f) {
            return current.speed
        }
        if (previous == null) return 0f
        val dtSeconds = (current.elapsedRealtimeNanos - previous.elapsedRealtimeNanos) / NANOS_PER_SECOND
        if (dtSeconds <= 0.0) return 0f
        val distanceMeters = GeoUtils.distanceMeters(
            lat1 = previous.latitude,
            lng1 = previous.longitude,
            lat2 = current.latitude,
            lng2 = current.longitude,
        )
        return (distanceMeters / dtSeconds).toFloat().coerceAtLeast(0f)
    }

    private fun resolveBearingDegrees(current: Location, previous: Location?): Double {
        if (current.hasBearing() && current.bearing.isFinite()) {
            return current.bearing.toDouble()
        }
        if (previous == null) return 0.0
        val distanceMeters = GeoUtils.distanceMeters(
            lat1 = previous.latitude,
            lng1 = previous.longitude,
            lat2 = current.latitude,
            lng2 = current.longitude,
        )
        if (distanceMeters < 1.0) return 0.0
        return GeoUtils.bearingDegrees(
            lat1 = previous.latitude,
            lng1 = previous.longitude,
            lat2 = current.latitude,
            lng2 = current.longitude,
        )
    }

    @SuppressLint("MissingPermission")
    private fun applyPollingTier(tier: PollingTier) {
        if (tier == currentPollingTier) return
        if (!hasFineLocationPermission()) return

        currentPollingTier = tier
        val request = LocationRequest.Builder(tier.priority, tier.intervalMillis)
            .setMinUpdateIntervalMillis(tier.minUpdateIntervalMillis)
            .build()

        fusedLocationClient.removeLocationUpdates(locationCallback)
        fusedLocationClient.requestLocationUpdates(
            request,
            locationCallback,
            Looper.getMainLooper(),
        )
    }

    private fun stopLocationUpdates() {
        currentPollingTier = null
        if (::fusedLocationClient.isInitialized) {
            fusedLocationClient.removeLocationUpdates(locationCallback)
        }
    }

    private fun stopForegroundAndSelf() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        notificationHelper.resetMonitoringNotificationCache()
        stopSelf()
    }

    private fun hasFineLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
    }

    companion object {
        const val ACTION_STOP_MONITORING = "dev.carloslira.cheguei.action.STOP_MONITORING"
        const val ACTION_INJECT_MOCK_LOCATION = "dev.carloslira.cheguei.action.INJECT_MOCK_LOCATION"
        const val EXTRA_LATITUDE = "extra_latitude"
        const val EXTRA_LONGITUDE = "extra_longitude"
        const val EXTRA_ACCURACY = "extra_accuracy"
        const val EXTRA_SPEED_MPS = "extra_speed_mps"
        const val EXTRA_BEARING_DEGREES = "extra_bearing_degrees"
        const val EXTRA_RESET_VALIDATOR = "extra_reset_validator"
        const val DR_ACTIVATION_DELAY_MS = 10_000L
        const val DR_STEP_INTERVAL_MS = 2_500L
        const val DR_WAKE_LOCK_TIMEOUT_MS = 130_000L
        const val WEAK_SIGNAL_THRESHOLD_MS = 30_000L
        private const val DR_WAKE_LOCK_TAG = "Cheguei:DeadReckoningWakeLock"
        private const val NANOS_PER_SECOND = 1_000_000_000.0
    }
}
