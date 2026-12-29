package dev.carloslira.cheguei.ui.home

import app.cash.turbine.test
import dev.carloslira.cheguei.data.repository.AlarmRepository
import dev.carloslira.cheguei.domain.model.LocationAlarm
import dev.carloslira.cheguei.domain.model.MonitorState
import dev.carloslira.cheguei.service.MonitorStateHolder
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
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
    private lateinit var monitorStateHolder: MonitorStateHolder

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        alarmsFlow = MutableStateFlow(emptyList())
        alarmRepository = mockk(relaxed = true)
        every { alarmRepository.observeAlarms() } returns alarmsFlow
        coEvery { alarmRepository.setEnabled(any(), any()) } returns Unit
        monitorStateHolder = MonitorStateHolder()
    }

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

        val viewModel = HomeViewModel(alarmRepository, monitorStateHolder)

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
        val viewModel = HomeViewModel(alarmRepository, monitorStateHolder)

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
        val viewModel = HomeViewModel(alarmRepository, monitorStateHolder)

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
    fun `onToggleAlarm delegates to repository setEnabled without disabling other alarms`() = runTest {
        val viewModel = HomeViewModel(alarmRepository, monitorStateHolder)

        viewModel.onToggleAlarm(id = 42L, enabled = true)
        advanceUntilIdle()

        coVerify(exactly = 1) { alarmRepository.setEnabled(42L, true) }
    }

    @Test
    fun `onCreateAlarmClick and onEditAlarmClick update editorTarget and dismiss clears it`() = runTest {
        val viewModel = HomeViewModel(alarmRepository, monitorStateHolder)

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
}
