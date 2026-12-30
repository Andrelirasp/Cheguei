package dev.carloslira.cheguei.ui.debug

import dev.carloslira.cheguei.domain.geo.GeoUtils
import dev.carloslira.cheguei.domain.model.LocationAlarm
import dev.carloslira.cheguei.domain.model.TriggerMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MockRouteSimulatorTest {

    private val baseAlarm = LocationAlarm(
        id = 1L,
        label = "Estação Sé",
        address = "Praça da Sé, São Paulo",
        latitude = -23.5505,
        longitude = -46.6333,
        radiusMeters = 500,
        triggerMode = TriggerMode.ENTER,
        isEnabled = true,
    )

    @Test
    fun `buildSteppedApproach for ENTER produces 4 steps approaching inside radius with 2-hit preservation`() {
        val steps = MockRouteSimulator.buildSteppedApproach(baseAlarm)

        assertEquals(4, steps.size)

        val d0 = GeoUtils.distanceMeters(baseAlarm.latitude, baseAlarm.longitude, steps[0].latitude, steps[0].longitude)
        val d1 = GeoUtils.distanceMeters(baseAlarm.latitude, baseAlarm.longitude, steps[1].latitude, steps[1].longitude)
        val d2 = GeoUtils.distanceMeters(baseAlarm.latitude, baseAlarm.longitude, steps[2].latitude, steps[2].longitude)
        val d3 = GeoUtils.distanceMeters(baseAlarm.latitude, baseAlarm.longitude, steps[3].latitude, steps[3].longitude)

        assertTrue("Expected step 0 ~2000m, got $d0", d0 in 1950f..2050f)
        assertTrue("Expected step 1 ~800m, got $d1", d1 in 750f..850f)
        assertTrue("Expected step 2 inside radius, got $d2", d2 <= baseAlarm.radiusMeters)
        assertTrue("Expected step 3 inside radius, got $d3", d3 <= baseAlarm.radiusMeters)

        assertTrue(steps[0].resetValidator)
        assertTrue(steps[1].resetValidator)
        assertTrue(steps[2].resetValidator)
        assertFalse(steps[3].resetValidator)
    }

    @Test
    fun `buildSteppedApproach for EXIT produces 4 steps exiting outside radius with 2-hit preservation`() {
        val exitAlarm = baseAlarm.copy(triggerMode = TriggerMode.EXIT)
        val steps = MockRouteSimulator.buildSteppedApproach(exitAlarm)

        assertEquals(4, steps.size)

        val d0 = GeoUtils.distanceMeters(exitAlarm.latitude, exitAlarm.longitude, steps[0].latitude, steps[0].longitude)
        val d1 = GeoUtils.distanceMeters(exitAlarm.latitude, exitAlarm.longitude, steps[1].latitude, steps[1].longitude)
        val d2 = GeoUtils.distanceMeters(exitAlarm.latitude, exitAlarm.longitude, steps[2].latitude, steps[2].longitude)
        val d3 = GeoUtils.distanceMeters(exitAlarm.latitude, exitAlarm.longitude, steps[3].latitude, steps[3].longitude)

        assertTrue("Expected step 0 inside radius, got $d0", d0 <= exitAlarm.radiusMeters)
        assertTrue("Expected step 1 near edge (~400m), got $d1", d1 in 350f..450f)
        assertTrue("Expected step 2 outside radius, got $d2", d2 > exitAlarm.radiusMeters)
        assertTrue("Expected step 3 outside radius, got $d3", d3 > exitAlarm.radiusMeters)

        assertTrue(steps[0].resetValidator)
        assertTrue(steps[1].resetValidator)
        assertTrue(steps[2].resetValidator)
        assertFalse(steps[3].resetValidator)
    }

    @Test
    fun `isValidCoordinate validates finite bounds and rejects NaN, Infinity, and out-of-range values`() {
        assertTrue(MockRouteSimulator.isValidCoordinate(0.0, 0.0))
        assertTrue(MockRouteSimulator.isValidCoordinate(-23.5505, -46.6333))
        assertTrue(MockRouteSimulator.isValidCoordinate(90.0, 180.0))
        assertTrue(MockRouteSimulator.isValidCoordinate(-90.0, -180.0))

        assertFalse(MockRouteSimulator.isValidCoordinate(Double.NaN, 0.0))
        assertFalse(MockRouteSimulator.isValidCoordinate(0.0, Double.NaN))
        assertFalse(MockRouteSimulator.isValidCoordinate(Double.POSITIVE_INFINITY, 0.0))
        assertFalse(MockRouteSimulator.isValidCoordinate(0.0, Double.NEGATIVE_INFINITY))
        assertFalse(MockRouteSimulator.isValidCoordinate(90.1, 0.0))
        assertFalse(MockRouteSimulator.isValidCoordinate(-90.1, 0.0))
        assertFalse(MockRouteSimulator.isValidCoordinate(0.0, 180.1))
        assertFalse(MockRouteSimulator.isValidCoordinate(0.0, -180.1))
    }

    @Test
    fun `buildTunnelApproach includes moving velocity and a 14s GPS blackout before arrival`() {
        val steps = MockRouteSimulator.buildTunnelApproach(baseAlarm)

        assertEquals(4, steps.size)
        val d0 = GeoUtils.distanceMeters(baseAlarm.latitude, baseAlarm.longitude, steps[0].latitude, steps[0].longitude)
        val d1 = GeoUtils.distanceMeters(baseAlarm.latitude, baseAlarm.longitude, steps[1].latitude, steps[1].longitude)
        val d2 = GeoUtils.distanceMeters(baseAlarm.latitude, baseAlarm.longitude, steps[2].latitude, steps[2].longitude)
        val d3 = GeoUtils.distanceMeters(baseAlarm.latitude, baseAlarm.longitude, steps[3].latitude, steps[3].longitude)

        assertTrue("Expected step 0 ~1500m, got $d0", d0 in 1450f..1550f)
        assertTrue("Expected step 1 ~1200m, got $d1", d1 in 1150f..1250f)
        assertTrue("Expected step 2 inside radius, got $d2", d2 <= baseAlarm.radiusMeters)
        assertTrue("Expected step 3 inside radius, got $d3", d3 <= baseAlarm.radiusMeters)

        assertTrue(steps[1].delayAfterMs >= 14_000L)
        assertTrue(steps[1].speedMps > 0f)
        assertEquals(180.0, steps[1].bearingDegrees, 1e-6)
        assertTrue(steps[0].resetValidator)
        assertFalse(steps[1].resetValidator)
        assertFalse(steps[2].resetValidator)
        assertFalse(steps[3].resetValidator)
    }
}
