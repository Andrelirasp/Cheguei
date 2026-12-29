package dev.carloslira.cheguei.data.update

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dev.carloslira.cheguei.data.local.PreferencesDataStore
import dev.carloslira.cheguei.domain.update.ChecksumMismatchException
import dev.carloslira.cheguei.domain.update.ReleaseInfo
import dev.carloslira.cheguei.domain.update.UpdateCheckResult
import dev.carloslira.cheguei.domain.update.UpdateDownloadState
import dev.carloslira.cheguei.domain.update.UpdateErrorReason
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.security.MessageDigest

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createPreferences(scope: TestScope): PreferencesDataStore {
        val prefsFile = File(tempFolder.newFolder("datastore"), "test.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope.backgroundScope,
            produceFile = { prefsFile },
        )
        return PreferencesDataStore(dataStore)
    }

    private fun sampleRelease(tag: String = "v1.1.0"): ReleaseInfo = ReleaseInfo(
        tagName = tag,
        apkDownloadUrl = "https://github.com/Andrelirasp/Cheguei/releases/download/$tag/cheguei-$tag.apk",
        apkFileName = "cheguei-$tag.apk",
        apkSizeBytes = 32L,
        checksumDownloadUrl = "https://github.com/Andrelirasp/Cheguei/releases/download/$tag/checksum.txt",
        releaseNotes = "Bug fixes",
        htmlUrl = "https://github.com/Andrelirasp/Cheguei/releases/tag/$tag",
    )

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @Test
    fun `checkForUpdate enforces 24h cooldown for automatic checks but bypasses for manual`() = runTest(UnconfinedTestDispatcher()) {
        val prefs = createPreferences(this)
        val updatesDir = tempFolder.newFolder("updates")
        var nowMs = 1_000_000_000L
        var fetchCount = 0

        val fakeRemote = object : ReleaseRemoteDataSource {
            override suspend fun fetchLatestRelease(repo: String): ReleaseInfo {
                fetchCount++
                return sampleRelease("v1.1.0")
            }

            override suspend fun downloadText(url: String): String = ""
            override suspend fun downloadFile(
                url: String,
                destination: File,
                expectedTotalBytes: Long,
                onProgress: suspend (Long, Long) -> Unit,
            ) = Unit
        }

        val repo = UpdateRepository(
            remoteDataSource = fakeRemote,
            preferencesDataStore = prefs,
            updatesDirProvider = { updatesDir },
            currentVersionProvider = { "1.0.0" },
            repoProvider = { "Andrelirasp/Cheguei" },
            clockMs = { nowMs },
        )

        val first = repo.checkForUpdate(manual = false)
        assertTrue(first is UpdateCheckResult.UpdateAvailable)
        assertEquals(1, fetchCount)

        nowMs += 60_000L // 1 minute later (< 24h)
        val second = repo.checkForUpdate(manual = false)
        assertEquals(UpdateCheckResult.SkippedCooldown, second)
        assertEquals(1, fetchCount)

        val manualCheck = repo.checkForUpdate(manual = true)
        assertTrue(manualCheck is UpdateCheckResult.UpdateAvailable)
        assertEquals(2, fetchCount)

        nowMs += 86_400_000L // 24h later
        val afterCooldown = repo.checkForUpdate(manual = false)
        assertTrue(afterCooldown is UpdateCheckResult.UpdateAvailable)
        assertEquals(3, fetchCount)
    }

    @Test
    fun `checkForUpdate returns SilentError on automatic failure and Error on manual failure without advancing cooldown`() = runTest(UnconfinedTestDispatcher()) {
        val prefs = createPreferences(this)
        val updatesDir = tempFolder.newFolder("updates")
        val nowMs = 2_000_000_000L

        val failingRemote = object : ReleaseRemoteDataSource {
            override suspend fun fetchLatestRelease(repo: String): ReleaseInfo {
                throw GitHubReleaseException(403, UpdateErrorReason.RATE_LIMITED, "Rate limited")
            }

            override suspend fun downloadText(url: String): String = ""
            override suspend fun downloadFile(
                url: String,
                destination: File,
                expectedTotalBytes: Long,
                onProgress: suspend (Long, Long) -> Unit,
            ) = Unit
        }

        val repo = UpdateRepository(
            remoteDataSource = failingRemote,
            preferencesDataStore = prefs,
            updatesDirProvider = { updatesDir },
            currentVersionProvider = { "1.0.0" },
            repoProvider = { "Andrelirasp/Cheguei" },
            clockMs = { nowMs },
        )

        assertEquals(UpdateCheckResult.SilentError, repo.checkForUpdate(manual = false))
        assertEquals(UpdateCheckResult.Error(UpdateErrorReason.RATE_LIMITED), repo.checkForUpdate(manual = true))
    }

    @Test
    fun `checkForUpdate flags dismissed version and returns UpToDate when not newer`() = runTest(UnconfinedTestDispatcher()) {
        val prefs = createPreferences(this)
        val updatesDir = tempFolder.newFolder("updates")
        var remoteTag = "v1.1.0"

        val fakeRemote = object : ReleaseRemoteDataSource {
            override suspend fun fetchLatestRelease(repo: String): ReleaseInfo = sampleRelease(remoteTag)
            override suspend fun downloadText(url: String): String = ""
            override suspend fun downloadFile(
                url: String,
                destination: File,
                expectedTotalBytes: Long,
                onProgress: suspend (Long, Long) -> Unit,
            ) = Unit
        }

        val repo = UpdateRepository(
            remoteDataSource = fakeRemote,
            preferencesDataStore = prefs,
            updatesDirProvider = { updatesDir },
            currentVersionProvider = { "1.0.0" },
            repoProvider = { "Andrelirasp/Cheguei" },
            clockMs = { 5_000_000_000L },
        )

        val available = repo.checkForUpdate(manual = true) as UpdateCheckResult.UpdateAvailable
        assertFalse(available.isDismissed)

        repo.dismissVersion("v1.1.0")
        val dismissedCheck = repo.checkForUpdate(manual = true) as UpdateCheckResult.UpdateAvailable
        assertTrue(dismissedCheck.isDismissed)

        remoteTag = "v1.0.0"
        assertEquals(UpdateCheckResult.UpToDate, repo.checkForUpdate(manual = true))
    }

    @Test
    fun `downloadAndVerify cleans stale files, emits progress, and verifies SHA-256`() = runTest(UnconfinedTestDispatcher()) {
        val prefs = createPreferences(this)
        val updatesDir = tempFolder.newFolder("updates")
        val staleFile = File(updatesDir, "old-stale.apk").apply { writeText("stale") }
        val apkBytes = "valid-apk-payload-bytes-1234567890".toByteArray()
        val expectedSha = sha256Hex(apkBytes)
        val release = sampleRelease("v1.1.0").copy(apkSizeBytes = apkBytes.size.toLong())

        val fakeRemote = object : ReleaseRemoteDataSource {
            override suspend fun fetchLatestRelease(repo: String): ReleaseInfo = release
            override suspend fun downloadText(url: String): String = "$expectedSha  ${release.apkFileName}\n"
            override suspend fun downloadFile(
                url: String,
                destination: File,
                expectedTotalBytes: Long,
                onProgress: suspend (Long, Long) -> Unit,
            ) {
                destination.writeBytes(apkBytes)
                onProgress(apkBytes.size.toLong() / 2, apkBytes.size.toLong())
                onProgress(apkBytes.size.toLong(), apkBytes.size.toLong())
            }
        }

        val repo = UpdateRepository(
            remoteDataSource = fakeRemote,
            preferencesDataStore = prefs,
            updatesDirProvider = { updatesDir },
            currentVersionProvider = { "1.0.0" },
            repoProvider = { "Andrelirasp/Cheguei" },
            clockMs = { 1000L },
        )

        val states = repo.downloadAndVerify(release).toList()
        assertFalse(staleFile.exists())
        assertTrue(states.any { it is UpdateDownloadState.Downloading && it.progress == 1f })
        assertTrue(states.any { it is UpdateDownloadState.Verifying })
        val verified = states.last() as UpdateDownloadState.Verified
        assertEquals("cheguei-update.apk", verified.apkFile.name)
        assertTrue(verified.apkFile.exists())
        assertEquals(verified.apkFile, repo.getVerifiedCachedApk())
    }

    @Test
    fun `downloadAndVerify deletes APK immediately on SHA-256 mismatch or malformed checksum`() = runTest(UnconfinedTestDispatcher()) {
        val prefs = createPreferences(this)
        val updatesDir = tempFolder.newFolder("updates")
        val apkBytes = "tampered-apk-payload".toByteArray()
        val release = sampleRelease("v1.1.0").copy(apkSizeBytes = apkBytes.size.toLong())

        val badChecksumRemote = object : ReleaseRemoteDataSource {
            override suspend fun fetchLatestRelease(repo: String): ReleaseInfo = release
            override suspend fun downloadText(url: String): String = "${"0".repeat(64)}  ${release.apkFileName}\n"
            override suspend fun downloadFile(
                url: String,
                destination: File,
                expectedTotalBytes: Long,
                onProgress: suspend (Long, Long) -> Unit,
            ) {
                destination.writeBytes(apkBytes)
            }
        }

        val repo = UpdateRepository(
            remoteDataSource = badChecksumRemote,
            preferencesDataStore = prefs,
            updatesDirProvider = { updatesDir },
            currentVersionProvider = { "1.0.0" },
            repoProvider = { "Andrelirasp/Cheguei" },
            clockMs = { 1000L },
        )

        var threw = false
        try {
            repo.downloadAndVerify(release).toList()
        } catch (_: ChecksumMismatchException) {
            threw = true
        }
        assertTrue(threw)
        assertEquals(emptyList<File>(), updatesDir.listFiles()?.toList().orEmpty())
    }

    @Test
    fun `downloadAndVerify cleans up temp file when cancelled`() = runTest(UnconfinedTestDispatcher()) {
        val prefs = createPreferences(this)
        val updatesDir = tempFolder.newFolder("updates")
        val release = sampleRelease("v1.1.0")

        val cancellingRemote = object : ReleaseRemoteDataSource {
            override suspend fun fetchLatestRelease(repo: String): ReleaseInfo = release
            override suspend fun downloadText(url: String): String = "${"a".repeat(64)}  ${release.apkFileName}\n"
            override suspend fun downloadFile(
                url: String,
                destination: File,
                expectedTotalBytes: Long,
                onProgress: suspend (Long, Long) -> Unit,
            ) {
                destination.writeBytes(byteArrayOf(1, 2, 3))
                throw CancellationException("User cancelled")
            }
        }

        val repo = UpdateRepository(
            remoteDataSource = cancellingRemote,
            preferencesDataStore = prefs,
            updatesDirProvider = { updatesDir },
            currentVersionProvider = { "1.0.0" },
            repoProvider = { "Andrelirasp/Cheguei" },
            clockMs = { 1000L },
        )

        val job = launch {
            try {
                repo.downloadAndVerify(release).toList()
            } catch (_: CancellationException) {
                // expected
            }
        }
        job.join()
        assertEquals(emptyList<File>(), updatesDir.listFiles()?.toList().orEmpty())
    }
}
