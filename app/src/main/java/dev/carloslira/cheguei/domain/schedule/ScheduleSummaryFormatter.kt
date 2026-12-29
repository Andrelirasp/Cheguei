package dev.carloslira.cheguei.domain.schedule

import java.time.DayOfWeek
import java.util.Locale

private val DAY_LABELS = listOf(
    DayOfWeek.MONDAY to "Seg",
    DayOfWeek.TUESDAY to "Ter",
    DayOfWeek.WEDNESDAY to "Qua",
    DayOfWeek.THURSDAY to "Qui",
    DayOfWeek.FRIDAY to "Sex",
    DayOfWeek.SATURDAY to "Sáb",
    DayOfWeek.SUNDAY to "Dom",
)

fun formatMinutes(minutes: Int): String {
    val clamped = minutes.coerceIn(0, 1439)
    return String.format(Locale.US, "%02d:%02d", clamped / 60, clamped % 60)
}

fun formatScheduleSummary(
    daysMask: Int,
    startMinutes: Int,
    endMinutes: Int,
): String {
    val normalizedMask = daysMask and ScheduleDays.ALL_DAYS_MASK
    val daysPart = when (normalizedMask) {
        ScheduleDays.WEEKDAYS_MASK -> "Seg–Sex"
        ScheduleDays.WEEKENDS_MASK -> "Sáb–Dom"
        ScheduleDays.ALL_DAYS_MASK -> "Todos os dias"
        else -> DAY_LABELS
            .filter { (day, _) -> ScheduleDays.isSelected(normalizedMask, day) }
            .joinToString(", ") { (_, label) -> label }
    }
    val timePart = "${formatMinutes(startMinutes)}–${formatMinutes(endMinutes)}"
    return if (daysPart.isEmpty()) timePart else "$daysPart · $timePart"
}
