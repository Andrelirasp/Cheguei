package dev.carloslira.cheguei.domain.schedule

import org.junit.Assert.assertEquals
import org.junit.Test

class ScheduleSummaryFormatterTest {

    @Test
    fun `formatMinutes pads hours and minutes and clamps bounds`() {
        assertEquals("00:00", formatMinutes(0))
        assertEquals("07:05", formatMinutes(7 * 60 + 5))
        assertEquals("23:59", formatMinutes(1439))
        assertEquals("00:00", formatMinutes(-10))
        assertEquals("23:59", formatMinutes(2000))
    }

    @Test
    fun `formatScheduleSummary formats presets and custom day combinations`() {
        assertEquals(
            "Seg–Sex · 07:00–09:00",
            formatScheduleSummary(ScheduleDays.WEEKDAYS_MASK, 7 * 60, 9 * 60),
        )
        assertEquals(
            "Sáb–Dom · 22:00–02:00",
            formatScheduleSummary(ScheduleDays.WEEKENDS_MASK, 22 * 60, 2 * 60),
        )
        assertEquals(
            "Todos os dias · 06:30–08:15",
            formatScheduleSummary(ScheduleDays.ALL_DAYS_MASK, 6 * 60 + 30, 8 * 60 + 15),
        )
        assertEquals(
            "Seg, Qua, Sex · 18:00–19:30",
            formatScheduleSummary(
                ScheduleDays.MONDAY or ScheduleDays.WEDNESDAY or ScheduleDays.FRIDAY,
                18 * 60,
                19 * 60 + 30,
            ),
        )
    }
}
