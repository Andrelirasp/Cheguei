package dev.carloslira.cheguei.domain.location

import dev.carloslira.cheguei.domain.geo.GeoUtils
import javax.inject.Inject

/**
 * Output of a single dead-reckoning extrapolation step.
 */
data class DeadReckoningEstimate(
    val fix: LocationFix,
    val distanceTraveledMeters: Double,
    val isStationary: Boolean,
)

/**
 * Pure-Kotlin velocity-anchored dead-reckoning estimator for tunnel/subway GPS blackouts.
 */
class DeadReckoningEstimator @Inject constructor() {

    private var isAnchored: Boolean = false
    private var currentLat: Double = 0.0
    private var currentLng: Double = 0.0
    private var anchorElapsedNanos: Long = 0L
    private var lastStepElapsedNanos: Long = 0L
    private var baseAccuracyMeters: Float = 0f
    private var currentAccuracyMeters: Float = 0f
    private var anchoredSpeedMps: Float = 0f
    private var currentBearingDegrees: Double = 0.0
    private var distanceTraveledMeters: Double = 0.0
    private var isExpired: Boolean = false

    fun anchor(
        lat: Double,
        lng: Double,
        accuracyMeters: Float,
        speedMps: Float,
        bearingDegrees: Double,
        elapsedRealtimeNanos: Long,
    ) {
        isAnchored = true
        currentLat = lat
        currentLng = lng
        anchorElapsedNanos = elapsedRealtimeNanos
        lastStepElapsedNanos = elapsedRealtimeNanos
        baseAccuracyMeters = accuracyMeters.coerceAtLeast(1f)
        currentAccuracyMeters = baseAccuracyMeters
        anchoredSpeedMps = speedMps.coerceAtLeast(0f)
        currentBearingDegrees = ((bearingDegrees % 360.0) + 360.0) % 360.0
        distanceTraveledMeters = 0.0
        isExpired = false
    }

    fun step(nowElapsedNanos: Long): DeadReckoningEstimate? {
        if (!isAnchored || isExpired || nowElapsedNanos < anchorElapsedNanos) {
            isExpired = true
            return null
        }

        val totalElapsedMs = (nowElapsedNanos - anchorElapsedNanos) / NANOS_PER_MILLIS
        if (totalElapsedMs > MAX_DURATION_MS) {
            isExpired = true
            return null
        }

        val dtSeconds = ((nowElapsedNanos - lastStepElapsedNanos).coerceAtLeast(0L)) / NANOS_PER_SECOND
        val stepMeters = anchoredSpeedMps * dtSeconds
        if (distanceTraveledMeters + stepMeters > MAX_DISTANCE_METERS) {
            isExpired = true
            return null
        }

        if (stepMeters > 0.0) {
            val (nextLat, nextLng) = GeoUtils.destinationPoint(
                lat = currentLat,
                lng = currentLng,
                distanceMeters = stepMeters,
                bearingDegrees = currentBearingDegrees,
            )
            currentLat = nextLat
            currentLng = nextLng
            distanceTraveledMeters += stepMeters
        }

        lastStepElapsedNanos = nowElapsedNanos
        val grownAccuracy = baseAccuracyMeters + DEFAULT_DRIFT_RATE_MPS * (totalElapsedMs / 1000f)
        currentAccuracyMeters = maxOf(currentAccuracyMeters, grownAccuracy)

        val fix = LocationFix(
            latitude = currentLat,
            longitude = currentLng,
            accuracyMeters = currentAccuracyMeters,
            hasAccuracy = true,
            elapsedRealtimeNanos = nowElapsedNanos,
            isEstimated = true,
        )

        return DeadReckoningEstimate(
            fix = fix,
            distanceTraveledMeters = distanceTraveledMeters,
            isStationary = anchoredSpeedMps == 0f,
        )
    }

    fun reset() {
        isAnchored = false
        currentLat = 0.0
        currentLng = 0.0
        anchorElapsedNanos = 0L
        lastStepElapsedNanos = 0L
        baseAccuracyMeters = 0f
        currentAccuracyMeters = 0f
        anchoredSpeedMps = 0f
        currentBearingDegrees = 0.0
        distanceTraveledMeters = 0.0
        isExpired = false
    }

    companion object {
        const val MAX_DURATION_MS: Long = 120_000L
        const val MAX_DISTANCE_METERS: Double = 2_000.0
        const val DEFAULT_DRIFT_RATE_MPS: Float = 0.5f
        private const val NANOS_PER_MILLIS: Long = 1_000_000L
        private const val NANOS_PER_SECOND: Double = 1_000_000_000.0
    }
}
