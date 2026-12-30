package dev.carloslira.cheguei.domain.location

import android.os.SystemClock
import dev.carloslira.cheguei.domain.geo.GeoUtils
import dev.carloslira.cheguei.domain.model.LocationAlarm
import dev.carloslira.cheguei.domain.model.TriggerMode
import javax.inject.Inject

/**
 * Lightweight location fix representation decoupled from Android [android.location.Location]
 * for deterministic JVM unit testing.
 */
data class LocationFix(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val hasAccuracy: Boolean,
    val elapsedRealtimeNanos: Long,
    val isEstimated: Boolean = false,
)

/**
 * Result of evaluating a [LocationFix] against active alarms in [TriggerValidator].
 */
sealed interface ValidationResult {
    data object Rejected : ValidationResult
    data class Valid(val triggeredAlarms: List<LocationAlarm>) : ValidationResult
}

/**
 * Validates incoming location fixes for monotonic freshness, accuracy, and plausible speed,
 * requiring [REQUIRED_CONSECUTIVE_HITS] consecutive valid hits per alarm before confirming a trigger.
 */
class TriggerValidator internal constructor(
    private val nowElapsedNanos: () -> Long,
) {
    @Inject
    constructor() : this(nowElapsedNanos = { SystemClock.elapsedRealtimeNanos() })

    private var lastAcceptedGpsFix: LocationFix? = null
    private var sawEstimatedFixSinceLastGps: Boolean = false
    private val consecutiveHits = mutableMapOf<Long, Int>()

    fun evaluate(
        fix: LocationFix,
        activeAlarms: List<LocationAlarm>,
    ): ValidationResult {
        val ageNanos = nowElapsedNanos() - fix.elapsedRealtimeNanos
        if (ageNanos < 0L || ageNanos > MAX_FIX_AGE_NANOS) {
            return ValidationResult.Rejected
        }

        if (!GeoUtils.isValidCoordinate(fix.latitude, fix.longitude)) {
            return ValidationResult.Rejected
        }

        if (!fix.hasAccuracy || !fix.accuracyMeters.isFinite() || fix.accuracyMeters <= 0f || fix.accuracyMeters > MAX_ACCURACY_METERS) {
            return ValidationResult.Rejected
        }

        if (!fix.isEstimated) {
            lastAcceptedGpsFix?.let { previous ->
                val dtNanos = fix.elapsedRealtimeNanos - previous.elapsedRealtimeNanos
                if (dtNanos > 0L) {
                    val dtSeconds = dtNanos / NANOS_PER_SECOND
                    if (dtSeconds < POST_TUNNEL_GAP_SECONDS && !sawEstimatedFixSinceLastGps) {
                        val distanceMeters = GeoUtils.distanceMeters(
                            lat1 = previous.latitude,
                            lng1 = previous.longitude,
                            lat2 = fix.latitude,
                            lng2 = fix.longitude,
                        )
                        val speedMps = distanceMeters / dtSeconds
                        if (speedMps > MAX_SPEED_METERS_PER_SECOND) {
                            return ValidationResult.Rejected
                        }
                    }
                }
            }
            lastAcceptedGpsFix = fix
            sawEstimatedFixSinceLastGps = false
        } else {
            sawEstimatedFixSinceLastGps = true
        }

        val activeIds = activeAlarms.mapTo(HashSet(activeAlarms.size)) { it.id }
        consecutiveHits.keys.retainAll(activeIds)

        val triggeredAlarms = mutableListOf<LocationAlarm>()
        for (alarm in activeAlarms) {
            val maxAlarmAccuracy = if (fix.isEstimated) {
                alarm.radiusMeters * ESTIMATED_ACCURACY_RATIO
            } else {
                alarm.radiusMeters / 2f
            }
            if (fix.accuracyMeters > maxAlarmAccuracy) {
                continue
            }

            if (fix.isEstimated && alarm.triggerMode == TriggerMode.EXIT) {
                consecutiveHits[alarm.id] = 0
                continue
            }

            val distance = GeoUtils.distanceMeters(
                lat1 = fix.latitude,
                lng1 = fix.longitude,
                lat2 = alarm.latitude,
                lng2 = alarm.longitude,
            )

            val matchesTriggerCondition = when (alarm.triggerMode) {
                TriggerMode.ENTER -> distance <= alarm.radiusMeters
                TriggerMode.EXIT -> distance > alarm.radiusMeters
            }

            val requiredHits = if (fix.isEstimated) {
                REQUIRED_ESTIMATED_HITS
            } else {
                REQUIRED_CONSECUTIVE_HITS
            }

            if (matchesTriggerCondition) {
                val hits = (consecutiveHits[alarm.id] ?: 0) + 1
                if (hits >= requiredHits) {
                    consecutiveHits.remove(alarm.id)
                    triggeredAlarms.add(alarm)
                } else {
                    consecutiveHits[alarm.id] = hits
                }
            } else {
                consecutiveHits[alarm.id] = 0
            }
        }

        return ValidationResult.Valid(triggeredAlarms)
    }

    fun reset() {
        lastAcceptedGpsFix = null
        sawEstimatedFixSinceLastGps = false
        consecutiveHits.clear()
    }

    companion object {
        const val MAX_FIX_AGE_NANOS: Long = 15_000_000_000L
        const val MAX_ACCURACY_METERS: Float = 100f
        const val MAX_SPEED_METERS_PER_SECOND: Double = 50.0
        const val REQUIRED_CONSECUTIVE_HITS: Int = 2
        const val REQUIRED_ESTIMATED_HITS: Int = 3
        const val ESTIMATED_ACCURACY_RATIO: Float = 0.4f
        const val POST_TUNNEL_GAP_SECONDS: Double = 10.0
        private const val NANOS_PER_SECOND: Double = 1_000_000_000.0
    }
}
