package dev.carloslira.cheguei.domain.location

import dev.carloslira.cheguei.domain.geo.GeoUtils
import javax.inject.Inject
import kotlin.math.sqrt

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
 * Supports relative yaw delta updates, ZUPT stationary detection via linear acceleration variance,
 * monotonic uncertainty growth, and hard duration/distance expiration caps.
 */
class DeadReckoningEstimator @Inject constructor() {

    private data class AccelSample(
        val timestampNanos: Long,
        val magnitude: Double,
    )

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

    private val accelSamples = ArrayDeque<AccelSample>()
    private var isZuptStationary: Boolean = false

    fun anchor(
        lat: Double,
        lng: Double,
        accuracyMeters: Float,
        speedMps: Float,
        bearingDegrees: Double,
        elapsedRealtimeNanos: Long,
    ) {
        if (
            !GeoUtils.isValidCoordinate(lat, lng) ||
            !accuracyMeters.isFinite() ||
            !speedMps.isFinite() ||
            !bearingDegrees.isFinite()
        ) {
            reset()
            return
        }
        isAnchored = true
        currentLat = lat
        currentLng = lng
        anchorElapsedNanos = elapsedRealtimeNanos
        lastStepElapsedNanos = elapsedRealtimeNanos
        baseAccuracyMeters = accuracyMeters.coerceAtLeast(1f)
        currentAccuracyMeters = baseAccuracyMeters
        anchoredSpeedMps = speedMps.coerceAtLeast(0f)
        currentBearingDegrees = normalizeBearing(bearingDegrees)
        distanceTraveledMeters = 0.0
        isExpired = false
        accelSamples.clear()
        isZuptStationary = false
    }

    fun updateHeadingDelta(deltaDegrees: Double) {
        if (!deltaDegrees.isFinite()) return
        currentBearingDegrees = normalizeBearing(currentBearingDegrees + deltaDegrees)
    }

    fun onLinearAccelerationSample(
        x: Float,
        y: Float,
        z: Float,
        timestampNanos: Long,
    ) {
        if (!x.isFinite() || !y.isFinite() || !z.isFinite()) return

        val magnitude = sqrt((x * x + y * y + z * z).toDouble())
        accelSamples.addLast(AccelSample(timestampNanos = timestampNanos, magnitude = magnitude))

        val cutoffNanos = timestampNanos - ZUPT_WINDOW_NANOS
        while (accelSamples.isNotEmpty() && accelSamples.first().timestampNanos < cutoffNanos) {
            accelSamples.removeFirst()
        }

        if (accelSamples.size < MIN_ZUPT_SAMPLES) {
            isZuptStationary = false
            return
        }

        var sum = 0.0
        for (sample in accelSamples) {
            sum += sample.magnitude
        }
        val mean = sum / accelSamples.size

        var sqDiffSum = 0.0
        for (sample in accelSamples) {
            val diff = sample.magnitude - mean
            sqDiffSum += diff * diff
        }
        val variance = sqDiffSum / accelSamples.size
        isZuptStationary = variance < ZUPT_VARIANCE_THRESHOLD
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

        if (accelSamples.isNotEmpty() && nowElapsedNanos - accelSamples.last().timestampNanos > ZUPT_WINDOW_NANOS) {
            accelSamples.clear()
            isZuptStationary = false
        }

        val effectiveSpeedMps = if (isZuptStationary || anchoredSpeedMps == 0f) 0f else anchoredSpeedMps
        val dtSeconds = ((nowElapsedNanos - lastStepElapsedNanos).coerceAtLeast(0L)) / NANOS_PER_SECOND
        val stepMeters = effectiveSpeedMps * dtSeconds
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

        lastStepElapsedNanos = maxOf(lastStepElapsedNanos, nowElapsedNanos)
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
            isStationary = effectiveSpeedMps == 0f,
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
        accelSamples.clear()
        isZuptStationary = false
    }

    private fun normalizeBearing(degrees: Double): Double =
        ((degrees % 360.0) + 360.0) % 360.0

    companion object {
        const val MAX_DURATION_MS: Long = 120_000L
        const val MAX_DISTANCE_METERS: Double = 2_000.0
        const val DEFAULT_DRIFT_RATE_MPS: Float = 0.5f
        const val ZUPT_WINDOW_NANOS: Long = 2_500_000_000L
        const val MIN_ZUPT_SAMPLES: Int = 5
        const val ZUPT_VARIANCE_THRESHOLD: Double = 0.15
        private const val NANOS_PER_MILLIS: Long = 1_000_000L
        private const val NANOS_PER_SECOND: Double = 1_000_000_000.0
    }
}
