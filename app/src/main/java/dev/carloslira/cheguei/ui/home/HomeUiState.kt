package dev.carloslira.cheguei.ui.home

import dev.carloslira.cheguei.domain.model.LocationAlarm
import dev.carloslira.cheguei.domain.model.MonitorState
import dev.carloslira.cheguei.domain.update.ReleaseInfo
import dev.carloslira.cheguei.ui.editor.EditorTarget
import java.io.File

data class HomeUiState(
    val alarms: List<LocationAlarm> = emptyList(),
    val isWeakSignal: Boolean = false,
    val isDeadReckoning: Boolean = false,
    val editorTarget: EditorTarget? = null,
    val showBatteryOptimizationBanner: Boolean = false,
    val showFullScreenIntentBanner: Boolean = false,
    val triggeredAlarm: MonitorState.Triggered? = null,
    val updateState: UpdateUiState = UpdateUiState(),
)

data class UpdateUiState(
    val currentVersionName: String = "",
    val lastCheckEpochMs: Long = 0L,
    val isUpdateDialogOpen: Boolean = false,
    val showUpdateBanner: Boolean = false,
    val hasAvailableUpdate: Boolean = false,
    val phase: UpdatePhase = UpdatePhase.Idle,
)

sealed interface UpdatePhase {
    data object Idle : UpdatePhase
    data object Checking : UpdatePhase
    data object UpToDate : UpdatePhase
    data class Available(val release: ReleaseInfo) : UpdatePhase
    data class Downloading(
        val release: ReleaseInfo,
        val progress: Float?,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : UpdatePhase

    data class Verifying(val release: ReleaseInfo) : UpdatePhase
    data class AwaitingInstallPermission(
        val release: ReleaseInfo,
        val apkFile: File,
    ) : UpdatePhase

    data class ReadyToInstall(
        val release: ReleaseInfo,
        val apkFile: File,
    ) : UpdatePhase

    data class Error(
        val reason: UpdateUiErrorReason,
        val release: ReleaseInfo? = null,
    ) : UpdatePhase
}

enum class UpdateUiErrorReason {
    NETWORK,
    RATE_LIMITED,
    NOT_FOUND,
    INVALID_RESPONSE,
    CHECKSUM_MISMATCH,
}
