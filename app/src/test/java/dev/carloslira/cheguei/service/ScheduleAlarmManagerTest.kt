package dev.carloslira.cheguei.service

import dev.carloslira.cheguei.domain.model.LocationAlarm
import dev.carloslira.cheguei.domain.schedule.ScheduleDays
import dev.carloslira.cheguei.domain.schedule.ScheduleTransitionType
import dev.carloslira.cheguei.domain.schedule.ScheduleWindowCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ScheduleAlarmManagerTest {
    private val calculator = ScheduleWindowCalculator()
    private val spZone = ZoneId.of("America/Sao_Paulo")
    private val fixedNow = ZonedDateTime.of(2026, 12, 28, 6, 30, 0, 0, spZone) // Monday 06:30

    private val scheduledAlarm = LocationAlarm(
        id = 42L,
        label = "Trabalho",
        address = "Av. Paulista",
        latitude = -23.56,
        longitude = -46.65,
        radiusMeters = 500,
        isEnabled = false,
        scheduleEnabled = true,
        scheduleDaysMask = ScheduleDays.WEEKDAYS_MASK,
        scheduleStartMinutes = 7 * 60,
        scheduleEndMinutes = 9 * 60,
    )

    @Test
    fun `scheduleForAlarm uses setExactAndAllowWhileIdle when exact alarm permission is granted`() {
        var exactCalledWith: Triple<Long, Long, ScheduleTransitionType>? = null
        var inexactCalled = false
        var canceledId: Long? = null

        val manager = ScheduleAlarmManager(
            calculator = calculator,
            nowProvider = { fixedNow },
            canScheduleExactAlarms = { true },
            scheduleExact = { id, millis, type -> exactCalledWith = Triple(id, millis, type) },
            scheduleInexact = { _, _, _ -> inexactCalled = true },
            cancelAlarm = { canceledId = it },
        )

        manager.scheduleForAlarm(scheduledAlarm)

        val expectedMillis = ZonedDateTime.of(2026, 12, 28, 7, 0, 0, 0, spZone)
            .toInstant()
            .toEpochMilli()
        assertEquals(Triple(42L, expectedMillis, ScheduleTransitionType.START), exactCalledWith)
        assertFalse(inexactCalled)
        assertEquals(null, canceledId)
    }

    @Test
    fun `scheduleForAlarm falls back to setAndAllowWhileIdle when exact alarm permission is denied`() {
        var exactCalled = false
        var inexactCalledWith: Triple<Long, Long, ScheduleTransitionType>? = null

        val manager = ScheduleAlarmManager(
            calculator = calculator,
            nowProvider = { fixedNow },
            canScheduleExactAlarms = { false },
            scheduleExact = { _, _, _ -> exactCalled = true },
            scheduleInexact = { id, millis, type -> inexactCalledWith = Triple(id, millis, type) },
            cancelAlarm = {},
        )

        manager.scheduleForAlarm(scheduledAlarm)

        val expectedMillis = ZonedDateTime.of(2026, 12, 28, 7, 0, 0, 0, spZone)
            .toInstant()
            .toEpochMilli()
        assertFalse(exactCalled)
        assertEquals(Triple(42L, expectedMillis, ScheduleTransitionType.START), inexactCalledWith)
    }

    @Test
    fun `scheduleForAlarm with scheduleEnabled false and cancelForAlarm cancel pending alarm`() {
        val canceledIds = mutableListOf<Long>()
        var scheduledCount = 0

        val manager = ScheduleAlarmManager(
            calculator = calculator,
            nowProvider = { fixedNow },
            canScheduleExactAlarms = { true },
            scheduleExact = { _, _, _ -> scheduledCount++ },
            scheduleInexact = { _, _, _ -> scheduledCount++ },
            cancelAlarm = { canceledIds.add(it) },
        )

        manager.scheduleForAlarm(scheduledAlarm.copy(scheduleEnabled = false))
        manager.cancelForAlarm(99L)

        assertEquals(0, scheduledCount)
        assertEquals(listOf(42L, 99L), canceledIds)
    }

    @Test
    fun `tryStartMonitoringFromSchedule returns false safely on SecurityException or IllegalStateException`() {
        val securityController = LocationServiceController(
            hasLocationPermission = { true },
            startForegroundMonitoringService = { throw SecurityException("background FGS blocked") },
            stopMonitoringService = {},
        )
        assertFalse(securityController.tryStartMonitoringFromSchedule())

        val illegalStateController = LocationServiceController(
            hasLocationPermission = { true },
            startForegroundMonitoringService = { throw IllegalStateException("ForegroundServiceStartNotAllowedException") },
            stopMonitoringService = {},
        )
        assertFalse(illegalStateController.tryStartMonitoringFromSchedule())

        val noPermController = LocationServiceController(
            hasLocationPermission = { false },
            startForegroundMonitoringService = { throw AssertionError("Should not start without permission") },
            stopMonitoringService = {},
        )
        assertFalse(noPermController.tryStartMonitoringFromSchedule())

        val okController = LocationServiceController(
            hasLocationPermission = { true },
            startForegroundMonitoringService = {},
            stopMonitoringService = {},
        )
        assertTrue(okController.tryStartMonitoringFromSchedule())
    }
}
