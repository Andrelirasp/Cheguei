package dev.carloslira.cheguei.domain.geo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class GeoUtilsTest {

    @Test
    fun `distanceMeters returns zero for identical coordinates`() {
        val distance = GeoUtils.distanceMeters(-23.5505, -46.6333, -23.5505, -46.6333)
        assertEquals(0f, distance, 0.001f)
    }

    @Test
    fun `distanceMeters computes accurate Haversine distance in Sao Paulo`() {
        // Praça da Sé (-23.5505, -46.6333) to Av. Paulista / Consolação (-23.5614, -46.6559)
        val distance = GeoUtils.distanceMeters(-23.5505, -46.6333, -23.5614, -46.6559)
        assertTrue(
            "Expected ~2600m within 50m tolerance, got $distance",
            abs(distance - 2600f) <= 50f,
        )
    }

    @Test
    fun `createCircleCoordinates returns closed 65-point ring accurate in geographic meters`() {
        val centerLat = -23.5505
        val centerLng = -46.6333
        val radiusMeters = 500

        val coordinates = GeoUtils.createCircleCoordinates(centerLat, centerLng, radiusMeters, vertices = 64)

        assertEquals(65, coordinates.size)
        assertEquals(coordinates.first(), coordinates.last())

        coordinates.forEach { (lng, lat) ->
            val dist = GeoUtils.distanceMeters(centerLat, centerLng, lat, lng)
            assertTrue(
                "Vertex ($lat, $lng) distance $dist should be within 1.0m of $radiusMeters",
                abs(dist - radiusMeters) <= 1.0f,
            )
        }
    }

    @Test
    fun `createCircleCoordinates is accurate at Equator and high latitudes`() {
        val testPoints = listOf(
            0.0 to 0.0,
            60.1699 to 24.9384, // Helsinki
        )

        testPoints.forEach { (centerLat, centerLng) ->
            val coordinates = GeoUtils.createCircleCoordinates(centerLat, centerLng, 1500)
            assertEquals(65, coordinates.size)
            assertEquals(coordinates.first(), coordinates.last())
            coordinates.forEach { (lng, lat) ->
                val dist = GeoUtils.distanceMeters(centerLat, centerLng, lat, lng)
                assertTrue(
                    "Distance $dist at ($centerLat, $centerLng) should be within 1.0m of 1500m",
                    abs(dist - 1500f) <= 1.0f,
                )
            }
        }
    }

    @Test
    fun `isValidCoordinate accepts valid bounds and rejects NaN or out-of-range values`() {
        assertTrue(GeoUtils.isValidCoordinate(-23.5505, -46.6333))
        assertFalse(GeoUtils.isValidCoordinate(Double.NaN, -46.6333))
        assertFalse(GeoUtils.isValidCoordinate(91.0, 0.0))
        assertFalse(GeoUtils.isValidCoordinate(0.0, 181.0))
    }

    @Test
    fun `bearingDegrees returns cardinal azimuths accurately`() {
        val lat = -23.5505
        val lng = -46.6333

        val north = GeoUtils.bearingDegrees(lat, lng, lat + 0.01, lng)
        val east = GeoUtils.bearingDegrees(lat, lng, lat, lng + 0.01)
        val south = GeoUtils.bearingDegrees(lat, lng, lat - 0.01, lng)
        val west = GeoUtils.bearingDegrees(lat, lng, lat, lng - 0.01)

        assertEquals(0.0, north, 0.5)
        assertEquals(90.0, east, 0.5)
        assertEquals(180.0, south, 0.5)
        assertEquals(270.0, west, 0.5)
    }

    @Test
    fun `destinationPoint round-trips with distanceMeters and bearingDegrees`() {
        val startLat = -23.5505
        val startLng = -46.6333
        val targetDistance = 500.0
        val targetBearing = 135.0

        val (destLat, destLng) = GeoUtils.destinationPoint(
            lat = startLat,
            lng = startLng,
            distanceMeters = targetDistance,
            bearingDegrees = targetBearing,
        )

        val actualDistance = GeoUtils.distanceMeters(startLat, startLng, destLat, destLng)
        val actualBearing = GeoUtils.bearingDegrees(startLat, startLng, destLat, destLng)

        assertEquals(targetDistance.toFloat(), actualDistance, 1.0f)
        assertEquals(targetBearing, actualBearing, 0.5)
    }

    @Test
    fun `destinationPoint returns unchanged coordinates for non-positive distance`() {
        val lat = -23.5505
        val lng = -46.6333
        assertEquals(lat to lng, GeoUtils.destinationPoint(lat, lng, 0.0, 90.0))
        assertEquals(lat to lng, GeoUtils.destinationPoint(lat, lng, -10.0, 90.0))
    }

    @Test
    fun `destinationPoint returns unchanged coordinates for non-finite or out-of-range inputs`() {
        val lat = -23.5505
        val lng = -46.6333
        assertEquals(lat to lng, GeoUtils.destinationPoint(lat, lng, Double.NaN, 90.0))
        assertEquals(lat to lng, GeoUtils.destinationPoint(lat, lng, Double.POSITIVE_INFINITY, 90.0))
        assertEquals(lat to lng, GeoUtils.destinationPoint(lat, lng, 100.0, Double.NaN))
        assertEquals(lat to lng, GeoUtils.destinationPoint(lat, lng, 100.0, Double.POSITIVE_INFINITY))
        val nanCoords = GeoUtils.destinationPoint(Double.NaN, lng, 100.0, 90.0)
        assertTrue(nanCoords.first.isNaN())
        assertEquals(lng, nanCoords.second, 0.0)
        assertEquals(91.0 to lng, GeoUtils.destinationPoint(91.0, lng, 100.0, 90.0))
    }
}
