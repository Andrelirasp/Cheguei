package dev.carloslira.cheguei.ui.home

import app.cash.turbine.test
import dev.carloslira.cheguei.data.local.PreferencesDataStore
import dev.carloslira.cheguei.data.repository.AlarmRepository
import dev.carloslira.cheguei.domain.model.LocationAlarm
import dev.carloslira.cheguei.domain.model.MonitorState
import dev.carloslira.cheguei.domain.model.TriggerMode
import dev.carloslira.cheguei.service.LocationServiceController
import dev.carloslira.cheguei.service.MonitorStateHolder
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var alarmRepository: AlarmRepository
    private lateinit var alarmsFlow: MutableStateFlow<List<LocationAlarm>>
    private lateinit var batteryDismissedFlow: MutableStateFlow<Boolean>
    private lateinit var preferencesDataStore: PreferencesDataStore
    private lateinit var locationServiceController: LocationServiceController
    private lateinit var monitorStateHolder: MonitorStateHolder

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        alarmsFlow = MutableStateFlow(emptyList())
        batteryDismissedFlow = MutableStateFlow(false)
        alarmRepository = mockk(relaxed = true)
        preferencesDataStore = mockk(relaxed = true)
        locationServiceController = mockk(relaxed = true)
        every { alarmRepository.observeAlarms() } returns alarmsFlow
        every { preferencesDataStore.batteryPromptDismissed } returns batteryDismissedFlow
        coEvery { alarmRepository.setEnabled(any(), any()) } returns Unit
        coEvery { preferencesDataStore.setBatteryPromptDismissed(any()) } coAnswers {
            batteryDismissedFlow.value = firstArg()
        }
        monitorStateHolder = MonitorStateHolder()
    }

    private fun createViewModel(
        isIgnoringBatteryOptimizations: () -> Boolean = { true },
        canUseFullScreenIntent: () -> Boolean = { true },
    ) = HomeViewModel(
        alarmRepository = alarmRepository,
        monitorStateHolder = monitorStateHolder,
        preferencesDataStore = preferencesDataStore,
        locationServiceController = locationServiceController,
        isIgnoringBatteryOptimizationsProvider = isIgnoringBatteryOptimizations,
        canUseFullScreenIntentProvider = canUseFullScreenIntent,
    )

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun sampleAlarm(
        id: Long,
        label: String,
        isEnabled: Boolean,
    ) = LocationAlarm(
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
    fun `formatDistance formats meters below 1000 and km at or above 1000 without telemetry symbols`() {
        assertEquals("450 m", formatDistance(450f))
        assertEquals("1.4 km", formatDistance(1420f))
        assertFalse(formatDistance(450f).contains("±"))
        assertFalse(formatDistance(1420f).contains("±"))
    }

    @Test
    fun `uiState passes through active-first alarms and derives fallback banner when Idle`() = runTest {
        val activeAlarm = sampleAlarm(id = 2L, label = "Trabalho", isEnabled = true)
        val inactiveAlarm = sampleAlarm(id = 1L, label = "Casa", isEnabled = false)
        alarmsFlow.value = listOf(activeAlarm, inactiveAlarm)

        val viewModel = createViewModel()

        viewModel.uiState.test {
            assertEquals(HomeUiState(), awaitItem())
            val state = awaitItem()
            assertEquals(listOf(activeAlarm, inactiveAlarm), state.alarms)
            assertEquals("Trabalho", state.activeBanner?.label)
            assertEquals(1, state.activeBanner?.activeAlarmsCount)
            assertNull(state.activeBanner?.remainingDistanceText)
            assertFalse(state.activeBanner?.isWeakSignal ?: true)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState emits null activeBanner when no alarms are enabled and monitor is Idle`() = runTest {
        alarmsFlow.value = listOf(sampleAlarm(id = 1L, label = "Casa", isEnabled = false))
        val viewModel = createViewModel()

        viewModel.uiState.test {
            assertEquals(HomeUiState(), awaitItem())
            val state = awaitItem()
            assertNull(state.activeBanner)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState propagates Monitoring distance and weak signal only when isWeakSignal is true`() = runTest {
        val alarm = sampleAlarm(id = 1L, label = "Estação Sé", isEnabled = true)
        alarmsFlow.value = listOf(alarm)
        val viewModel = createViewModel()

        viewModel.uiState.test {
            assertEquals(HomeUiState(), awaitItem())
            awaitItem() // initial Idle fallback

            monitorStateHolder.update(
                MonitorState.Monitoring(
                    nearestAlarmId = 1L,
                    nearestAlarmLabel = "Estação Sé",
                    activeAlarmsCount = 2,
                    remainingMeters = 1420f,
                    isWeakSignal = false,
                )
            )
            val monitoringNormal = awaitItem()
            assertEquals("1.4 km", monitoringNormal.activeBanner?.remainingDistanceText)
            assertEquals(2, monitoringNormal.activeBanner?.activeAlarmsCount)
            assertFalse(monitoringNormal.activeBanner?.isWeakSignal ?: true)

            monitorStateHolder.update(
                MonitorState.Monitoring(
                    nearestAlarmId = 1L,
                    nearestAlarmLabel = "Estação Sé",
                    activeAlarmsCount = 2,
                    remainingMeters = 450f,
                    isWeakSignal = true,
                )
            )
            val monitoringWeak = awaitItem()
            assertEquals("450 m", monitoringWeak.activeBanner?.remainingDistanceText)
            assertTrue(monitoringWeak.activeBanner?.isWeakSignal == true)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `onToggleAlarm delegates to repository setEnabled and syncs LocationServiceController`() = runTest {
        alarmsFlow.value = listOf(
            sampleAlarm(id = 42L, label = "Trabalho", isEnabled = true),
            sampleAlarm(id = 7L, label = "Casa", isEnabled = false),
        )
        val viewModel = createViewModel()

        viewModel.onToggleAlarm(id = 42L, enabled = true)
        advanceUntilIdle()

        coVerify(exactly = 1) { alarmRepository.setEnabled(42L, true) }
        verify(exactly = 1) { locationServiceController.syncMonitoring(true) }

        viewModel.onToggleAlarm(id = 42L, enabled = false)
        advanceUntilIdle()

        coVerify(exactly = 1) { alarmRepository.setEnabled(42L, false) }
        verify(exactly = 1) { locationServiceController.syncMonitoring(false) }
    }

    @Test
    fun `showBatteryOptimizationBanner is true only when alarms active, not ignoring battery, and not dismissed`() = runTest {
        var ignoringBattery = false
        val viewModel = createViewModel(isIgnoringBatteryOptimizations = { ignoringBattery })

        viewModel.uiState.test {
            assertEquals(HomeUiState(), awaitItem())

            alarmsFlow.value = listOf(sampleAlarm(id = 1L, label = "Casa", isEnabled = false))
            assertFalse(awaitItem().showBatteryOptimizationBanner)

            alarmsFlow.value = listOf(sampleAlarm(id = 1L, label = "Casa", isEnabled = true))
            assertTrue(awaitItem().showBatteryOptimizationBanner)

            ignoringBattery = true
            viewModel.refreshBatteryOptimizationStatus()
            assertFalse(awaitItem().showBatteryOptimizationBanner)

            ignoringBattery = false
            viewModel.refreshBatteryOptimizationStatus()
            assertTrue(awaitItem().showBatteryOptimizationBanner)

            viewModel.onDismissBatteryBanner()
            assertFalse(awaitItem().showBatteryOptimizationBanner)
            coVerify(exactly = 1) { preferencesDataStore.setBatteryPromptDismissed(true) }

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `onCreateAlarmClick and onEditAlarmClick update editorTarget and dismiss clears it`() = runTest {
        val viewModel = createViewModel()

        viewModel.uiState.test {
            assertEquals(HomeUiState(), awaitItem())

            viewModel.onCreateAlarmClick()
            assertEquals(EditorTarget.Create, awaitItem().editorTarget)

            viewModel.onDismissEditorPlaceholder()
            assertNull(awaitItem().editorTarget)

            viewModel.onEditAlarmClick(99L)
            assertEquals(EditorTarget.Edit(99L), awaitItem().editorTarget)

            viewModel.onDismissEditor()
            assertNull(awaitItem().editorTarget)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `showFullScreenIntentBanner is true when canUseFullScreenIntent returns false and clears when true`() = runTest {
        var canUseFsi = false
        val viewModel = createViewModel(canUseFullScreenIntent = { canUseFsi })

        viewModel.uiState.test {
            assertEquals(HomeUiState(), awaitItem())
            assertTrue(awaitItem().showFullScreenIntentBanner)

            canUseFsi = true
            viewModel.refreshPermissionAndBatteryStatus()
            assertFalse(awaitItem().showFullScreenIntentBanner)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `triggeredAlarm reflects MonitorState Triggered and clears on reset`() = runTest {
        val viewModel = createViewModel()
        val triggered = MonitorState.Triggered(
            alarmId = 15L,
            label = "Estação Sé",
            triggerMode = TriggerMode.ENTER,
        )

        viewModel.uiState.test {
            val initial = awaitItem()
            assertNull(initial.triggeredAlarm)

            monitorStateHolder.update(triggered)
            assertEquals(triggered, awaitItem().triggeredAlarm)

            monitorStateHolder.reset()
            assertNull(awaitItem().triggeredAlarm)

            cancelAndIgnoreRemainingEvents()
        }
    }
}
