package dev.carloslira.cheguei.domain.update

import java.io.File

data class ReleaseInfo(
    val tagName: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long,
    val checksumDownloadUrl: String,
    val releaseNotes: String,
    val htmlUrl: String,
)

sealed interface UpdateDownloadState {
    data class Downloading(
        val progress: Float?,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : UpdateDownloadState

    data object Verifying : UpdateDownloadState

    data class Verified(val apkFile: File) : UpdateDownloadState
}

enum class UpdateErrorReason {
    NETWORK,
    RATE_LIMITED,
    NOT_FOUND,
    INVALID_RESPONSE,
}

sealed interface UpdateCheckResult {
    data object SkippedCooldown : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data object SilentError : UpdateCheckResult
    data class UpdateAvailable(
        val release: ReleaseInfo,
        val isDismissed: Boolean,
    ) : UpdateCheckResult
    data class Error(val reason: UpdateErrorReason) : UpdateCheckResult
}

class ChecksumMismatchException(message: String) : IllegalStateException(message)
