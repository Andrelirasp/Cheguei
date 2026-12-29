package dev.carloslira.cheguei.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.carloslira.cheguei.domain.model.LocationAlarm
import dev.carloslira.cheguei.domain.schedule.ScheduleTransitionType
import dev.carloslira.cheguei.domain.schedule.ScheduleWindowCalculator
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ScheduleAlarmManager internal constructor(
    private val calculator: ScheduleWindowCalculator,
    private val nowProvider: () -> ZonedDateTime,
    private val canScheduleExactAlarms: () -> Boolean,
    private val scheduleExact: (Long, Long, ScheduleTransitionType) -> Unit,
    private val scheduleInexact: (Long, Long, ScheduleTransitionType) -> Unit,
    private val cancelAlarm: (Long) -> Unit,
) {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        calculator: ScheduleWindowCalculator,
    ) : this(
        calculator = calculator,
        nowProvider = { ZonedDateTime.now() },
        canScheduleExactAlarms = {
            val manager = context.getSystemService(AlarmManager::class.java)
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager?.canScheduleExactAlarms() == true
        },
        scheduleExact = { alarmId, triggerAtMillis, type ->
            val manager = context.getSystemService(AlarmManager::class.java)
            manager?.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                createPendingIntent(context, alarmId, type),
            )
        },
        scheduleInexact = { alarmId, triggerAtMillis, type ->
            val manager = context.getSystemService(AlarmManager::class.java)
            manager?.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                createPendingIntent(context, alarmId, type),
            )
        },
        cancelAlarm = { alarmId ->
            val manager = context.getSystemService(AlarmManager::class.java)
            manager?.cancel(createPendingIntent(context, alarmId, null))
        },
    )

    fun scheduleForAlarm(alarm: LocationAlarm) {
        if (alarm.id <= 0L || !alarm.scheduleEnabled) {
            cancelForAlarm(alarm.id)
            return
        }

        val transition = calculator.nextTransition(
            daysMask = alarm.scheduleDaysMask,
            startMinutes = alarm.scheduleStartMinutes,
            endMinutes = alarm.scheduleEndMinutes,
            now = nowProvider(),
        )
        if (transition == null) {
            cancelForAlarm(alarm.id)
            return
        }

        if (canScheduleExactAlarms()) {
            scheduleExact(alarm.id, transition.triggerAtMillis, transition.type)
        } else {
            scheduleInexact(alarm.id, transition.triggerAtMillis, transition.type)
        }
    }

    fun cancelForAlarm(alarmId: Long) {
        if (alarmId <= 0L) return
        cancelAlarm(alarmId)
    }

    fun rescheduleAll(alarms: List<LocationAlarm>) {
        alarms.forEach { scheduleForAlarm(it) }
    }

    companion object {
        private fun createPendingIntent(
            context: Context,
            alarmId: Long,
            transitionType: ScheduleTransitionType?,
        ): PendingIntent {
            val intent = Intent(context, ScheduleReceiver::class.java).apply {
                action = ScheduleReceiver.ACTION_SCHEDULE_TRANSITION
                data = Uri.parse("cheguei://schedule/$alarmId")
                putExtra(ScheduleReceiver.EXTRA_ALARM_ID, alarmId)
                if (transitionType != null) {
                    putExtra(ScheduleReceiver.EXTRA_TRANSITION_TYPE, transitionType.name)
                }
            }
            return PendingIntent.getBroadcast(
                context,
                alarmId.toInt(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
