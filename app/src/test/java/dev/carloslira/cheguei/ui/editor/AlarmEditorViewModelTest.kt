package dev.carloslira.cheguei.ui.editor

import dev.carloslira.cheguei.data.geo.ReverseGeocoder
import dev.carloslira.cheguei.data.local.PreferencesDataStore
import dev.carloslira.cheguei.data.repository.AlarmRepository
import dev.carloslira.cheguei.domain.model.LocationAlarm
import dev.carloslira.cheguei.domain.model.TriggerMode
import dev.carloslira.cheguei.domain.schedule.ScheduleDays
import dev.carloslira.cheguei.domain.schedule.ScheduleWindowCalculator
import dev.carloslira.cheguei.service.LocationServiceController
import dev.carloslira.cheguei.service.ScheduleAlarmManager
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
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
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class AlarmEditorViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var alarmRepository: AlarmRepository
    private lateinit var preferencesDataStore: PreferencesDataStore
    private lateinit var reverseGeocoder: ReverseGeocoder
    private lateinit var locationServiceController: LocationServiceController
    private lateinit var scheduleAlarmManager: ScheduleAlarmManager
    private lateinit var scheduleWindowCalculator: ScheduleWindowCalculator

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        alarmRepository = mockk(relaxed = true)
        preferencesDataStore = mockk(relaxed = true)
        reverseGeocoder = mockk(relaxed = true)
        locationServiceController = mockk(relaxed = true)
        scheduleAlarmManager = mockk(relaxed = true)
        scheduleWindowCalculator = ScheduleWindowCalculator()

        every { preferencesDataStore.defaultRadiusMeters } returns flowOf(500)
        every { preferencesDataStore.gradualVolumeDefault } returns flowOf(true)
        every { preferencesDataStore.vibrationDefault } returns flowOf(true)
        coEvery { reverseGeocoder.reverseGeocode(any(), any()) } returns "Av. Paulista, 1000"
        coEvery { alarmRepository.upsert(any()) } returns 1L
        coEvery { alarmRepository.deleteById(any()) } returns Unit
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(
        hasPermission: Boolean = false,
        lastKnownLocation: Pair<Double, Double>? = null,
        clock: () -> ZonedDateTime = {
            ZonedDateTime.of(2026, 12, 29, 8, 0, 0, 0, ZoneId.of("America/Sao_Paulo"))
        },
    ): AlarmEditorViewModel {
        return AlarmEditorViewModel(
            alarmRepository = alarmRepository,
            preferencesDataStore = preferencesDataStore,
            reverseGeocoder = reverseGeocoder,
            locationServiceController = locationServiceController,
            scheduleAlarmManager = scheduleAlarmManager,
            scheduleWindowCalculator = scheduleWindowCalculator,
            clock = clock,
            hasLocationPermissionProvider = { hasPermission },
            lastKnownLocationProvider = { lastKnownLocation },
        )
    }

    @Test
    fun `openFor Create loads DataStore defaults and falls back to Sao Paulo when location is unavailable`() = runTest {
        every { preferencesDataStore.defaultRadiusMeters } returns flowOf(500)
        every { preferencesDataStore.gradualVolumeDefault } returns flowOf(false)
        every { preferencesDataStore.vibrationDefault } returns flowOf(true)

        val viewModel = createViewModel(hasPermission = false, lastKnownLocation = null)
        viewModel.openFor(EditorTarget.Create)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNull(state.alarmId)
        assertEquals(500, state.radiusMeters)
        assertFalse(state.gradualVolume)
        assertTrue(state.vibrationEnabled)
        assertEquals(AlarmEditorUiState.DEFAULT_LATITUDE, state.latitude, 0.0001)
        assertEquals(AlarmEditorUiState.DEFAULT_LONGITUDE, state.longitude, 0.0001)
        assertFalse(state.hasLocationPermission)
        assertEquals("Av. Paulista, 1000", state.address)
    }

    @Test
    fun `openFor Create uses lastKnownLocation when permission is granted`() = runTest {
        val viewModel = createViewModel(
            hasPermission = true,
            lastKnownLocation = -22.9068 to -43.1729,
        )
        viewModel.openFor(EditorTarget.Create)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(-22.9068, state.latitude, 0.0001)
        assertEquals(-43.1729, state.longitude, 0.0001)
        assertTrue(state.hasLocationPermission)
        coVerify(exactly = 1) { reverseGeocoder.reverseGeocode(-22.9068, -43.1729) }
    }

    @Test
    fun `openFor Edit loads existing LocationAlarm and populates all fields`() = runTest {
        val existing = LocationAlarm(
            id = 7L,
            label = "Trabalho",
            address = "Rua Vergueiro, 3185",
            latitude = -23.5890,
            longitude = -46.6345,
            radiusMeters = 800,
            triggerMode = TriggerMode.EXIT,
            isEnabled = false,
            gradualVolume = false,
            vibrationEnabled = true,
            createdAt = 123456L,
        )
        coEvery { alarmRepository.getById(7L) } returns existing

        val viewModel = createViewModel(hasPermission = true)
        viewModel.openFor(EditorTarget.Edit(7L))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(7L, state.alarmId)
        assertEquals("Trabalho", state.label)
        assertEquals("Rua Vergueiro, 3185", state.address)
        assertEquals(-23.5890, state.latitude, 0.0001)
        assertEquals(-46.6345, state.longitude, 0.0001)
        assertEquals(800, state.radiusMeters)
        assertEquals(TriggerMode.EXIT, state.triggerMode)
        assertFalse(state.isEnabled)
        assertFalse(state.gradualVolume)
        assertTrue(state.vibrationEnabled)
        assertEquals(123456L, state.createdAt)
        coVerify(exactly = 0) { reverseGeocoder.reverseGeocode(any(), any()) }
    }

    @Test
    fun `onCoordinateSelected updates coordinates and clears address when ReverseGeocoder returns null`() = runTest {
        coEvery { reverseGeocoder.reverseGeocode(-23.5505, -46.6333) } returns "Praça da Sé"
        coEvery { reverseGeocoder.reverseGeocode(-23.5614, -46.6559) } returns null

        val viewModel = createViewModel()
        viewModel.openFor(EditorTarget.Create)
        advanceUntilIdle()
        assertEquals("Praça da Sé", viewModel.uiState.value.address)

        viewModel.onCoordinateSelected(-23.5614, -46.6559)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(-23.5614, state.latitude, 0.0001)
        assertEquals(-46.6559, state.longitude, 0.0001)
        assertEquals("", state.address)
        assertFalse(state.isGeocoding)
    }

    @Test
    fun `onCoordinateSelected cancels stale in-flight geocode job on rapid taps`() = runTest {
        val firstLookup = CompletableDeferred<String?>()
        var firstCancelled = false
        coEvery { reverseGeocoder.reverseGeocode(-23.5000, -46.6000) } coAnswers {
            try {
                firstLookup.await()
            } catch (e: kotlinx.coroutines.CancellationException) {
                firstCancelled = true
                throw e
            }
        }
        coEvery { reverseGeocoder.reverseGeocode(-23.5100, -46.6100) } returns "Segunda Rua"

        val viewModel = createViewModel()
        viewModel.onCoordinateSelected(-23.5000, -46.6000)
        runCurrent()
        viewModel.onCoordinateSelected(-23.5100, -46.6100)
        advanceUntilIdle()
        firstLookup.complete("Primeira Rua")
        advanceUntilIdle()

        assertTrue(firstCancelled)
        assertEquals("Segunda Rua", viewModel.uiState.value.address)
        assertEquals(-23.5100, viewModel.uiState.value.latitude, 0.0001)
    }

    @Test
    fun `onRadiusStepChanged maps stepped slider indices to 50m up to 1000m and 100m above 1000m`() = runTest {
        val viewModel = createViewModel()

        viewModel.onRadiusStepChanged(0f)
        assertEquals(200, viewModel.uiState.value.radiusMeters)

        viewModel.onRadiusStepChanged(6f)
        assertEquals(500, viewModel.uiState.value.radiusMeters)

        viewModel.onRadiusStepChanged(16f)
        assertEquals(1000, viewModel.uiState.value.radiusMeters)

        viewModel.onRadiusStepChanged(17f)
        assertEquals(1100, viewModel.uiState.value.radiusMeters)

        viewModel.onRadiusStepChanged(56f)
        assertEquals(5000, viewModel.uiState.value.radiusMeters)
    }

    @Test
    fun `onSaveClick rejects blank nickname with labelError and clears error on edit`() = runTest {
        val viewModel = createViewModel()
        viewModel.onLabelChanged("   ")

        var savedCalled = false
        viewModel.onSaveClick { savedCalled = true }
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.labelError)
        assertFalse(savedCalled)
        coVerify(exactly = 0) { alarmRepository.upsert(any()) }

        viewModel.onLabelChanged("Casa")
        assertFalse(viewModel.uiState.value.labelError)
    }

    @Test
    fun `onSaveClick trims fields, sets isEnabled true on create, and prevents duplicate concurrent saves`() = runTest {
        val upsertGate = CompletableDeferred<Long>()
        coEvery { alarmRepository.upsert(any()) } coAnswers { upsertGate.await() }

        val viewModel = createViewModel()
        viewModel.openFor(EditorTarget.Create)
        advanceUntilIdle()

        viewModel.onLabelChanged("  Casa  ")
        viewModel.onTriggerModeChanged(TriggerMode.EXIT)
        viewModel.onGradualVolumeChanged(false)
        viewModel.onVibrationChanged(false)

        var savedCount = 0
        viewModel.onSaveClick { savedCount++ }
        viewModel.onSaveClick { savedCount++ }
        advanceUntilIdle()

        coVerify(exactly = 1) {
            alarmRepository.upsert(
                match {
                    it.id == 0L &&
                        it.label == "Casa" &&
                        it.address == "Av. Paulista, 1000" &&
                        it.isEnabled &&
                        it.triggerMode == TriggerMode.EXIT &&
                        !it.gradualVolume &&
                        !it.vibrationEnabled
                },
            )
        }
        assertEquals(0, savedCount)

        upsertGate.complete(10L)
        advanceUntilIdle()

        assertEquals(1, savedCount)
        assertFalse(viewModel.uiState.value.isSaving)
        verify(exactly = 1) { locationServiceController.syncMonitoring(true) }
    }

    @Test
    fun `onSaveClick saves with isEnabled false when permissionsGranted is false`() = runTest {
        every { alarmRepository.observeAlarms() } returns flowOf(emptyList())
        val viewModel = createViewModel()
        viewModel.openFor(EditorTarget.Create)
        advanceUntilIdle()
        viewModel.onLabelChanged("Trabalho")

        var savedCalled = false
        viewModel.onSaveClick(permissionsGranted = false) { savedCalled = true }
        advanceUntilIdle()

        assertTrue(savedCalled)
        coVerify(exactly = 1) {
            alarmRepository.upsert(
                match {
                    it.label == "Trabalho" && !it.isEnabled
                },
            )
        }
        verify(exactly = 1) { locationServiceController.syncMonitoring(false) }
    }

    @Test
    fun `onDeleteRequest shows confirmation and onDeleteConfirm deletes alarm via repository`() = runTest {
        val existing = LocationAlarm(
            id = 12L,
            label = "Academia",
            address = "Rua A",
            latitude = -23.55,
            longitude = -46.63,
            radiusMeters = 300,
        )
        coEvery { alarmRepository.getById(12L) } returns existing

        val viewModel = createViewModel()
        viewModel.openFor(EditorTarget.Edit(12L))
        advanceUntilIdle()

        viewModel.onDeleteRequest()
        assertTrue(viewModel.uiState.value.showDeleteConfirmation)

        viewModel.onDeleteDismiss()
        assertFalse(viewModel.uiState.value.showDeleteConfirmation)

        viewModel.onDeleteRequest()
        var deletedCalled = false
        viewModel.onDeleteConfirm { deletedCalled = true }
        advanceUntilIdle()

        assertTrue(deletedCalled)
        assertFalse(viewModel.uiState.value.showDeleteConfirmation)
        coVerify(exactly = 1) { alarmRepository.deleteById(12L) }
    }

    @Test
    fun `onSearchAddressSubmit populates results and onSearchResultSelected applies coordinates`() = runTest {
        val valid = mockk<android.location.Address> {
            every { hasLatitude() } returns true
            every { hasLongitude() } returns true
            every { latitude } returns -23.5505
            every { longitude } returns -46.6333
            every { thoroughfare } returns "Praça da Sé"
            every { subThoroughfare } returns null
            every { subLocality } returns "Sé"
            every { getAddressLine(0) } returns null
        }
        val geocoder = ReverseGeocoder(
            isGeocoderPresent = { true },
            lookupAddress = { _, _ -> null },
            lookupByName = { _, _ -> listOf(valid) },
        )
        val viewModel = AlarmEditorViewModel(
            alarmRepository = alarmRepository,
            preferencesDataStore = preferencesDataStore,
            reverseGeocoder = geocoder,
            locationServiceController = locationServiceController,
            scheduleAlarmManager = scheduleAlarmManager,
            scheduleWindowCalculator = scheduleWindowCalculator,
            hasLocationPermissionProvider = { false },
            lastKnownLocationProvider = { null },
        )
        viewModel.openFor(EditorTarget.Create)
        advanceUntilIdle()

        viewModel.onSearchQueryChanged("Praça da Sé")
        viewModel.onSearchAddressSubmit()
        advanceUntilIdle()

        val results = viewModel.uiState.value.searchResults
        assertEquals(1, results.size)
        assertFalse(viewModel.uiState.value.searchError)

        viewModel.onSearchResultSelected(results.first())

        val state = viewModel.uiState.value
        assertEquals(-23.5505, state.latitude, 0.0001)
        assertEquals(-46.6333, state.longitude, 0.0001)
        assertEquals("Praça da Sé — Sé", state.address)
        assertTrue(state.searchResults.isEmpty())
        assertEquals("", state.searchQuery)
    }

    @Test
    fun `stepIndexToRadius and radiusToStepIndex round-trip stepped slider values`() {
        for (step in 0..16) {
            val expectedMeters = 200 + step * 50
            val meters = stepIndexToRadius(step.toFloat())
            assertEquals(expectedMeters, meters)
            assertEquals(step.toFloat(), radiusToStepIndex(meters), 0.001f)
        }

        for (step in 16..AlarmEditorUiState.MAX_SLIDER_STEP) {
            val expectedMeters = 1000 + (step - 16) * 100
            val meters = stepIndexToRadius(step.toFloat())
            assertEquals(expectedMeters, meters)
            assertEquals(step.toFloat(), radiusToStepIndex(meters), 0.001f)
        }

        assertEquals(200, stepIndexToRadius(-5f))
        assertEquals(5000, stepIndexToRadius(100f))
    }

    @Test
    fun `onHeadphoneOnlyChanged updates state and saves headphoneOnly true without blocking`() = runTest {
        val viewModel = createViewModel()
        viewModel.openFor(EditorTarget.Create)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.headphoneOnly)

        viewModel.onLabelChanged("Estação Ana Rosa")
        viewModel.onHeadphoneOnlyChanged(true)
        assertTrue(viewModel.uiState.value.headphoneOnly)

        var saved = false
        viewModel.onSaveClick { saved = true }
        advanceUntilIdle()

        assertTrue(saved)
        coVerify(exactly = 1) {
            alarmRepository.upsert(
                match {
                    it.label == "Estação Ana Rosa" && it.headphoneOnly
                },
            )
        }
    }

    @Test
    fun `openFor Edit hydrates headphoneOnly and preserves schedule fields on save`() = runTest {
        val existing = LocationAlarm(
            id = 15L,
            label = "Terminal",
            address = "Av. Jabaquara",
            latitude = -23.60,
            longitude = -46.63,
            radiusMeters = 600,
            headphoneOnly = true,
            scheduleEnabled = true,
            scheduleDaysMask = 0b0111110,
            scheduleStartMinutes = 420,
            scheduleEndMinutes = 600,
            armedBySchedule = true,
        )
        coEvery { alarmRepository.getById(15L) } returns existing

        val viewModel = createViewModel()
        viewModel.openFor(EditorTarget.Edit(15L))
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.headphoneOnly)

        viewModel.onSaveClick { }
        advanceUntilIdle()

        coVerify(exactly = 1) {
            alarmRepository.upsert(
                match {
                    it.id == 15L &&
                        it.headphoneOnly &&
                        it.scheduleEnabled &&
                        it.scheduleDaysMask == 0b0111110 &&
                        it.scheduleStartMinutes == 420 &&
                        it.scheduleEndMinutes == 600 &&
                        it.armedBySchedule
                },
            )
        }
    }

    @Test
    fun `onScheduleEnabledChanged initializes 07_00 to 09_00 defaults when start and end are 0`() = runTest {
        val viewModel = createViewModel()
        viewModel.openFor(EditorTarget.Create)
        advanceUntilIdle()

        viewModel.onScheduleEnabledChanged(true)

        val state = viewModel.uiState.value
        assertTrue(state.scheduleEnabled)
        assertEquals(420, state.scheduleStartMinutes)
        assertEquals(540, state.scheduleEndMinutes)
        assertFalse(state.scheduleDaysError)
        assertFalse(state.scheduleTimeError)
    }

    @Test
    fun `onSaveClick sets scheduleDaysError when scheduleEnabled is true and no days are selected`() = runTest {
        val viewModel = createViewModel()
        viewModel.openFor(EditorTarget.Create)
        advanceUntilIdle()

        viewModel.onLabelChanged("Trabalho")
        viewModel.onScheduleEnabledChanged(true)

        var saved = false
        viewModel.onSaveClick { saved = true }
        advanceUntilIdle()

        assertFalse(saved)
        assertTrue(viewModel.uiState.value.scheduleDaysError)
        coVerify(exactly = 0) { alarmRepository.upsert(any()) }
    }

    @Test
    fun `onSaveClick sets scheduleTimeError when scheduleStartMinutes equals scheduleEndMinutes`() = runTest {
        val viewModel = createViewModel()
        viewModel.openFor(EditorTarget.Create)
        advanceUntilIdle()

        viewModel.onLabelChanged("Trabalho")
        viewModel.onScheduleEnabledChanged(true)
        viewModel.onSchedulePresetSelected(ScheduleDays.WEEKDAYS_MASK)
        viewModel.onScheduleStartMinutesChanged(480)
        viewModel.onScheduleEndMinutesChanged(480)

        var saved = false
        viewModel.onSaveClick { saved = true }
        advanceUntilIdle()

        assertFalse(saved)
        assertTrue(viewModel.uiState.value.scheduleTimeError)
        coVerify(exactly = 0) { alarmRepository.upsert(any()) }
    }

    @Test
    fun `onSaveClick inside schedule window arms immediately, starts monitoring, and schedules with persisted ID`() = runTest {
        coEvery { alarmRepository.upsert(any()) } returns 42L
        val tuesday0800 = ZonedDateTime.of(2026, 12, 29, 8, 0, 0, 0, ZoneId.of("America/Sao_Paulo"))
        val viewModel = createViewModel(clock = { tuesday0800 })
        viewModel.openFor(EditorTarget.Create)
        advanceUntilIdle()

        viewModel.onLabelChanged("Trabalho")
        viewModel.onScheduleEnabledChanged(true)
        viewModel.onSchedulePresetSelected(ScheduleDays.WEEKDAYS_MASK)

        var saved = false
        viewModel.onSaveClick(permissionsGranted = true) { saved = true }
        advanceUntilIdle()

        assertTrue(saved)
        coVerify(exactly = 1) {
            alarmRepository.upsert(
                match {
                    it.scheduleEnabled &&
                        it.isEnabled &&
                        it.armedBySchedule
                },
            )
        }
        verify(exactly = 1) {
            scheduleAlarmManager.scheduleForAlarm(
                match {
                    it.id == 42L &&
                        it.scheduleEnabled &&
                        it.isEnabled &&
                        it.armedBySchedule
                },
            )
        }
        verify(exactly = 1) { locationServiceController.syncMonitoring(true) }
    }

    @Test
    fun `onSaveClick outside schedule window saves disarmed and schedules transition`() = runTest {
        coEvery { alarmRepository.upsert(any()) } returns 55L
        every { alarmRepository.observeAlarms() } returns flowOf(emptyList())
        val tuesday1200 = ZonedDateTime.of(2026, 12, 29, 12, 0, 0, 0, ZoneId.of("America/Sao_Paulo"))
        val viewModel = createViewModel(clock = { tuesday1200 })
        viewModel.openFor(EditorTarget.Create)
        advanceUntilIdle()

        viewModel.onLabelChanged("Trabalho")
        viewModel.onScheduleEnabledChanged(true)
        viewModel.onSchedulePresetSelected(ScheduleDays.WEEKDAYS_MASK)

        var saved = false
        viewModel.onSaveClick(permissionsGranted = true) { saved = true }
        advanceUntilIdle()

        assertTrue(saved)
        coVerify(exactly = 1) {
            alarmRepository.upsert(
                match {
                    it.scheduleEnabled &&
                        !it.isEnabled &&
                        !it.armedBySchedule
                },
            )
        }
        verify(exactly = 1) {
            scheduleAlarmManager.scheduleForAlarm(
                match {
                    it.id == 55L &&
                        it.scheduleEnabled &&
                        !it.isEnabled &&
                        !it.armedBySchedule
                },
            )
        }
        verify(exactly = 1) { locationServiceController.syncMonitoring(false) }
    }

    @Test
    fun `onDeleteConfirm cancels scheduled alarm via ScheduleAlarmManager`() = runTest {
        val existing = LocationAlarm(
            id = 21L,
            label = "Faculdade",
            address = "Rua B",
            latitude = -23.55,
            longitude = -46.63,
            radiusMeters = 400,
            scheduleEnabled = true,
            scheduleDaysMask = ScheduleDays.WEEKDAYS_MASK,
            scheduleStartMinutes = 420,
            scheduleEndMinutes = 540,
        )
        coEvery { alarmRepository.getById(21L) } returns existing
        every { alarmRepository.observeAlarms() } returns flowOf(emptyList())

        val viewModel = createViewModel()
        viewModel.openFor(EditorTarget.Edit(21L))
        advanceUntilIdle()

        var deleted = false
        viewModel.onDeleteConfirm { deleted = true }
        advanceUntilIdle()

        assertTrue(deleted)
        coVerify(exactly = 1) { alarmRepository.deleteById(21L) }
        verify(exactly = 1) { scheduleAlarmManager.cancelForAlarm(21L) }
    }
}
