package dev.carloslira.cheguei.service

import android.content.Intent
import dev.carloslira.cheguei.data.local.PreferencesDataStore
import dev.carloslira.cheguei.data.repository.AlarmRepository
import dev.carloslira.cheguei.domain.model.LocationAlarm
import dev.carloslira.cheguei.domain.model.MonitorState
import dev.carloslira.cheguei.domain.model.TriggerMode
import dev.carloslira.cheguei.domain.schedule.ScheduleDays
import dev.carloslira.cheguei.domain.schedule.ScheduleTransitionType
import dev.carloslira.cheguei.domain.schedule.ScheduleWindowCalculator
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class ScheduleReceiverTest {

    private lateinit var alarmRepository: AlarmRepository
    private lateinit var scheduleAlarmManager: ScheduleAlarmManager
    private lateinit var locationServiceController: LocationServiceController
    private lateinit var monitoringNotificationHelper: MonitoringNotificationHelper
    private lateinit var scheduleWindowCalculator: ScheduleWindowCalculator
    private lateinit var monitorStateHolder: MonitorStateHolder
    private lateinit var alarmAudioController: AlarmAudioController
    private lateinit var preferencesDataStore: PreferencesDataStore
    private lateinit var receiver: ScheduleReceiver

    @Before
    fun setup() {
        alarmRepository = mockk(relaxed = true)
        scheduleAlarmManager = mockk(relaxed = true)
        locationServiceController = mockk(relaxed = true)
        monitoringNotificationHelper = mockk(relaxed = true)
        scheduleWindowCalculator = mockk(relaxed = true)
        monitorStateHolder = MonitorStateHolder()
        alarmAudioController = mockk(relaxed = true)
        preferencesDataStore = mockk(relaxed = true)

        receiver = ScheduleReceiver().apply {
            this.alarmRepository = this@ScheduleReceiverTest.alarmRepository
            this.scheduleAlarmManager = this@ScheduleReceiverTest.scheduleAlarmManager
            this.locationServiceController = this@ScheduleReceiverTest.locationServiceController
            this.monitoringNotificationHelper = this@ScheduleReceiverTest.monitoringNotificationHelper
            this.scheduleWindowCalculator = this@ScheduleReceiverTest.scheduleWindowCalculator
            this.monitorStateHolder = this@ScheduleReceiverTest.monitorStateHolder
            this.alarmAudioController = this@ScheduleReceiverTest.alarmAudioController
            this.preferencesDataStore = this@ScheduleReceiverTest.preferencesDataStore
        }

        coEvery { alarmRepository.disarmIfArmedBySchedule(any()) } returns Unit
        every { alarmRepository.observeAlarms() } returns flowOf(emptyList())
    }

    private fun scheduledAlarm(id: Long, armedBySchedule: Boolean = true) = LocationAlarm(
        id = id,
        label = "Trabalho",
        address = "Av. Paulista, 1000",
        latitude = -23.5614,
        longitude = -46.6559,
        radiusMeters = 500,
        isEnabled = armedBySchedule,
        scheduleEnabled = true,
        scheduleDaysMask = ScheduleDays.WEEKDAYS_MASK,
        scheduleStartMinutes = 7 * 60,
        scheduleEndMinutes = 9 * 60,
        armedBySchedule = armedBySchedule,
    )

    private fun transitionEndIntent(alarmId: Long): Intent = mockk {
        every { action } returns ScheduleReceiver.ACTION_SCHEDULE_TRANSITION
        every { getLongExtra(ScheduleReceiver.EXTRA_ALARM_ID, -1L) } returns alarmId
        every { getStringExtra(ScheduleReceiver.EXTRA_TRANSITION_TYPE) } returns ScheduleTransitionType.END.name
    }

    @Test
    fun `END transition cancels arrival notification and resets MonitorStateHolder when triggered alarm matches`() = runTest {
        val alarm = scheduledAlarm(id = 42L)
        coEvery { alarmRepository.getById(42L) } returns alarm
        monitorStateHolder.update(
            MonitorState.Triggered(
                alarmId = 42L,
                label = "Trabalho",
                triggerMode = TriggerMode.ENTER,
            ),
        )

        receiver.handleIntent(transitionEndIntent(42L))

        coVerify(exactly = 1) { alarmRepository.disarmIfArmedBySchedule(42L) }
        verify(exactly = 1) { monitoringNotificationHelper.cancelArrivalNotification(42L) }
        assertEquals(MonitorState.Idle, monitorStateHolder.state.value)
    }

    @Test
    fun `END transition does not cancel arrival notification or reset MonitorStateHolder when different alarm is triggered`() = runTest {
        val alarm = scheduledAlarm(id = 42L)
        val otherTriggered = MonitorState.Triggered(
            alarmId = 99L,
            label = "Casa",
            triggerMode = TriggerMode.ENTER,
        )
        coEvery { alarmRepository.getById(42L) } returns alarm
        monitorStateHolder.update(otherTriggered)

        receiver.handleIntent(transitionEndIntent(42L))

        coVerify(exactly = 1) { alarmRepository.disarmIfArmedBySchedule(42L) }
        verify(exactly = 0) { alarmAudioController.stop() }
        verify(exactly = 0) { monitoringNotificationHelper.cancelArrivalNotification(any()) }
        assertEquals(otherTriggered, monitorStateHolder.state.value)
    }

    @Test
    fun `END transition stops AlarmAudioController even when another alarm remains enabled`() = runTest {
        val alarm = scheduledAlarm(id = 42L)
        val otherEnabledAlarm = scheduledAlarm(id = 99L, armedBySchedule = false).copy(isEnabled = true)
        coEvery { alarmRepository.getById(42L) } returns alarm
        every { alarmRepository.observeAlarms() } returns flowOf(listOf(otherEnabledAlarm))
        monitorStateHolder.update(
            MonitorState.Triggered(
                alarmId = 42L,
                label = "Trabalho",
                triggerMode = TriggerMode.ENTER,
            ),
        )

        receiver.handleIntent(transitionEndIntent(42L))

        coVerify(exactly = 1) { alarmRepository.disarmIfArmedBySchedule(42L) }
        verify(exactly = 1) { alarmAudioController.stop() }
        verify(exactly = 1) { monitoringNotificationHelper.cancelArrivalNotification(42L) }
        verify(exactly = 0) { locationServiceController.syncMonitoring(false) }
        assertEquals(MonitorState.Idle, monitorStateHolder.state.value)
    }

    @Test
    fun `rescheduleAll outside window cancels arrival notification and resets MonitorStateHolder when triggered alarm matches`() = runTest {
        val alarm = scheduledAlarm(id = 42L, armedBySchedule = true)
        coEvery { alarmRepository.getScheduledAlarms() } returns listOf(alarm)
        every {
            scheduleWindowCalculator.activeWindowStartMillis(
                daysMask = any(),
                startMinutes = any(),
                endMinutes = any(),
                now = any(),
            )
        } returns null
        monitorStateHolder.update(
            MonitorState.Triggered(
                alarmId = 42L,
                label = "Trabalho",
                triggerMode = TriggerMode.ENTER,
            ),
        )
        val intent = mockk<Intent> {
            every { action } returns Intent.ACTION_TIME_CHANGED
        }

        receiver.handleIntent(intent)

        coVerify(exactly = 1) { alarmRepository.disarmIfArmedBySchedule(42L) }
        verify(exactly = 1) { monitoringNotificationHelper.cancelArrivalNotification(42L) }
        assertEquals(MonitorState.Idle, monitorStateHolder.state.value)
    }
}
