package dev.carloslira.cheguei.domain.location

import dev.carloslira.cheguei.domain.model.LocationAlarm
import dev.carloslira.cheguei.domain.model.TriggerMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
}
