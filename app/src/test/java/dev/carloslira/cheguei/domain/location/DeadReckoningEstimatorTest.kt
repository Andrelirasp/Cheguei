package dev.carloslira.cheguei.domain.location

import dev.carloslira.cheguei.domain.geo.GeoUtils
import dev.carloslira.cheguei.domain.model.LocationAlarm
import dev.carloslira.cheguei.domain.model.TriggerMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeadReckoningEstimatorTest {

    @Test
    fun `tracer slice anchors estimator, steps forward, and evaluates estimated fix in TriggerValidator`() {
        val estimator = DeadReckoningEstimator()
        var nowNanos = 100_000_000_000L
        val validator = TriggerValidator { nowNanos }

        val startLat = -23.5505
        val startLng = -46.6333
        estimator.anchor(
            lat = startLat,
            lng = startLng,
            accuracyMeters = 12f,
            speedMps = 10f,
            bearingDegrees = 0.0,
            elapsedRealtimeNanos = nowNanos,
        )

        nowNanos += 2_000_000_000L
        val estimate = estimator.step(nowNanos)
        assertNotNull(estimate)
        assertTrue(estimate!!.fix.isEstimated)
        assertTrue(estimate.fix.latitude > startLat)
        assertEquals(20.0, estimate.distanceTraveledMeters, 0.1)

        val alarm = LocationAlarm(
            id = 1L,
            label = "Estação",
            address = "Centro",
            latitude = estimate.fix.latitude,
            longitude = estimate.fix.longitude,
            radiusMeters = 200,
            triggerMode = TriggerMode.ENTER,
        )

        val result = validator.evaluate(estimate.fix, listOf(alarm))
        assertTrue(result is ValidationResult.Valid)
    }

    @Test
    fun `updateHeadingDelta rotates bearing with wrap-around and ignores non-finite values`() {
        val estimator = DeadReckoningEstimator()
        var nowNanos = 100_000_000_000L
        val startLat = -23.5505
        val startLng = -46.6333

        estimator.anchor(
            lat = startLat,
            lng = startLng,
            accuracyMeters = 10f,
            speedMps = 10f,
            bearingDegrees = 350.0,
            elapsedRealtimeNanos = nowNanos,
        )

        // +20 deg wraps 350 -> 10 deg; NaN is ignored
        estimator.updateHeadingDelta(20.0)
        estimator.updateHeadingDelta(Double.NaN)
        estimator.updateHeadingDelta(Double.POSITIVE_INFINITY)

        nowNanos += 5_000_000_000L
        val estimate = estimator.step(nowNanos)!!
        val actualBearing = GeoUtils.bearingDegrees(
            startLat,
            startLng,
            estimate.fix.latitude,
            estimate.fix.longitude,
        )
        assertEquals(10.0, actualBearing, 0.5)

        // -20 deg wraps 10 -> 350 deg
        estimator.updateHeadingDelta(-20.0)
        nowNanos += 5_000_000_000L
        val estimate2 = estimator.step(nowNanos)!!
        val segmentBearing = GeoUtils.bearingDegrees(
            estimate.fix.latitude,
            estimate.fix.longitude,
            estimate2.fix.latitude,
            estimate2.fix.longitude,
        )
        assertEquals(350.0, segmentBearing, 0.5)
    }

    @Test
    fun `ZUPT clamps speed to zero when linear acceleration variance falls below threshold and resumes on motion`() {
        val estimator = DeadReckoningEstimator()
        var nowNanos = 100_000_000_000L
        estimator.anchor(
            lat = -23.5505,
            lng = -46.6333,
            accuracyMeters = 10f,
            speedMps = 15f,
            bearingDegrees = 90.0,
            elapsedRealtimeNanos = nowNanos,
        )

        // Feed 5 near-zero variance samples (stationary at station)
        for (i in 0 until 5) {
            estimator.onLinearAccelerationSample(0.05f, 0.02f, 0.01f, nowNanos + i * 200_000_000L)
        }
        nowNanos += 2_000_000_000L
        val stopped = estimator.step(nowNanos)!!
        assertTrue(stopped.isStationary)
        assertEquals(0.0, stopped.distanceTraveledMeters, 0.001)
        assertEquals(-23.5505, stopped.fix.latitude, 1e-9)
        assertEquals(-46.6333, stopped.fix.longitude, 1e-9)

        // Feed high-variance acceleration samples (train accelerating out of station)
        val accelMagnitudes = listOf(0.1f, 1.8f, 0.2f, 2.1f, 0.3f)
        accelMagnitudes.forEachIndexed { idx, mag ->
            estimator.onLinearAccelerationSample(mag, 0f, 0f, nowNanos + idx * 200_000_000L)
        }
        nowNanos += 2_000_000_000L
        val moving = estimator.step(nowNanos)!!
        assertFalse(moving.isStationary)
        assertEquals(30.0, moving.distanceTraveledMeters, 0.1)
    }

    @Test
    fun `accuracy grows monotonically across steps even during ZUPT stops`() {
        val estimator = DeadReckoningEstimator()
        var nowNanos = 100_000_000_000L
        estimator.anchor(
            lat = -23.5505,
            lng = -46.6333,
            accuracyMeters = 10f,
            speedMps = 12f,
            bearingDegrees = 0.0,
            elapsedRealtimeNanos = nowNanos,
        )

        // Stationary samples
        for (i in 0 until 5) {
            estimator.onLinearAccelerationSample(0.01f, 0.01f, 0.01f, nowNanos + i * 100_000_000L)
        }

        nowNanos += 2_000_000_000L
        val step1 = estimator.step(nowNanos)!!
        nowNanos += 2_000_000_000L
        val step2 = estimator.step(nowNanos)!!

        assertTrue(step1.fix.accuracyMeters > 10f)
        assertTrue(step2.fix.accuracyMeters > step1.fix.accuracyMeters)
    }

    @Test
    fun `step returns null when unanchored or timestamp precedes anchor`() {
        val estimator = DeadReckoningEstimator()
        assertNull(estimator.step(100_000_000_000L))

        estimator.anchor(
            lat = -23.5505,
            lng = -46.6333,
            accuracyMeters = 10f,
            speedMps = 10f,
            bearingDegrees = 0.0,
            elapsedRealtimeNanos = 100_000_000_000L,
        )
        assertNull(estimator.step(99_000_000_000L))
    }

    @Test
    fun `expires permanently after MAX_DURATION_MS until re-anchored`() {
        val estimator = DeadReckoningEstimator()
        val anchorNanos = 100_000_000_000L
        estimator.anchor(
            lat = -23.5505,
            lng = -46.6333,
            accuracyMeters = 10f,
            speedMps = 5f,
            bearingDegrees = 0.0,
            elapsedRealtimeNanos = anchorNanos,
        )

        assertNotNull(estimator.step(anchorNanos + 120_000_000_000L))
        assertNull(estimator.step(anchorNanos + 120_001_000_000L))
        // Remains expired even for an earlier valid timestamp
        assertNull(estimator.step(anchorNanos + 60_000_000_000L))

        // Re-anchoring restores operation
        estimator.anchor(
            lat = -23.5505,
            lng = -46.6333,
            accuracyMeters = 10f,
            speedMps = 5f,
            bearingDegrees = 0.0,
            elapsedRealtimeNanos = anchorNanos + 200_000_000_000L,
        )
        assertNotNull(estimator.step(anchorNanos + 202_000_000_000L))
    }

    @Test
    fun `expires permanently after MAX_DISTANCE_METERS`() {
        val estimator = DeadReckoningEstimator()
        val anchorNanos = 100_000_000_000L
        estimator.anchor(
            lat = -23.5505,
            lng = -46.6333,
            accuracyMeters = 10f,
            speedMps = 25f,
            bearingDegrees = 0.0,
            elapsedRealtimeNanos = anchorNanos,
        )

        // 80s * 25 m/s = 2000m -> still valid
        val atCap = estimator.step(anchorNanos + 80_000_000_000L)
        assertNotNull(atCap)
        assertEquals(2_000.0, atCap!!.distanceTraveledMeters, 0.1)

        // Next 1s pushes to 2025m > 2000m -> expired
        assertNull(estimator.step(anchorNanos + 81_000_000_000L))
    }

    @Test
    fun `anchor rejects non-finite or out-of-range inputs and resets estimator`() {
        val estimator = DeadReckoningEstimator()
        val t0 = 100_000_000_000L

        val invalidAnchors = listOf(
            { estimator.anchor(Double.NaN, -46.6333, 10f, 10f, 0.0, t0) },
            { estimator.anchor(-23.5505, Double.POSITIVE_INFINITY, 10f, 10f, 0.0, t0) },
            { estimator.anchor(91.0, -46.6333, 10f, 10f, 0.0, t0) },
            { estimator.anchor(-23.5505, -46.6333, Float.NaN, 10f, 0.0, t0) },
            { estimator.anchor(-23.5505, -46.6333, 10f, Float.NaN, 0.0, t0) },
            { estimator.anchor(-23.5505, -46.6333, 10f, 10f, Double.POSITIVE_INFINITY, t0) },
        )

        invalidAnchors.forEach { callInvalidAnchor ->
            // Start from a valid anchor each time to verify invalid anchor resets state
            estimator.anchor(-23.5505, -46.6333, 10f, 10f, 0.0, t0)
            callInvalidAnchor()
            assertNull(estimator.step(t0 + 1_000_000_000L))
        }
    }

    @Test
    fun `step with non-monotonic timestamp does not move clock backward or double-count distance`() {
        val estimator = DeadReckoningEstimator()
        val t0 = 100_000_000_000L
        estimator.anchor(
            lat = -23.5505,
            lng = -46.6333,
            accuracyMeters = 10f,
            speedMps = 10f,
            bearingDegrees = 0.0,
            elapsedRealtimeNanos = t0,
        )

        val step1 = estimator.step(t0 + 4_000_000_000L)!!
        assertEquals(40.0, step1.distanceTraveledMeters, 0.1)

        // Out-of-order step earlier than t0 + 4s (but >= t0) must not advance or rewind clock
        val outOfOrder = estimator.step(t0 + 2_000_000_000L)!!
        assertEquals(40.0, outOfOrder.distanceTraveledMeters, 0.1)
        assertEquals(step1.fix.latitude, outOfOrder.fix.latitude, 1e-9)
        assertEquals(step1.fix.longitude, outOfOrder.fix.longitude, 1e-9)

        // Next forward step at t0 + 6s should integrate only 2s (total 60m), not 4s (80m)
        val step3 = estimator.step(t0 + 6_000_000_000L)!!
        assertEquals(60.0, step3.distanceTraveledMeters, 0.1)
    }
}
