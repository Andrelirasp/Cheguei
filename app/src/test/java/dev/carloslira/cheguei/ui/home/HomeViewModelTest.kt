package dev.carloslira.cheguei.ui.home

import app.cash.turbine.test
import dev.carloslira.cheguei.data.local.PreferencesDataStore
import dev.carloslira.cheguei.data.repository.AlarmRepository
import dev.carloslira.cheguei.data.update.UpdateRepository
import dev.carloslira.cheguei.domain.geo.formatDistance
import dev.carloslira.cheguei.domain.model.LocationAlarm
import dev.carloslira.cheguei.domain.model.MonitorState
import dev.carloslira.cheguei.domain.model.TriggerMode
import dev.carloslira.cheguei.domain.schedule.ScheduleDays
import dev.carloslira.cheguei.domain.schedule.ScheduleWindowCalculator
import dev.carloslira.cheguei.domain.update.ChecksumMismatchException
import dev.carloslira.cheguei.domain.update.ReleaseInfo
import dev.carloslira.cheguei.domain.update.UpdateCheckResult
import dev.carloslira.cheguei.domain.update.UpdateDownloadState
import dev.carloslira.cheguei.domain.update.UpdateErrorReason
import dev.carloslira.cheguei.service.LocationServiceController
import dev.carloslira.cheguei.service.MonitorStateHolder
import dev.carloslira.cheguei.ui.editor.EditorTarget
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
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
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var alarmRepository: AlarmRepository
    private lateinit var alarmsFlow: MutableStateFlow<List<LocationAlarm>>
    private lateinit var batteryDismissedFlow: MutableStateFlow<Boolean>
    private lateinit var lastUpdateCheckFlow: MutableStateFlow<Long>
    private lateinit var dismissedVersionFlow: MutableStateFlow<String?>
    private lateinit var preferencesDataStore: PreferencesDataStore
    private lateinit var locationServiceController: LocationServiceController
    private lateinit var updateRepository: UpdateRepository
    private lateinit var monitorStateHolder: MonitorStateHolder

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        alarmsFlow = MutableStateFlow(emptyList())
        batteryDismissedFlow = MutableStateFlow(false)
        lastUpdateCheckFlow = MutableStateFlow(0L)
        dismissedVersionFlow = MutableStateFlow(null)
        alarmRepository = mockk(relaxed = true)
        preferencesDataStore = mockk(relaxed = true)
        locationServiceController = mockk(relaxed = true)
        updateRepository = mockk(relaxed = true)
        every { alarmRepository.observeAlarms() } returns alarmsFlow
        every { preferencesDataStore.batteryPromptDismissed } returns batteryDismissedFlow
        every { preferencesDataStore.lastUpdateCheckEpochMs } returns lastUpdateCheckFlow
        every { preferencesDataStore.dismissedUpdateVersion } returns dismissedVersionFlow
        coEvery { alarmRepository.setEnabled(any(), any()) } returns Unit
        coEvery { preferencesDataStore.setBatteryPromptDismissed(any()) } coAnswers {
            batteryDismissedFlow.value = firstArg()
        }
        coEvery { updateRepository.checkForUpdate(any()) } returns UpdateCheckResult.SkippedCooldown
        coEvery { updateRepository.dismissVersion(any()) } coAnswers {
            dismissedVersionFlow.value = firstArg()
        }
        monitorStateHolder = MonitorStateHolder()
    }

    private fun createViewModel(
        isIgnoringBatteryOptimizations: () -> Boolean = { true },
        canUseFullScreenIntent: () -> Boolean = { true },
        canRequestPackageInstalls: () -> Boolean = { true },
        currentVersionName: () -> String = { "1.0.0" },
        clock: () -> ZonedDateTime = { ZonedDateTime.now() },
    ) = HomeViewModel(
        alarmRepository = alarmRepository,
        monitorStateHolder = monitorStateHolder,
        preferencesDataStore = preferencesDataStore,
        locationServiceController = locationServiceController,
        updateRepository = updateRepository,
        isIgnoringBatteryOptimizationsProvider = isIgnoringBatteryOptimizations,
        canUseFullScreenIntentProvider = canUseFullScreenIntent,
        canRequestPackageInstallsProvider = canRequestPackageInstalls,
        currentVersionNameProvider = currentVersionName,
        scheduleWindowCalculator = ScheduleWindowCalculator(),
        clock = clock,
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

    private fun sampleRelease(tagName: String = "v1.1.0") = ReleaseInfo(
        tagName = tagName,
        apkDownloadUrl = "https://github.com/carloslira/Cheguei/releases/download/$tagName/cheguei.apk",
        apkFileName = "cheguei.apk",
        apkSizeBytes = 10_000L,
        checksumDownloadUrl = "https://github.com/carloslira/Cheguei/releases/download/$tagName/SHA256SUMS",
        releaseNotes = "Melhorias de estabilidade",
        htmlUrl = "https://github.com/carloslira/Cheguei/releases/tag/$tagName",
    )

    @Test
    fun `formatDistance formats meters below 1000 and km at or above 1000 without telemetry symbols`() {
        assertEquals("450 m", formatDistance(450f))
        assertEquals("1.4 km", formatDistance(1420f))
        assertFalse(formatDistance(450f).contains("±"))
        assertFalse(formatDistance(1420f).contains("±"))
    }

    @Test
    fun `uiState passes through active-first alarms and defaults isWeakSignal to false when Idle`() = runTest {
        val activeAlarm = sampleAlarm(id = 2L, label = "Trabalho", isEnabled = true)
        val inactiveAlarm = sampleAlarm(id = 1L, label = "Casa", isEnabled = false)
        alarmsFlow.value = listOf(activeAlarm, inactiveAlarm)

        val viewModel = createViewModel()

        viewModel.uiState.test {
            assertEquals(HomeUiState(), awaitItem())
            val state = awaitItem()
            assertEquals(listOf(activeAlarm, inactiveAlarm), state.alarms)
            assertFalse(state.isWeakSignal)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState keeps isWeakSignal false when no alarms are enabled and monitor is Idle`() = runTest {
        alarmsFlow.value = listOf(sampleAlarm(id = 1L, label = "Casa", isEnabled = false))
        val viewModel = createViewModel()

        viewModel.uiState.test {
            assertEquals(HomeUiState(), awaitItem())
            val state = awaitItem()
            assertFalse(state.isWeakSignal)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState propagates Monitoring weak signal only when isWeakSignal is true`() = runTest {
        val alarm = sampleAlarm(id = 1L, label = "Estação Sé", isEnabled = true)
        alarmsFlow.value = listOf(alarm)
        val viewModel = createViewModel()

        viewModel.uiState.test {
            assertEquals(HomeUiState(), awaitItem())
            val initialState = awaitItem()
            assertFalse(initialState.isWeakSignal)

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
            assertTrue(monitoringWeak.isWeakSignal)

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
            assertFalse(monitoringNormal.isWeakSignal)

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
            viewModel.refreshPermissionAndBatteryStatus()
            assertFalse(awaitItem().showBatteryOptimizationBanner)

            ignoringBattery = false
            viewModel.refreshPermissionAndBatteryStatus()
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

            viewModel.onDismissEditor()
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

    @Test
    fun `init silently checks for update and exposes banner and badge when available`() = runTest {
        val release = sampleRelease("v1.1.0")
        coEvery { updateRepository.checkForUpdate(manual = false) } returns
            UpdateCheckResult.UpdateAvailable(release = release, isDismissed = false)

        val viewModel = createViewModel()

        viewModel.uiState.test {
            assertEquals(HomeUiState(), awaitItem())
            advanceUntilIdle()
            val state = expectMostRecentItem()
            assertTrue(state.updateState.hasAvailableUpdate)
            assertTrue(state.updateState.showUpdateBanner)
            assertEquals(UpdatePhase.Available(release), state.updateState.phase)
            coVerify(exactly = 1) { updateRepository.checkForUpdate(manual = false) }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `onCheckForUpdatesClick handles Available, UpToDate, and Error states`() = runTest {
        val release = sampleRelease("v1.2.0")
        coEvery { updateRepository.checkForUpdate(manual = true) } returnsMany listOf(
            UpdateCheckResult.UpdateAvailable(release = release, isDismissed = false),
            UpdateCheckResult.UpToDate,
            UpdateCheckResult.Error(UpdateErrorReason.RATE_LIMITED),
        )

        val viewModel = createViewModel()

        viewModel.uiState.test {
            assertEquals(HomeUiState(), awaitItem())

            viewModel.onCheckForUpdatesClick()
            advanceUntilIdle()
            assertEquals(UpdatePhase.Available(release), expectMostRecentItem().updateState.phase)

            viewModel.onCheckForUpdatesClick()
            advanceUntilIdle()
            assertEquals(UpdatePhase.UpToDate, expectMostRecentItem().updateState.phase)

            viewModel.onCheckForUpdatesClick()
            advanceUntilIdle()
            assertEquals(
                UpdatePhase.Error(UpdateUiErrorReason.RATE_LIMITED, null),
                expectMostRecentItem().updateState.phase,
            )

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `onDismissUpdateBanner persists dismissed version and hides banner while keeping badge`() = runTest {
        val release = sampleRelease("v1.1.0")
        coEvery { updateRepository.checkForUpdate(manual = false) } returns
            UpdateCheckResult.UpdateAvailable(release = release, isDismissed = false)

        val viewModel = createViewModel()

        viewModel.uiState.test {
            assertEquals(HomeUiState(), awaitItem())
            advanceUntilIdle()
            val beforeDismiss = expectMostRecentItem()
            assertTrue(beforeDismiss.updateState.showUpdateBanner)
            assertTrue(beforeDismiss.updateState.hasAvailableUpdate)

            viewModel.onDismissUpdateBanner()
            advanceUntilIdle()

            val afterDismiss = expectMostRecentItem()
            assertFalse(afterDismiss.updateState.showUpdateBanner)
            assertTrue(afterDismiss.updateState.hasAvailableUpdate)
            coVerify(exactly = 1) { updateRepository.dismissVersion("v1.1.0") }

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `download progress, cancel, checksum error, and retry transition phases properly`() = runTest {
        val release = sampleRelease("v1.1.0")
        val apkFile = File("/tmp/cheguei-update.apk")
        coEvery { updateRepository.checkForUpdate(manual = false) } returns
            UpdateCheckResult.UpdateAvailable(release = release, isDismissed = false)
        every { updateRepository.downloadAndVerify(release) } returnsMany listOf(
            flow {
                emit(UpdateDownloadState.Downloading(0.3f, 3_000L, 10_000L))
                awaitCancellation()
            },
            flow {
                emit(UpdateDownloadState.Downloading(0.5f, 5_000L, 10_000L))
                emit(UpdateDownloadState.Verifying)
                throw ChecksumMismatchException("mismatch")
            },
            flowOf(
                UpdateDownloadState.Downloading(1.0f, 10_000L, 10_000L),
                UpdateDownloadState.Verifying,
                UpdateDownloadState.Verified(apkFile),
            ),
        )

        val viewModel = createViewModel(canRequestPackageInstalls = { true })

        viewModel.uiState.test {
            assertEquals(HomeUiState(), awaitItem())
            advanceUntilIdle()

            viewModel.onStartUpdateDownload()
            advanceUntilIdle()
            assertEquals(
                UpdatePhase.Downloading(release, 0.3f, 3_000L, 10_000L),
                expectMostRecentItem().updateState.phase,
            )

            viewModel.onCancelUpdateDownload()
            advanceUntilIdle()
            assertEquals(UpdatePhase.Available(release), expectMostRecentItem().updateState.phase)

            viewModel.onStartUpdateDownload()
            advanceUntilIdle()
            assertEquals(
                UpdatePhase.Error(UpdateUiErrorReason.CHECKSUM_MISMATCH, release),
                expectMostRecentItem().updateState.phase,
            )

            viewModel.onStartUpdateDownload()
            advanceUntilIdle()
            assertEquals(
                UpdatePhase.ReadyToInstall(release, apkFile),
                expectMostRecentItem().updateState.phase,
            )

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `AwaitingInstallPermission transitions to ReadyToInstall on ON_RESUME without re-downloading`() = runTest {
        val release = sampleRelease("v1.1.0")
        val apkFile = File("/tmp/cheguei-update.apk")
        var canInstall = false
        coEvery { updateRepository.checkForUpdate(manual = false) } returns
            UpdateCheckResult.UpdateAvailable(release = release, isDismissed = false)
        every { updateRepository.downloadAndVerify(release) } returns flowOf(
            UpdateDownloadState.Verified(apkFile),
        )

        val viewModel = createViewModel(canRequestPackageInstalls = { canInstall })

        viewModel.uiState.test {
            assertEquals(HomeUiState(), awaitItem())
            advanceUntilIdle()

            viewModel.onStartUpdateDownload()
            advanceUntilIdle()
            assertEquals(
                UpdatePhase.AwaitingInstallPermission(release, apkFile),
                expectMostRecentItem().updateState.phase,
            )

            canInstall = true
            viewModel.refreshPermissionAndBatteryStatus()
            advanceUntilIdle()
            assertEquals(
                UpdatePhase.ReadyToInstall(release, apkFile),
                expectMostRecentItem().updateState.phase,
            )

            verify(exactly = 1) { updateRepository.downloadAndVerify(release) }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `onToggleAlarm records suppression for active scheduled alarm on disable and clears on enable`() = runTest {
        val zone = ZoneId.of("America/Sao_Paulo")
        val now = ZonedDateTime.of(2026, 12, 28, 7, 30, 0, 0, zone) // Monday 07:30
        val expectedWindowStart = ZonedDateTime.of(2026, 12, 28, 7, 0, 0, 0, zone).toInstant().toEpochMilli()
        val scheduledAlarm = sampleAlarm(id = 5L, label = "Trabalho", isEnabled = true).copy(
            scheduleEnabled = true,
            scheduleDaysMask = ScheduleDays.WEEKDAYS_MASK,
            scheduleStartMinutes = 7 * 60,
            scheduleEndMinutes = 9 * 60,
        )
        coEvery { alarmRepository.getById(5L) } returns scheduledAlarm
        val viewModel = createViewModel(clock = { now })

        viewModel.onToggleAlarm(5L, false)
        advanceUntilIdle()
        coVerify(exactly = 1) { preferencesDataStore.setScheduleSuppressedWindowStart(5L, expectedWindowStart) }

        viewModel.onToggleAlarm(5L, true)
        advanceUntilIdle()
        coVerify(exactly = 1) { preferencesDataStore.clearScheduleSuppressedWindowStart(5L) }
    }

    @Test
    fun `onToggleAlarm does not record suppression for non-scheduled alarm on disable`() = runTest {
        val nonScheduledAlarm = sampleAlarm(id = 6L, label = "Mercado", isEnabled = true)
        coEvery { alarmRepository.getById(6L) } returns nonScheduledAlarm
        val viewModel = createViewModel()

        viewModel.onToggleAlarm(6L, false)
        advanceUntilIdle()

        coVerify(exactly = 0) { preferencesDataStore.setScheduleSuppressedWindowStart(any(), any()) }
    }
}
