package dev.carloslira.cheguei.service

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates foreground-safe start and stop of [LocationMonitorService] based on active alarm state
 * and runtime `ACCESS_FINE_LOCATION` permission.
 */
@Singleton
class LocationServiceController internal constructor(
    private val hasLocationPermission: () -> Boolean,
    private val startForegroundMonitoringService: () -> Unit,
    private val stopMonitoringService: () -> Unit,
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(
        hasLocationPermission = {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
        },
        startForegroundMonitoringService = {
            val intent = Intent(context, LocationMonitorService::class.java)
            ContextCompat.startForegroundService(context, intent)
        },
        stopMonitoringService = {
            val intent = Intent(context, LocationMonitorService::class.java)
            context.stopService(intent)
        },
    )

    fun hasFineLocationPermission(): Boolean = hasLocationPermission()

    fun syncMonitoring(hasActiveAlarms: Boolean) {
        if (hasActiveAlarms) {
            if (hasLocationPermission()) {
                startForegroundMonitoringService()
            }
        } else {
            stopMonitoringService()
        }
    }

    fun tryStartMonitoringFromSchedule(): Boolean {
        if (!hasLocationPermission()) {
            return false
        }
        return try {
            startForegroundMonitoringService()
            true
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalStateException) {
            false
        }
    }
}
