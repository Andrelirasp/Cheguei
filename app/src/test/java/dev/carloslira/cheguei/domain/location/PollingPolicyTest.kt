package dev.carloslira.cheguei.domain.location

import com.google.android.gms.location.Priority
import dev.carloslira.cheguei.domain.geo.GeoUtils
import dev.carloslira.cheguei.domain.model.LocationAlarm
import dev.carloslira.cheguei.domain.model.TriggerMode
import org.junit.Assert.assertEquals
import org.junit.Test

class PollingPolicyTest {

    private val policy = PollingPolicy()

    @Test
    fun `polling tiers expose expected priorities and intervals`() {
        assertEquals(Priority.PRIORITY_BALANCED_POWER_ACCURACY, PollingTier.FAR.priority)
        assertEquals(45_000L, PollingTier.FAR.intervalMillis)
        assertEquals(30_000L, PollingTier.FAR.minUpdateIntervalMillis)

        assertEquals(Priority.PRIORITY_HIGH_ACCURACY, PollingTier.MEDIUM.priority)
        assertEquals(12_000L, PollingTier.MEDIUM.intervalMillis)
        assertEquals(10_000L, PollingTier.MEDIUM.minUpdateIntervalMillis)

        assertEquals(Priority.PRIORITY_HIGH_ACCURACY, PollingTier.NEAR.priority)
        assertEquals(2_500L, PollingTier.NEAR.intervalMillis)
        assertEquals(2_000L, PollingTier.NEAR.minUpdateIntervalMillis)
    }

    @Test
    fun `selectTier without currentTier maps distance thresholds accurately`() {
        assertEquals(PollingTier.FAR, policy.selectTier(5_001f))
        assertEquals(PollingTier.MEDIUM, policy.selectTier(5_000f))
        assertEquals(PollingTier.MEDIUM, policy.selectTier(1_000f))
        assertEquals(PollingTier.NEAR, policy.selectTier(999.9f))
        assertEquals(PollingTier.NEAR, policy.selectTier(0f))
    }

    @Test
    fun `selectTier applies 200m upward hysteresis from NEAR to MEDIUM`() {
        assertEquals(PollingTier.NEAR, policy.selectTier(1_000f, PollingTier.NEAR))
        assertEquals(PollingTier.NEAR, policy.selectTier(1_200f, PollingTier.NEAR))
        assertEquals(PollingTier.MEDIUM, policy.selectTier(1_200.1f, PollingTier.NEAR))
        assertEquals(PollingTier.FAR, policy.selectTier(5_200.1f, PollingTier.NEAR))
    }

    @Test
    fun `selectTier applies 200m upward hysteresis from MEDIUM to FAR`() {
        assertEquals(PollingTier.MEDIUM, policy.selectTier(5_000f, PollingTier.MEDIUM))
        assertEquals(PollingTier.MEDIUM, policy.selectTier(5_200f, PollingTier.MEDIUM))
        assertEquals(PollingTier.FAR, policy.selectTier(5_200.1f, PollingTier.MEDIUM))
    }

    @Test
    fun `selectTier transitions downward immediately without hysteresis`() {
        assertEquals(PollingTier.MEDIUM, policy.selectTier(5_000f, PollingTier.FAR))
        assertEquals(PollingTier.NEAR, policy.selectTier(999f, PollingTier.MEDIUM))
        assertEquals(PollingTier.NEAR, policy.selectTier(500f, PollingTier.FAR))
    }

    @Test
    fun `distanceToEdgeMeters computes ENTER edge distance and clamps at zero inside`() {
        val alarm = LocationAlarm(
            id = 1L,
            label = "Trabalho",
            address = "Av. Paulista",
            latitude = -23.5614,
            longitude = -46.6559,
            radiusMeters = 500,
            triggerMode = TriggerMode.ENTER,
        )

        val outsideLat = -23.5704 // ~1 km south
        val centerDist = GeoUtils.distanceMeters(outsideLat, alarm.longitude, alarm.latitude, alarm.longitude)
        val edgeDist = policy.distanceToEdgeMeters(outsideLat, alarm.longitude, alarm)
        assertEquals((centerDist - 500f).coerceAtLeast(0f), edgeDist, 0.01f)

        val insideEdgeDist = policy.distanceToEdgeMeters(alarm.latitude, alarm.longitude, alarm)
        assertEquals(0f, insideEdgeDist, 0.01f)
    }

    @Test
    fun `distanceToEdgeMeters computes EXIT edge distance and clamps at zero outside`() {
        val alarm = LocationAlarm(
            id = 2L,
            label = "Casa",
            address = "Rua A",
            latitude = -23.5614,
            longitude = -46.6559,
            radiusMeters = 500,
            triggerMode = TriggerMode.EXIT,
        )

        val insideEdgeDist = policy.distanceToEdgeMeters(alarm.latitude, alarm.longitude, alarm)
        assertEquals(500f, insideEdgeDist, 0.01f)

        val outsideLat = -23.5704 // ~1 km south, outside 500m radius
        val outsideEdgeDist = policy.distanceToEdgeMeters(outsideLat, alarm.longitude, alarm)
        assertEquals(0f, outsideEdgeDist, 0.01f)
    }
}
