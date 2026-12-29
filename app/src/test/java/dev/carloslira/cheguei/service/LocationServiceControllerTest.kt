package dev.carloslira.cheguei.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationServiceControllerTest {

    @Test
    fun `syncMonitoring starts service when active alarms exist and permission is granted`() {
        var startedCount = 0
        var stoppedCount = 0
        val controller = LocationServiceController(
            hasLocationPermission = { true },
            startForegroundMonitoringService = { startedCount++ },
            stopMonitoringService = { stoppedCount++ },
        )

        controller.syncMonitoring(hasActiveAlarms = true)

        assertEquals(1, startedCount)
        assertEquals(0, stoppedCount)
        assertTrue(controller.hasFineLocationPermission())
    }

    @Test
    fun `syncMonitoring does not start service when location permission is denied`() {
        var startedCount = 0
        var stoppedCount = 0
        val controller = LocationServiceController(
            hasLocationPermission = { false },
            startForegroundMonitoringService = { startedCount++ },
            stopMonitoringService = { stoppedCount++ },
        )

        controller.syncMonitoring(hasActiveAlarms = true)

        assertEquals(0, startedCount)
        assertEquals(0, stoppedCount)
        assertFalse(controller.hasFineLocationPermission())
    }

    @Test
    fun `syncMonitoring stops service when no active alarms exist`() {
        var startedCount = 0
        var stoppedCount = 0
        val controller = LocationServiceController(
            hasLocationPermission = { true },
            startForegroundMonitoringService = { startedCount++ },
            stopMonitoringService = { stoppedCount++ },
        )

        controller.syncMonitoring(hasActiveAlarms = false)

        assertEquals(0, startedCount)
        assertEquals(1, stoppedCount)
    }
}
