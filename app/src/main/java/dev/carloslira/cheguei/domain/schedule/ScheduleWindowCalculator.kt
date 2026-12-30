package dev.carloslira.cheguei.domain.schedule

import java.time.DayOfWeek
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

object ScheduleDays {
    const val MONDAY = 1 shl 0
    const val TUESDAY = 1 shl 1
    const val WEDNESDAY = 1 shl 2
    const val THURSDAY = 1 shl 3
    const val FRIDAY = 1 shl 4
    const val SATURDAY = 1 shl 5
    const val SUNDAY = 1 shl 6

    const val WEEKDAYS_MASK = MONDAY or TUESDAY or WEDNESDAY or THURSDAY or FRIDAY
    const val WEEKENDS_MASK = SATURDAY or SUNDAY
    const val ALL_DAYS_MASK = WEEKDAYS_MASK or WEEKENDS_MASK

    fun bitFor(dayOfWeek: DayOfWeek): Int = 1 shl (dayOfWeek.value - 1)

    fun isSelected(mask: Int, dayOfWeek: DayOfWeek): Boolean = (mask and bitFor(dayOfWeek)) != 0
}

enum class ScheduleTransitionType {
    START,
    END,
}

data class ScheduleTransition(
    val type: ScheduleTransitionType,
    val triggerAtMillis: Long,
)

@Singleton
class ScheduleWindowCalculator @Inject constructor() {

    fun isInsideWindow(
        daysMask: Int,
        startMinutes: Int,
        endMinutes: Int,
        now: ZonedDateTime,
    ): Boolean {
        if (!isValidSchedule(daysMask, startMinutes, endMinutes)) return false

        val nowMinutes = now.hour * 60 + now.minute
        return if (startMinutes < endMinutes) {
            ScheduleDays.isSelected(daysMask, now.dayOfWeek) &&
                nowMinutes in startMinutes until endMinutes
        } else {
            (ScheduleDays.isSelected(daysMask, now.dayOfWeek) && nowMinutes >= startMinutes) ||
                (ScheduleDays.isSelected(daysMask, now.minusDays(1).dayOfWeek) && nowMinutes < endMinutes)
        }
    }

    fun activeWindowStartMillis(
        daysMask: Int,
        startMinutes: Int,
        endMinutes: Int,
        now: ZonedDateTime,
    ): Long? {
        if (!isInsideWindow(daysMask, startMinutes, endMinutes, now)) return null

        val nowMinutes = now.hour * 60 + now.minute
        val startDate = if (startMinutes < endMinutes || nowMinutes >= startMinutes) {
            now.toLocalDate()
        } else {
            now.toLocalDate().minusDays(1)
        }
        return startDate
            .atTime(startMinutes / 60, startMinutes % 60)
            .atZone(now.zone)
            .toInstant()
            .toEpochMilli()
    }

    fun nextTransition(
        daysMask: Int,
        startMinutes: Int,
        endMinutes: Int,
        now: ZonedDateTime,
    ): ScheduleTransition? {
        if (!isValidSchedule(daysMask, startMinutes, endMinutes)) return null

        val nowMinutes = now.hour * 60 + now.minute
        if (isInsideWindow(daysMask, startMinutes, endMinutes, now)) {
            val endDate = when {
                startMinutes < endMinutes -> now.toLocalDate()
                nowMinutes >= startMinutes -> now.toLocalDate().plusDays(1)
                else -> now.toLocalDate()
            }
            val endDateTime = endDate
                .atTime(endMinutes / 60, endMinutes % 60)
                .atZone(now.zone)
            return ScheduleTransition(
                type = ScheduleTransitionType.END,
                triggerAtMillis = endDateTime.toInstant().toEpochMilli(),
            )
        }

        for (dayOffset in 0..7) {
            val candidateDate = now.toLocalDate().plusDays(dayOffset.toLong())
            if (ScheduleDays.isSelected(daysMask, candidateDate.dayOfWeek)) {
                val candidateStart = candidateDate
                    .atTime(startMinutes / 60, startMinutes % 60)
                    .atZone(now.zone)
                if (candidateStart.isAfter(now)) {
                    return ScheduleTransition(
                        type = ScheduleTransitionType.START,
                        triggerAtMillis = candidateStart.toInstant().toEpochMilli(),
                    )
                }
            }
        }
        return null
    }

    private fun isValidSchedule(
        daysMask: Int,
        startMinutes: Int,
        endMinutes: Int,
    ): Boolean = (daysMask and ScheduleDays.ALL_DAYS_MASK) != 0 &&
        startMinutes in 0..1439 &&
        endMinutes in 0..1439 &&
        startMinutes != endMinutes
}
