package dev.carloslira.cheguei.ui.trigger

import dev.carloslira.cheguei.data.local.PreferencesDataStore
import dev.carloslira.cheguei.data.repository.AlarmRepository
import dev.carloslira.cheguei.domain.model.LocationAlarm
import dev.carloslira.cheguei.domain.model.MonitorState
import dev.carloslira.cheguei.domain.model.TriggerMode
import dev.carloslira.cheguei.domain.schedule.ScheduleDays
import dev.carloslira.cheguei.domain.schedule.ScheduleWindowCalculator
import dev.carloslira.cheguei.service.AlarmAudioController
import dev.carloslira.cheguei.service.LocationServiceController
import dev.carloslira.cheguei.service.MonitorStateHolder
import dev.carloslira.cheguei.service.MonitoringNotificationHelper
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class AlarmTriggerViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var alarmRepository: AlarmRepository
    private lateinit var alarmAudioController: AlarmAudioController
    private lateinit var monitoringNotificationHelper: MonitoringNotificationHelper
    private lateinit var locationServiceController: LocationServiceController
    private lateinit var monitorStateHolder: MonitorStateHolder
    private lateinit var preferencesDataStore: PreferencesDataStore
    private lateinit var alarmsFlow: MutableStateFlow<List<LocationAlarm>>

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        alarmsFlow = MutableStateFlow(emptyList())
        alarmRepository = mockk(relaxed = true)
        alarmAudioController = mockk(relaxed = true)
        monitoringNotificationHelper = mockk(relaxed = true)
        locationServiceController = mockk(relaxed = true)
        monitorStateHolder = MonitorStateHolder()
        preferencesDataStore = mockk(relaxed = true)

        every { alarmRepository.observeAlarms() } returns alarmsFlow
        coEvery { alarmRepository.setEnabled(any(), any()) } returns Unit
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(
        clock: () -> ZonedDateTime = { ZonedDateTime.now() },
    ) = AlarmTriggerViewModel(
        alarmRepository = alarmRepository,
        alarmAudioController = alarmAudioController,
        monitoringNotificationHelper = monitoringNotificationHelper,
        locationServiceController = locationServiceController,
        monitorStateHolder = monitorStateHolder,
        preferencesDataStore = preferencesDataStore,
        scheduleWindowCalculator = ScheduleWindowCalculator(),
        clock = clock,
    )

    private fun sampleAlarm(id: Long, label: String, isEnabled: Boolean) = LocationAlarm(
        id = id,
        label = label,
        address = "Av. Paulista, 1000",
        latitude = -23.5614,
        longitude = -46.6559,
        radiusMeters = 500,
        isEnabled = isEnabled,
        createdAt = 1_000L + id,
    )

    @Test
    fun `dismissAlarm stops audio, cancels notification, disables alarm, stops service when no other alarms active, and resets state`() = runTest {
        alarmsFlow.value = listOf(
            sampleAlarm(id = 10L, label = "Estação Sé", isEnabled = false),
        )
        monitorStateHolder.update(
            MonitorState.Triggered(
                alarmId = 10L,
                label = "Estação Sé",
                triggerMode = TriggerMode.ENTER,
            ),
        )
        val viewModel = createViewModel()

        viewModel.dismissAlarm(10L)
        advanceUntilIdle()

        verify(exactly = 1) { alarmAudioController.stop() }
        verify(exactly = 1) { monitoringNotificationHelper.cancelArrivalNotification(10L) }
        coVerify(exactly = 1) { alarmRepository.setEnabled(10L, false) }
        verify(exactly = 1) { locationServiceController.syncMonitoring(false) }
        assertEquals(MonitorState.Idle, monitorStateHolder.state.value)
        assertTrue(viewModel.isDismissed.value)
    }

    @Test
    fun `dismissAlarm keeps monitoring service active when another alarm remains enabled`() = runTest {
        alarmsFlow.value = listOf(
            sampleAlarm(id = 10L, label = "Estação Sé", isEnabled = false),
            sampleAlarm(id = 20L, label = "Casa", isEnabled = true),
        )
        monitorStateHolder.update(
            MonitorState.Triggered(
                alarmId = 10L,
                label = "Estação Sé",
                triggerMode = TriggerMode.EXIT,
            ),
        )
        val viewModel = createViewModel()

        viewModel.dismissAlarm(10L)
        advanceUntilIdle()

        verify(exactly = 1) { alarmAudioController.stop() }
        verify(exactly = 1) { monitoringNotificationHelper.cancelArrivalNotification(10L) }
        coVerify(exactly = 1) { alarmRepository.setEnabled(10L, false) }
        verify(exactly = 1) { locationServiceController.syncMonitoring(true) }
        assertEquals(MonitorState.Idle, monitorStateHolder.state.value)
        assertTrue(viewModel.isDismissed.value)
    }

    @Test
    fun `observeAlarm auto-dismisses when triggered alarm is externally disabled`() = runTest {
        alarmsFlow.value = listOf(
            sampleAlarm(id = 10L, label = "Estação Sé", isEnabled = true),
        )
        monitorStateHolder.update(
            MonitorState.Triggered(
                alarmId = 10L,
                label = "Estação Sé",
                triggerMode = TriggerMode.ENTER,
            ),
        )
        val viewModel = createViewModel()

        viewModel.observeAlarm(10L)
        advanceUntilIdle()
        assertFalse(viewModel.isDismissed.value)

        alarmsFlow.value = listOf(
            sampleAlarm(id = 10L, label = "Estação Sé", isEnabled = false),
        )
        advanceUntilIdle()

        verify(exactly = 1) { alarmAudioController.stop() }
        verify(exactly = 1) { monitoringNotificationHelper.cancelArrivalNotification(10L) }
        coVerify(exactly = 0) { alarmRepository.setEnabled(any(), any()) }
        verify(exactly = 1) { locationServiceController.syncMonitoring(false) }
        assertEquals(MonitorState.Idle, monitorStateHolder.state.value)
        assertTrue(viewModel.isDismissed.value)
    }

    @Test
    fun `observeAlarm auto-dismisses when triggered alarm is deleted from repository`() = runTest {
        alarmsFlow.value = listOf(
            sampleAlarm(id = 10L, label = "Estação Sé", isEnabled = true),
            sampleAlarm(id = 20L, label = "Casa", isEnabled = true),
        )
        monitorStateHolder.update(
            MonitorState.Triggered(
                alarmId = 10L,
                label = "Estação Sé",
                triggerMode = TriggerMode.ENTER,
            ),
        )
        val viewModel = createViewModel()

        viewModel.observeAlarm(10L)
        advanceUntilIdle()
        assertFalse(viewModel.isDismissed.value)

        alarmsFlow.value = listOf(
            sampleAlarm(id = 20L, label = "Casa", isEnabled = true),
        )
        advanceUntilIdle()

        verify(exactly = 1) { alarmAudioController.stop() }
        verify(exactly = 1) { monitoringNotificationHelper.cancelArrivalNotification(10L) }
        coVerify(exactly = 0) { alarmRepository.setEnabled(any(), any()) }
        verify(exactly = 1) { locationServiceController.syncMonitoring(true) }
        assertEquals(MonitorState.Idle, monitorStateHolder.state.value)
        assertTrue(viewModel.isDismissed.value)
    }

    @Test
    fun `observeAlarm does not double-stop when dismissAlarm is already in progress`() = runTest {
        alarmsFlow.value = listOf(
            sampleAlarm(id = 10L, label = "Estação Sé", isEnabled = true),
        )
        val viewModel = createViewModel()

        viewModel.observeAlarm(10L)
        viewModel.dismissAlarm(10L)
        alarmsFlow.value = listOf(
            sampleAlarm(id = 10L, label = "Estação Sé", isEnabled = false),
        )
        advanceUntilIdle()

        verify(exactly = 1) { alarmAudioController.stop() }
        verify(exactly = 1) { monitoringNotificationHelper.cancelArrivalNotification(10L) }
        coVerify(exactly = 1) { alarmRepository.setEnabled(10L, false) }
        assertTrue(viewModel.isDismissed.value)
    }

    @Test
    fun `dismissAlarm records suppression for active scheduled alarm`() = runTest {
        val zone = ZoneId.of("America/Sao_Paulo")
        val now = ZonedDateTime.of(2026, 12, 28, 7, 30, 0, 0, zone)
        val expectedWindowStart = ZonedDateTime.of(2026, 12, 28, 7, 0, 0, 0, zone).toInstant().toEpochMilli()
        val scheduledAlarm = sampleAlarm(id = 10L, label = "Estação Sé", isEnabled = true).copy(
            scheduleEnabled = true,
            scheduleDaysMask = ScheduleDays.WEEKDAYS_MASK,
            scheduleStartMinutes = 7 * 60,
            scheduleEndMinutes = 9 * 60,
        )
        coEvery { alarmRepository.getById(10L) } returns scheduledAlarm
        val viewModel = createViewModel(clock = { now })

        viewModel.dismissAlarm(10L)
        advanceUntilIdle()

        coVerify(exactly = 1) { alarmRepository.setEnabled(10L, false) }
        coVerify(exactly = 1) { preferencesDataStore.setScheduleSuppressedWindowStart(10L, expectedWindowStart) }
    }

    @Test
    fun `dismissAlarm does not record suppression for non-scheduled alarm`() = runTest {
        val nonScheduledAlarm = sampleAlarm(id = 10L, label = "Estação Sé", isEnabled = true)
        coEvery { alarmRepository.getById(10L) } returns nonScheduledAlarm
        val viewModel = createViewModel()

        viewModel.dismissAlarm(10L)
        advanceUntilIdle()

        coVerify(exactly = 1) { alarmRepository.setEnabled(10L, false) }
        coVerify(exactly = 0) { preferencesDataStore.setScheduleSuppressedWindowStart(any(), any()) }
    }
}
