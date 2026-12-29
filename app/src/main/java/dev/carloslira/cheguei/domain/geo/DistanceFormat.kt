package dev.carloslira.cheguei.domain.geo

import java.util.Locale
import kotlin.math.roundToInt

fun formatDistance(meters: Float): String {
    val safeMeters = meters.coerceAtLeast(0f)
    return if (safeMeters < 1000f) {
        "${safeMeters.roundToInt()} m"
    } else {
        String.format(Locale.US, "%.1f km", safeMeters / 1000f)
    }
}
