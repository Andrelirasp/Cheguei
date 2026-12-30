package dev.carloslira.cheguei.ui.home

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.carloslira.cheguei.BuildConfig
import dev.carloslira.cheguei.data.local.PreferencesDataStore
import dev.carloslira.cheguei.data.repository.AlarmRepository
import dev.carloslira.cheguei.data.update.GitHubReleaseException
import dev.carloslira.cheguei.data.update.UpdateRepository
import dev.carloslira.cheguei.domain.model.MonitorState
import dev.carloslira.cheguei.domain.schedule.ScheduleWindowCalculator
import dev.carloslira.cheguei.domain.update.ChecksumMismatchException
import dev.carloslira.cheguei.domain.update.ReleaseInfo
import dev.carloslira.cheguei.domain.update.UpdateCheckResult
import dev.carloslira.cheguei.domain.update.UpdateDownloadState
import dev.carloslira.cheguei.domain.update.UpdateErrorReason
import dev.carloslira.cheguei.service.LocationServiceController
import dev.carloslira.cheguei.service.MonitorStateHolder
import dev.carloslira.cheguei.ui.editor.EditorTarget
import dev.carloslira.cheguei.ui.update.ApkInstaller
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.ZonedDateTime
import javax.inject.Inject

@HiltViewModel
class HomeViewModel internal constructor(
    private val alarmRepository: AlarmRepository,
    monitorStateHolder: MonitorStateHolder,
    private val preferencesDataStore: PreferencesDataStore,
    private val locationServiceController: LocationServiceController,
    private val updateRepository: UpdateRepository,
    private val isIgnoringBatteryOptimizationsProvider: () -> Boolean,
    private val canUseFullScreenIntentProvider: () -> Boolean = { true },
    private val canRequestPackageInstallsProvider: () -> Boolean = { true },
    private val currentVersionNameProvider: () -> String = { BuildConfig.VERSION_NAME },
    private val scheduleWindowCalculator: ScheduleWindowCalculator = ScheduleWindowCalculator(),
    private val clock: () -> ZonedDateTime = { ZonedDateTime.now() },
) : ViewModel() {

    @Inject
    constructor(
        alarmRepository: AlarmRepository,
        monitorStateHolder: MonitorStateHolder,
        preferencesDataStore: PreferencesDataStore,
        locationServiceController: LocationServiceController,
        updateRepository: UpdateRepository,
        scheduleWindowCalculator: ScheduleWindowCalculator,
        @ApplicationContext context: Context,
    ) : this(
        alarmRepository = alarmRepository,
        monitorStateHolder = monitorStateHolder,
        preferencesDataStore = preferencesDataStore,
        locationServiceController = locationServiceController,
        updateRepository = updateRepository,
        isIgnoringBatteryOptimizationsProvider = {
            readIsIgnoringBatteryOptimizations(context)
        },
        canUseFullScreenIntentProvider = {
            readCanUseFullScreenIntent(context)
        },
        canRequestPackageInstallsProvider = {
            ApkInstaller.canRequestPackageInstalls(context)
        },
        currentVersionNameProvider = {
            BuildConfig.VERSION_NAME
        },
        scheduleWindowCalculator = scheduleWindowCalculator,
        clock = { ZonedDateTime.now() },
    )

    private val _editorTarget = MutableStateFlow<EditorTarget?>(null)
    private val _isIgnoringBatteryOptimizations =
        MutableStateFlow(isIgnoringBatteryOptimizationsProvider())
    private val _canUseFullScreenIntent =
        MutableStateFlow(canUseFullScreenIntentProvider())

    private val _isUpdateDialogOpen = MutableStateFlow(false)
    private val _availableRelease = MutableStateFlow<ReleaseInfo?>(null)
    private val _updatePhase = MutableStateFlow<UpdatePhase>(UpdatePhase.Idle)
    private var downloadJob: Job? = null

    private val bannerPermissionsFlow = combine(
        preferencesDataStore.batteryPromptDismissed,
        _isIgnoringBatteryOptimizations,
        _canUseFullScreenIntent,
    ) { batteryDismissed, isIgnoringBattery, canUseFsi ->
        BannerPermissions(
            batteryDismissed = batteryDismissed,
            isIgnoringBattery = isIgnoringBattery,
            canUseFullScreenIntent = canUseFsi,
        )
    }

    private val updateUiStateFlow = combine(
        preferencesDataStore.lastUpdateCheckEpochMs,
        preferencesDataStore.dismissedUpdateVersion,
        _isUpdateDialogOpen,
        _availableRelease,
        _updatePhase,
    ) { lastCheckEpochMs, dismissedVersion, isDialogOpen, availableRelease, phase ->
        UpdateUiState(
            currentVersionName = currentVersionNameProvider(),
            lastCheckEpochMs = lastCheckEpochMs,
            isUpdateDialogOpen = isDialogOpen,
            showUpdateBanner = availableRelease != null && dismissedVersion != availableRelease.tagName,
            hasAvailableUpdate = availableRelease != null,
            phase = phase,
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        alarmRepository.observeAlarms(),
        monitorStateHolder.state,
        _editorTarget,
        bannerPermissionsFlow,
        updateUiStateFlow,
    ) { alarms, monitorState, editorTarget, permissions, updateState ->
        val enabledAlarms = alarms.filter { it.isEnabled }
        val isWeakSignal = (monitorState as? MonitorState.Monitoring)?.isWeakSignal == true
        val showBatteryBanner =
            enabledAlarms.isNotEmpty() && !permissions.isIgnoringBattery && !permissions.batteryDismissed
        HomeUiState(
            alarms = alarms,
            isWeakSignal = isWeakSignal,
            editorTarget = editorTarget,
            showBatteryOptimizationBanner = showBatteryBanner,
            showFullScreenIntentBanner = !permissions.canUseFullScreenIntent,
            triggeredAlarm = monitorState as? MonitorState.Triggered,
            updateState = updateState,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    init {
        launchSilentUpdateCheck()
    }

    fun refreshPermissionAndBatteryStatus() {
        _isIgnoringBatteryOptimizations.value = isIgnoringBatteryOptimizationsProvider()
        _canUseFullScreenIntent.value = canUseFullScreenIntentProvider()
        val canInstall = canRequestPackageInstallsProvider()
        val currentPhase = _updatePhase.value
        if (canInstall && currentPhase is UpdatePhase.AwaitingInstallPermission) {
            _updatePhase.value = UpdatePhase.ReadyToInstall(
                release = currentPhase.release,
                apkFile = currentPhase.apkFile,
            )
        }
    }

    fun onDismissBatteryBanner() {
        viewModelScope.launch {
            preferencesDataStore.setBatteryPromptDismissed(true)
        }
    }

    fun onToggleAlarm(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            if (!enabled) {
                val alarm = alarmRepository.getById(id)
                if (alarm?.scheduleEnabled == true) {
                    val windowStartMs = scheduleWindowCalculator.activeWindowStartMillis(
                        daysMask = alarm.scheduleDaysMask,
                        startMinutes = alarm.scheduleStartMinutes,
                        endMinutes = alarm.scheduleEndMinutes,
                        now = clock(),
                    )
                    if (windowStartMs != null) {
                        preferencesDataStore.setScheduleSuppressedWindowStart(id, windowStartMs)
                    }
                }
            } else {
                preferencesDataStore.clearScheduleSuppressedWindowStart(id)
            }
            alarmRepository.setEnabled(id, enabled)
            val hasActiveAfterToggle = enabled ||
                alarmRepository.observeAlarms().firstOrNull().orEmpty()
                    .any { it.id != id && it.isEnabled }
            locationServiceController.syncMonitoring(hasActiveAfterToggle)
        }
    }

    fun onCreateAlarmClick() {
        _editorTarget.value = EditorTarget.Create
    }

    fun onEditAlarmClick(alarmId: Long) {
        _editorTarget.value = EditorTarget.Edit(alarmId)
    }

    fun onDismissEditor() {
        _editorTarget.value = null
    }

    fun onOpenUpdateDialog() {
        _isUpdateDialogOpen.value = true
    }

    fun onDismissUpdateDialog() {
        _isUpdateDialogOpen.value = false
        when (_updatePhase.value) {
            UpdatePhase.UpToDate,
            is UpdatePhase.Error,
            -> {
                _updatePhase.value = _availableRelease.value?.let { UpdatePhase.Available(it) }
                    ?: UpdatePhase.Idle
            }
            else -> Unit
        }
    }

    fun onUpdateBannerClick() {
        _isUpdateDialogOpen.value = true
        val release = _availableRelease.value ?: return
        if (_updatePhase.value is UpdatePhase.Idle || _updatePhase.value is UpdatePhase.Available) {
            startDownload(release)
        }
    }

    fun onDismissUpdateBanner() {
        val tagName = _availableRelease.value?.tagName ?: return
        viewModelScope.launch {
            updateRepository.dismissVersion(tagName)
        }
    }

    fun onCheckForUpdatesClick() {
        if (downloadJob?.isActive == true || _updatePhase.value is UpdatePhase.Checking) return
        _updatePhase.value = UpdatePhase.Checking
        viewModelScope.launch {
            when (val result = updateRepository.checkForUpdate(manual = true)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    _availableRelease.value = result.release
                    _updatePhase.value = UpdatePhase.Available(result.release)
                }
                UpdateCheckResult.UpToDate,
                UpdateCheckResult.SkippedCooldown,
                UpdateCheckResult.SilentError,
                -> {
                    _availableRelease.value = null
                    _updatePhase.value = UpdatePhase.UpToDate
                }
                is UpdateCheckResult.Error -> {
                    _updatePhase.value = UpdatePhase.Error(
                        reason = result.reason.toUiErrorReason(),
                        release = _availableRelease.value,
                    )
                }
            }
        }
    }

    fun onStartUpdateDownload() {
        val currentPhase = _updatePhase.value
        if (currentPhase is UpdatePhase.AwaitingInstallPermission && canRequestPackageInstallsProvider()) {
            _updatePhase.value = UpdatePhase.ReadyToInstall(currentPhase.release, currentPhase.apkFile)
            return
        }
        val release = when (currentPhase) {
            is UpdatePhase.Available -> currentPhase.release
            is UpdatePhase.Error -> currentPhase.release ?: _availableRelease.value
            else -> _availableRelease.value
        } ?: return

        startDownload(release)
    }

    fun onCancelUpdateDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _updatePhase.value = _availableRelease.value?.let { UpdatePhase.Available(it) }
            ?: UpdatePhase.Idle
    }

    fun onInstallLaunched() {
        val currentPhase = _updatePhase.value
        if (currentPhase is UpdatePhase.ReadyToInstall) {
            _updatePhase.value = UpdatePhase.Available(currentPhase.release)
            _isUpdateDialogOpen.value = false
        }
    }

    private fun launchSilentUpdateCheck() {
        viewModelScope.launch {
            when (val result = updateRepository.checkForUpdate(manual = false)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    _availableRelease.value = result.release
                    if (_updatePhase.value is UpdatePhase.Idle) {
                        _updatePhase.value = UpdatePhase.Available(result.release)
                    }
                }
                UpdateCheckResult.UpToDate -> {
                    _availableRelease.value = null
                }
                UpdateCheckResult.SkippedCooldown,
                UpdateCheckResult.SilentError,
                is UpdateCheckResult.Error,
                -> Unit
            }
        }
    }

    private fun startDownload(release: ReleaseInfo) {
        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            try {
                updateRepository.downloadAndVerify(release).collect { state ->
                    when (state) {
                        is UpdateDownloadState.Downloading -> {
                            _updatePhase.value = UpdatePhase.Downloading(
                                release = release,
                                progress = state.progress,
                                downloadedBytes = state.downloadedBytes,
                                totalBytes = state.totalBytes,
                            )
                        }
                        UpdateDownloadState.Verifying -> {
                            _updatePhase.value = UpdatePhase.Verifying(release)
                        }
                        is UpdateDownloadState.Verified -> {
                            _updatePhase.value = if (canRequestPackageInstallsProvider()) {
                                UpdatePhase.ReadyToInstall(release, state.apkFile)
                            } else {
                                UpdatePhase.AwaitingInstallPermission(release, state.apkFile)
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: ChecksumMismatchException) {
                _updatePhase.value = UpdatePhase.Error(
                    reason = UpdateUiErrorReason.CHECKSUM_MISMATCH,
                    release = release,
                )
            } catch (e: GitHubReleaseException) {
                _updatePhase.value = UpdatePhase.Error(
                    reason = e.reason.toUiErrorReason(),
                    release = release,
                )
            } catch (_: IOException) {
                _updatePhase.value = UpdatePhase.Error(
                    reason = UpdateUiErrorReason.NETWORK,
                    release = release,
                )
            } catch (_: Exception) {
                _updatePhase.value = UpdatePhase.Error(
                    reason = UpdateUiErrorReason.INVALID_RESPONSE,
                    release = release,
                )
            }
        }
    }

    private data class BannerPermissions(
        val batteryDismissed: Boolean,
        val isIgnoringBattery: Boolean,
        val canUseFullScreenIntent: Boolean,
    )

    companion object {
        private fun UpdateErrorReason.toUiErrorReason(): UpdateUiErrorReason = when (this) {
            UpdateErrorReason.NETWORK -> UpdateUiErrorReason.NETWORK
            UpdateErrorReason.RATE_LIMITED -> UpdateUiErrorReason.RATE_LIMITED
            UpdateErrorReason.NOT_FOUND -> UpdateUiErrorReason.NOT_FOUND
            UpdateErrorReason.INVALID_RESPONSE -> UpdateUiErrorReason.INVALID_RESPONSE
        }

        private fun readIsIgnoringBatteryOptimizations(context: Context): Boolean {
            val powerManager =
                context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
            return powerManager.isIgnoringBatteryOptimizations(context.packageName)
        }

        private fun readCanUseFullScreenIntent(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                return true
            }
            val notificationManager =
                context.getSystemService(NotificationManager::class.java) ?: return true
            return notificationManager.canUseFullScreenIntent()
        }
    }
}
