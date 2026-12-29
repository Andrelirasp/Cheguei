package dev.carloslira.cheguei.data.update

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.carloslira.cheguei.BuildConfig
import dev.carloslira.cheguei.data.local.PreferencesDataStore
import dev.carloslira.cheguei.domain.update.ChecksumMismatchException
import dev.carloslira.cheguei.domain.update.ChecksumVerifier
import dev.carloslira.cheguei.domain.update.ReleaseInfo
import dev.carloslira.cheguei.domain.update.SemVer
import dev.carloslira.cheguei.domain.update.UpdateCheckResult
import dev.carloslira.cheguei.domain.update.UpdateDownloadState
import dev.carloslira.cheguei.domain.update.UpdateErrorReason
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UpdateRepository internal constructor(
    private val remoteDataSource: ReleaseRemoteDataSource,
    private val preferencesDataStore: PreferencesDataStore,
    private val updatesDirProvider: () -> File,
    private val currentVersionProvider: () -> String,
    private val repoProvider: () -> String = { BuildConfig.GITHUB_REPO },
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {

    @Inject
    constructor(
        @ApplicationContext context: Context,
        client: GitHubReleaseClient,
        preferencesDataStore: PreferencesDataStore,
    ) : this(
        remoteDataSource = client,
        preferencesDataStore = preferencesDataStore,
        updatesDirProvider = { File(context.cacheDir, UPDATES_DIR_NAME) },
        currentVersionProvider = { BuildConfig.VERSION_NAME },
    )

    suspend fun checkForUpdate(manual: Boolean): UpdateCheckResult {
        val lastCheckMs = preferencesDataStore.lastUpdateCheckEpochMs.first()
        val nowMs = clockMs()
        if (!manual && lastCheckMs > 0L && (nowMs - lastCheckMs) < CHECK_COOLDOWN_MS) {
            return UpdateCheckResult.SkippedCooldown
        }

        val release = try {
            remoteDataSource.fetchLatestRelease(repoProvider())
        } catch (e: CancellationException) {
            throw e
        } catch (e: GitHubReleaseException) {
            return if (manual) UpdateCheckResult.Error(e.reason) else UpdateCheckResult.SilentError
        } catch (_: IOException) {
            return if (manual) UpdateCheckResult.Error(UpdateErrorReason.NETWORK) else UpdateCheckResult.SilentError
        } catch (_: Exception) {
            return if (manual) UpdateCheckResult.Error(UpdateErrorReason.INVALID_RESPONSE) else UpdateCheckResult.SilentError
        }

        preferencesDataStore.setLastUpdateCheckEpochMs(clockMs())

        if (!SemVer.isNewer(remoteTag = release.tagName, currentVersion = currentVersionProvider())) {
            return UpdateCheckResult.UpToDate
        }

        val dismissedVersion = preferencesDataStore.dismissedUpdateVersion.first()
        return UpdateCheckResult.UpdateAvailable(
            release = release,
            isDismissed = dismissedVersion == release.tagName,
        )
    }

    suspend fun dismissVersion(tagName: String) {
        preferencesDataStore.setDismissedUpdateVersion(tagName)
    }

    fun getVerifiedCachedApk(): File? {
        val apkFile = File(updatesDirProvider(), FINAL_APK_FILE_NAME)
        return apkFile.takeIf { it.exists() && it.isFile && it.length() > 0L }
    }

    fun downloadAndVerify(release: ReleaseInfo): Flow<UpdateDownloadState> = flow {
        val updatesDir = updatesDirProvider()
        cleanDirectory(updatesDir)

        val tempFile = File(updatesDir, TEMP_APK_FILE_NAME)
        val finalFile = File(updatesDir, FINAL_APK_FILE_NAME)

        try {
            val checksumContent = remoteDataSource.downloadText(release.checksumDownloadUrl)
            val expectedSha256 = ChecksumVerifier.extractExpectedSha256(
                content = checksumContent,
                expectedFileName = release.apkFileName,
            ) ?: throw ChecksumMismatchException(
                "Missing or malformed SHA-256 checksum for ${release.apkFileName}",
            )

            emit(
                UpdateDownloadState.Downloading(
                    progress = if (release.apkSizeBytes > 0L) 0f else null,
                    downloadedBytes = 0L,
                    totalBytes = release.apkSizeBytes,
                ),
            )

            remoteDataSource.downloadFile(
                url = release.apkDownloadUrl,
                destination = tempFile,
                expectedTotalBytes = release.apkSizeBytes,
            ) { downloaded, total ->
                val progress = if (total > 0L) {
                    (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                } else {
                    null
                }
                emit(
                    UpdateDownloadState.Downloading(
                        progress = progress,
                        downloadedBytes = downloaded,
                        totalBytes = total,
                    ),
                )
            }

            currentCoroutineContext().ensureActive()
            emit(UpdateDownloadState.Verifying)

            if (!ChecksumVerifier.verifySha256(tempFile, expectedSha256)) {
                tempFile.delete()
                throw ChecksumMismatchException("Downloaded APK SHA-256 checksum mismatch")
            }

            if (finalFile.exists()) {
                finalFile.delete()
            }
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }

            emit(UpdateDownloadState.Verified(finalFile))
        } catch (t: Throwable) {
            tempFile.delete()
            finalFile.delete()
            throw t
        }
    }.flowOn(Dispatchers.IO)

    private fun cleanDirectory(dir: File) {
        if (dir.exists()) {
            dir.listFiles()?.forEach { child ->
                child.deleteRecursively()
            }
        }
        dir.mkdirs()
    }

    companion object {
        internal const val CHECK_COOLDOWN_MS = 24L * 60L * 60L * 1000L
        private const val UPDATES_DIR_NAME = "updates"
        private const val TEMP_APK_FILE_NAME = "cheguei-update.apk.tmp"
        private const val FINAL_APK_FILE_NAME = "cheguei-update.apk"
    }
}
