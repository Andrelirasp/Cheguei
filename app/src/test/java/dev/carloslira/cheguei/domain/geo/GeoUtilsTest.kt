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
}
