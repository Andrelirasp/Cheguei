package dev.carloslira.cheguei.domain.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ScheduleWindowCalculatorTest {
    private val calculator = ScheduleWindowCalculator()
    private val spZone = ZoneId.of("America/Sao_Paulo")
    private val nyZone = ZoneId.of("America/New_York")

    @Test
    fun `isInsideWindow handles same-day window boundaries`() {
        val monday = ZonedDateTime.of(2026, 12, 28, 7, 0, 0, 0, spZone) // Monday 07:00
        assertTrue(calculator.isInsideWindow(ScheduleDays.WEEKDAYS_MASK, 7 * 60, 9 * 60, monday))

        val inside = ZonedDateTime.of(2026, 12, 28, 8, 59, 59, 0, spZone)
        assertTrue(calculator.isInsideWindow(ScheduleDays.WEEKDAYS_MASK, 7 * 60, 9 * 60, inside))

        val atEnd = ZonedDateTime.of(2026, 12, 28, 9, 0, 0, 0, spZone)
        assertFalse(calculator.isInsideWindow(ScheduleDays.WEEKDAYS_MASK, 7 * 60, 9 * 60, atEnd))

        val beforeStart = ZonedDateTime.of(2026, 12, 28, 6, 59, 0, 0, spZone)
        assertFalse(calculator.isInsideWindow(ScheduleDays.WEEKDAYS_MASK, 7 * 60, 9 * 60, beforeStart))

        val saturday = ZonedDateTime.of(2026, 12, 26, 8, 0, 0, 0, spZone) // Saturday
        assertFalse(calculator.isInsideWindow(ScheduleDays.WEEKDAYS_MASK, 7 * 60, 9 * 60, saturday))
    }

    @Test
    fun `isInsideWindow handles overnight window before and after midnight`() {
        val start = 22 * 60 // 22:00
        val end = 2 * 60 // 02:00
        val fridayMask = ScheduleDays.FRIDAY

        val fridayLate = ZonedDateTime.of(2026, 12, 25, 23, 30, 0, 0, spZone) // Friday 23:30
        assertTrue(calculator.isInsideWindow(fridayMask, start, end, fridayLate))

        val saturdayEarly = ZonedDateTime.of(2026, 12, 26, 1, 15, 0, 0, spZone) // Saturday 01:15
        assertTrue(calculator.isInsideWindow(fridayMask, start, end, saturdayEarly))

        val saturdayAtEnd = ZonedDateTime.of(2026, 12, 26, 2, 0, 0, 0, spZone)
        assertFalse(calculator.isInsideWindow(fridayMask, start, end, saturdayAtEnd))

        val saturdayLate = ZonedDateTime.of(2026, 12, 26, 23, 0, 0, 0, spZone)
        assertFalse(calculator.isInsideWindow(fridayMask, start, end, saturdayLate))
    }

    @Test
    fun `isInsideWindow and nextTransition return false or null for invalid inputs`() {
        val now = ZonedDateTime.of(2026, 12, 28, 8, 0, 0, 0, spZone)

        assertFalse(calculator.isInsideWindow(0, 7 * 60, 9 * 60, now))
        assertFalse(calculator.isInsideWindow(ScheduleDays.WEEKDAYS_MASK, 7 * 60, 7 * 60, now))
        assertFalse(calculator.isInsideWindow(ScheduleDays.WEEKDAYS_MASK, -1, 9 * 60, now))
        assertFalse(calculator.isInsideWindow(ScheduleDays.WEEKDAYS_MASK, 7 * 60, 1440, now))

        assertNull(calculator.nextTransition(0, 7 * 60, 9 * 60, now))
        assertNull(calculator.nextTransition(ScheduleDays.WEEKDAYS_MASK, 7 * 60, 7 * 60, now))
        assertNull(calculator.nextTransition(ScheduleDays.WEEKDAYS_MASK, -1, 9 * 60, now))
        assertNull(calculator.nextTransition(ScheduleDays.WEEKDAYS_MASK, 7 * 60, 1440, now))
    }

    @Test
    fun `nextTransition returns END when inside same-day or overnight window`() {
        val insideSameDay = ZonedDateTime.of(2026, 12, 28, 7, 30, 0, 0, spZone)
        val sameDayEnd = calculator.nextTransition(ScheduleDays.WEEKDAYS_MASK, 7 * 60, 9 * 60, insideSameDay)
        assertEquals(ScheduleTransitionType.END, sameDayEnd?.type)
        assertEquals(
            ZonedDateTime.of(2026, 12, 28, 9, 0, 0, 0, spZone).toInstant().toEpochMilli(),
            sameDayEnd?.triggerAtMillis,
        )

        val insideOvernightBeforeMidnight = ZonedDateTime.of(2026, 12, 25, 22, 30, 0, 0, spZone)
        val overnightEnd1 = calculator.nextTransition(ScheduleDays.FRIDAY, 22 * 60, 2 * 60, insideOvernightBeforeMidnight)
        assertEquals(ScheduleTransitionType.END, overnightEnd1?.type)
        assertEquals(
            ZonedDateTime.of(2026, 12, 26, 2, 0, 0, 0, spZone).toInstant().toEpochMilli(),
            overnightEnd1?.triggerAtMillis,
        )

        val insideOvernightAfterMidnight = ZonedDateTime.of(2026, 12, 26, 0, 45, 0, 0, spZone)
        val overnightEnd2 = calculator.nextTransition(ScheduleDays.FRIDAY, 22 * 60, 2 * 60, insideOvernightAfterMidnight)
        assertEquals(ScheduleTransitionType.END, overnightEnd2?.type)
        assertEquals(
            ZonedDateTime.of(2026, 12, 26, 2, 0, 0, 0, spZone).toInstant().toEpochMilli(),
            overnightEnd2?.triggerAtMillis,
        )
    }

    @Test
    fun `nextTransition skips unselected weekend days to next Monday`() {
        val fridayAfterWindow = ZonedDateTime.of(2026, 12, 25, 10, 0, 0, 0, spZone) // Friday 10:00
        val nextStart = calculator.nextTransition(ScheduleDays.WEEKDAYS_MASK, 7 * 60, 9 * 60, fridayAfterWindow)

        assertEquals(ScheduleTransitionType.START, nextStart?.type)
        assertEquals(
            ZonedDateTime.of(2026, 12, 28, 7, 0, 0, 0, spZone).toInstant().toEpochMilli(),
            nextStart?.triggerAtMillis,
        )
    }

    @Test
    fun `nextTransition handles DST spring-forward and fall-back accurately`() {
        // Spring forward in America/New_York: 2026-03-08 02:00 jumps to 03:00
        val beforeSpringForward = ZonedDateTime.of(2026, 3, 8, 1, 0, 0, 0, nyZone) // Sunday 01:00
        val springEnd = calculator.nextTransition(ScheduleDays.SUNDAY, 0, 4 * 60, beforeSpringForward)
        assertEquals(ScheduleTransitionType.END, springEnd?.type)
        assertEquals(
            ZonedDateTime.of(2026, 3, 8, 4, 0, 0, 0, nyZone).toInstant().toEpochMilli(),
            springEnd?.triggerAtMillis,
        )

        // Fall back in America/New_York: 2026-11-01 02:00 repeats 01:00
        val beforeFallBack = ZonedDateTime.of(2026, 11, 1, 0, 30, 0, 0, nyZone) // Sunday 00:30
        val fallEnd = calculator.nextTransition(ScheduleDays.SUNDAY, 0, 3 * 60, beforeFallBack)
        assertEquals(ScheduleTransitionType.END, fallEnd?.type)
        assertEquals(
            ZonedDateTime.of(2026, 11, 1, 3, 0, 0, 0, nyZone).toInstant().toEpochMilli(),
            fallEnd?.triggerAtMillis,
        )
    }

    @Test
    fun `activeWindowStartMillis returns start epoch for same-day and overnight windows and null outside or invalid`() {
        val sameDay = ZonedDateTime.of(2026, 12, 28, 8, 15, 0, 0, spZone) // Monday 08:15
        assertEquals(
            ZonedDateTime.of(2026, 12, 28, 7, 0, 0, 0, spZone).toInstant().toEpochMilli(),
            calculator.activeWindowStartMillis(ScheduleDays.WEEKDAYS_MASK, 7 * 60, 9 * 60, sameDay),
        )

        val overnightBeforeMidnight = ZonedDateTime.of(2026, 12, 25, 23, 30, 0, 0, spZone) // Friday 23:30
        assertEquals(
            ZonedDateTime.of(2026, 12, 25, 22, 0, 0, 0, spZone).toInstant().toEpochMilli(),
            calculator.activeWindowStartMillis(ScheduleDays.FRIDAY, 22 * 60, 2 * 60, overnightBeforeMidnight),
        )

        val overnightAfterMidnight = ZonedDateTime.of(2026, 12, 26, 1, 15, 0, 0, spZone) // Saturday 01:15
        assertEquals(
            ZonedDateTime.of(2026, 12, 25, 22, 0, 0, 0, spZone).toInstant().toEpochMilli(),
            calculator.activeWindowStartMillis(ScheduleDays.FRIDAY, 22 * 60, 2 * 60, overnightAfterMidnight),
        )

        val outside = ZonedDateTime.of(2026, 12, 28, 10, 0, 0, 0, spZone)
        assertNull(calculator.activeWindowStartMillis(ScheduleDays.WEEKDAYS_MASK, 7 * 60, 9 * 60, outside))
        assertNull(calculator.activeWindowStartMillis(0, 7 * 60, 9 * 60, sameDay))
        assertNull(calculator.activeWindowStartMillis(ScheduleDays.WEEKDAYS_MASK, 7 * 60, 7 * 60, sameDay))
    }
}
