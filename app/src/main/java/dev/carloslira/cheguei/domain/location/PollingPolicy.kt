package dev.carloslira.cheguei.domain.location

import com.google.android.gms.location.Priority
import dev.carloslira.cheguei.domain.geo.GeoUtils
import dev.carloslira.cheguei.domain.model.LocationAlarm
import dev.carloslira.cheguei.domain.model.TriggerMode
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Adaptive location polling tiers based on distance to the nearest active alarm perimeter.
 */
enum class PollingTier(
    val priority: Int,
    val intervalMillis: Long,
    val minUpdateIntervalMillis: Long,
) {
    FAR(
        priority = Priority.PRIORITY_BALANCED_POWER_ACCURACY,
        intervalMillis = 45_000L,
        minUpdateIntervalMillis = 30_000L,
    ),
    MEDIUM(
        priority = Priority.PRIORITY_HIGH_ACCURACY,
        intervalMillis = 12_000L,
        minUpdateIntervalMillis = 10_000L,
    ),
    NEAR(
        priority = Priority.PRIORITY_HIGH_ACCURACY,
        intervalMillis = 2_500L,
        minUpdateIntervalMillis = 2_000L,
    ),
}

/**
 * Selects the adaptive [PollingTier] from the remaining distance to an alarm's perimeter edge,
 * applying upward hysteresis so boundary oscillations do not repeatedly reconfigure location requests.
 */
@Singleton
class PollingPolicy @Inject constructor() {

    fun distanceToEdgeMeters(
        currentLat: Double,
        currentLng: Double,
        alarm: LocationAlarm,
    ): Float {
        val centerDistance = GeoUtils.distanceMeters(
            lat1 = currentLat,
            lng1 = currentLng,
            lat2 = alarm.latitude,
            lng2 = alarm.longitude,
        )
        return when (alarm.triggerMode) {
            TriggerMode.ENTER -> (centerDistance - alarm.radiusMeters).coerceAtLeast(0f)
            TriggerMode.EXIT -> (alarm.radiusMeters - centerDistance).coerceAtLeast(0f)
        }
    }

    fun selectTier(
        distanceToEdgeMeters: Float,
        currentTier: PollingTier? = null,
    ): PollingTier {
        if (distanceToEdgeMeters < NEAR_THRESHOLD_METERS) {
            return PollingTier.NEAR
        }
        return when (currentTier) {
            PollingTier.NEAR -> when {
                distanceToEdgeMeters <= NEAR_THRESHOLD_METERS + HYSTERESIS_METERS -> PollingTier.NEAR
                distanceToEdgeMeters <= FAR_THRESHOLD_METERS + HYSTERESIS_METERS -> PollingTier.MEDIUM
                else -> PollingTier.FAR
            }
            PollingTier.MEDIUM -> when {
                distanceToEdgeMeters <= FAR_THRESHOLD_METERS + HYSTERESIS_METERS -> PollingTier.MEDIUM
                else -> PollingTier.FAR
            }
            PollingTier.FAR, null -> when {
                distanceToEdgeMeters <= FAR_THRESHOLD_METERS -> PollingTier.MEDIUM
                else -> PollingTier.FAR
            }
        }
    }

    companion object {
        const val FAR_THRESHOLD_METERS: Float = 5_000f
        const val NEAR_THRESHOLD_METERS: Float = 1_000f
        const val HYSTERESIS_METERS: Float = 200f
    }
}
