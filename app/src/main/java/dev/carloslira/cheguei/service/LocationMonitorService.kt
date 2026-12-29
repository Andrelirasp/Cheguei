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

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var fusedLocationClient: FusedLocationProviderClient

    private var activeAlarms: List<LocationAlarm> = emptyList()
    private val triggeredAlarmIds = mutableSetOf<Long>()
    private var currentPollingTier: PollingTier? = null
    private var lastValidFixElapsedMs: Long = 0L
    private var lastLocation: Location? = null
    private var observationJob: Job? = null
    private var weakSignalJob: Job? = null
    private var isStopping: Boolean = false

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
            time = System.currentTimeMillis()
            elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
        }
        handleLocation(mockLocation)
    }

    override fun onDestroy() {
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
                updateMonitoringFromCurrentLocation(enabledAlarms)
            }
        }
    }

    private fun startWeakSignalTickerIfNeeded() {
        if (weakSignalJob != null) return
        weakSignalJob = serviceScope.launch {
            while (isActive) {
                delay(WEAK_SIGNAL_CHECK_INTERVAL_MS)
                if (isStopping || activeAlarms.isEmpty()) continue
                if (monitorStateHolder.state.value is MonitorState.Triggered) continue
                val elapsedSinceFix = SystemClock.elapsedRealtime() - lastValidFixElapsedMs
                if (elapsedSinceFix > WEAK_SIGNAL_THRESHOLD_MS) {
                    when (val current = monitorStateHolder.state.value) {
                        is MonitorState.Monitoring -> {
                            if (!current.isWeakSignal) {
                                monitorStateHolder.update(current.copy(isWeakSignal = true))
                                notificationHelper.updateMonitoringNotification(
                                    label = current.nearestAlarmLabel,
                                    remainingMeters = current.remainingMeters,
                                    isWeakSignal = true,
                                )
                            }
                        }
                        else -> {
                            val first = activeAlarms.first()
                            monitorStateHolder.update(
                                MonitorState.Monitoring(
                                    nearestAlarmId = first.id,
                                    nearestAlarmLabel = first.label,
                                    activeAlarmsCount = activeAlarms.size,
                                    remainingMeters = 0f,
                                    isWeakSignal = true,
                                ),
                            )
                            notificationHelper.updateMonitoringNotification(
                                label = first.label,
                                remainingMeters = null,
                                isWeakSignal = true,
                            )
                        }
                    }
                }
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

        lastValidFixElapsedMs = SystemClock.elapsedRealtime()
        lastLocation = location

        if (validationResult.triggeredAlarms.isNotEmpty()) {
            val firstTriggered = validationResult.triggeredAlarms.first()
            validationResult.triggeredAlarms.forEach { triggeredAlarmIds.add(it.id) }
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
            return
        }

        updateMonitoringFromCurrentLocation(pendingAlarms)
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
            )
            return
        }

        val nearestWithDistance = alarms
            .map { alarm ->
                alarm to pollingPolicy.distanceToEdgeMeters(
                    currentLat = location.latitude,
                    currentLng = location.longitude,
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

        val isWeakSignal = (SystemClock.elapsedRealtime() - lastValidFixElapsedMs) > WEAK_SIGNAL_THRESHOLD_MS
        monitorStateHolder.update(
            MonitorState.Monitoring(
                nearestAlarmId = nearestAlarm.id,
                nearestAlarmLabel = nearestAlarm.label,
                activeAlarmsCount = alarms.size,
                remainingMeters = remainingMeters,
                isWeakSignal = isWeakSignal,
            ),
        )
        notificationHelper.updateMonitoringNotification(
            label = nearestAlarm.label,
            remainingMeters = remainingMeters,
            isWeakSignal = isWeakSignal,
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
        const val EXTRA_RESET_VALIDATOR = "extra_reset_validator"
        const val WEAK_SIGNAL_THRESHOLD_MS = 30_000L
        private const val WEAK_SIGNAL_CHECK_INTERVAL_MS = 5_000L
    }
}
