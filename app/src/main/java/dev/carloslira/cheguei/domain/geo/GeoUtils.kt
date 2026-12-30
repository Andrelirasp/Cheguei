package dev.carloslira.cheguei.domain.geo

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object GeoUtils {
    const val EARTH_RADIUS_METERS: Double = 6_371_000.0
    const val DEFAULT_VERTICES: Int = 64

    fun distanceMeters(
        lat1: Double,
        lng1: Double,
        lat2: Double,
        lng2: Double,
    ): Float {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)

        val sinHalfLat = sin(dLat / 2.0)
        val sinHalfLng = sin(dLng / 2.0)
        val a = sinHalfLat * sinHalfLat +
            cos(rLat1) * cos(rLat2) * sinHalfLng * sinHalfLng
        val c = 2.0 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))

        return (EARTH_RADIUS_METERS * c).toFloat()
    }

    fun createCircleCoordinates(
        centerLat: Double,
        centerLng: Double,
        radiusMeters: Int,
        vertices: Int = DEFAULT_VERTICES,
    ): List<Pair<Double, Double>> {
        require(vertices >= 3) { "Circle polygon requires at least 3 vertices" }
        val angularDistance = radiusMeters.coerceAtLeast(0) / EARTH_RADIUS_METERS
        val latRad = Math.toRadians(centerLat)
        val lngRad = Math.toRadians(centerLng)
        val sinLat = sin(latRad)
        val cosLat = cos(latRad)
        val sinAngular = sin(angularDistance)
        val cosAngular = cos(angularDistance)

        val ring = ArrayList<Pair<Double, Double>>(vertices + 1)
        for (i in 0 until vertices) {
            val bearing = 2.0 * PI * i / vertices
            val destLat = asin(
                (sinLat * cosAngular + cosLat * sinAngular * cos(bearing)).coerceIn(-1.0, 1.0),
            )
            val destLng = lngRad + atan2(
                sin(bearing) * sinAngular * cosLat,
                cosAngular - sinLat * sin(destLat),
            )
            val normalizedLng = ((Math.toDegrees(destLng) + 540.0) % 360.0) - 180.0
            ring.add(normalizedLng to Math.toDegrees(destLat))
        }
        ring.add(ring.first())
        return ring
    }

    fun bearingDegrees(
        lat1: Double,
        lng1: Double,
        lat2: Double,
        lng2: Double,
    ): Double {
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val dLng = Math.toRadians(lng2 - lng1)

        val y = sin(dLng) * cos(rLat2)
        val x = cos(rLat1) * sin(rLat2) - sin(rLat1) * cos(rLat2) * cos(dLng)
        val rawDegrees = Math.toDegrees(atan2(y, x))
        return ((rawDegrees % 360.0) + 360.0) % 360.0
    }

    fun destinationPoint(
        lat: Double,
        lng: Double,
        distanceMeters: Double,
        bearingDegrees: Double,
    ): Pair<Double, Double> {
        if (!distanceMeters.isFinite() || distanceMeters <= 0.0 || !isValidCoordinate(lat, lng) || !bearingDegrees.isFinite()) {
            return lat to lng
        }

        val angularDistance = distanceMeters / EARTH_RADIUS_METERS
        val rLat = Math.toRadians(lat)
        val rLng = Math.toRadians(lng)
        val rBearing = Math.toRadians(bearingDegrees)

        val sinLat = sin(rLat)
        val cosLat = cos(rLat)
        val sinAngular = sin(angularDistance)
        val cosAngular = cos(angularDistance)

        val destLatRad = asin(
            (sinLat * cosAngular + cosLat * sinAngular * cos(rBearing)).coerceIn(-1.0, 1.0),
        )
        val destLngRad = rLng + atan2(
            sin(rBearing) * sinAngular * cosLat,
            cosAngular - sinLat * sin(destLatRad),
        )
        val normalizedLng = ((Math.toDegrees(destLngRad) + 540.0) % 360.0) - 180.0
        return Math.toDegrees(destLatRad) to normalizedLng
    }

    fun isValidCoordinate(latitude: Double, longitude: Double): Boolean {
        if (!latitude.isFinite() || !longitude.isFinite()) return false
        return latitude in -90.0..90.0 && longitude in -180.0..180.0
    }
}
