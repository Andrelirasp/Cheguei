package dev.carloslira.cheguei.data.update

import dev.carloslira.cheguei.BuildConfig
import dev.carloslira.cheguei.domain.update.ReleaseInfo
import dev.carloslira.cheguei.domain.update.UpdateErrorReason
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.HttpsURLConnection

interface ReleaseRemoteDataSource {
    suspend fun fetchLatestRelease(repo: String): ReleaseInfo
    suspend fun downloadText(url: String): String
    suspend fun downloadFile(
        url: String,
        destination: File,
        expectedTotalBytes: Long,
        onProgress: suspend (downloadedBytes: Long, totalBytes: Long) -> Unit,
    )
}

class GitHubReleaseException(
    val statusCode: Int?,
    val reason: UpdateErrorReason,
    message: String,
    cause: Throwable? = null,
) : IOException(message, cause)

@Singleton
class GitHubReleaseClient @Inject constructor() : ReleaseRemoteDataSource {

    override suspend fun fetchLatestRelease(repo: String): ReleaseInfo = withContext(Dispatchers.IO) {
        val url = "https://api.github.com/repos/$repo/releases/latest"
        val connection = openHttpsConnectionFollowingRedirects(
            initialUrl = url,
            initialHeaders = mapOf(
                "Accept" to "application/vnd.github+json",
                "X-GitHub-Api-Version" to GITHUB_API_VERSION,
            ),
        )
        try {
            val code = connection.responseCode
            when {
                code in 200..299 -> {
                    val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    parseReleaseJson(body)
                }
                code == 403 || code == 429 -> throw GitHubReleaseException(
                    statusCode = code,
                    reason = UpdateErrorReason.RATE_LIMITED,
                    message = "GitHub API rate limit exceeded ($code)",
                )
                code == 404 -> throw GitHubReleaseException(
                    statusCode = code,
                    reason = UpdateErrorReason.NOT_FOUND,
                    message = "No published release found ($code)",
                )
                else -> throw GitHubReleaseException(
                    statusCode = code,
                    reason = UpdateErrorReason.NETWORK,
                    message = "Unexpected GitHub API status ($code)",
                )
            }
        } finally {
            connection.disconnect()
        }
    }

    override suspend fun downloadText(url: String): String = withContext(Dispatchers.IO) {
        val connection = openHttpsConnectionFollowingRedirects(initialUrl = url)
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw GitHubReleaseException(
                    statusCode = code,
                    reason = if (code == 404) UpdateErrorReason.NOT_FOUND else UpdateErrorReason.NETWORK,
                    message = "Failed to download text resource ($code)",
                )
            }
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    override suspend fun downloadFile(
        url: String,
        destination: File,
        expectedTotalBytes: Long,
        onProgress: suspend (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val connection = openHttpsConnectionFollowingRedirects(initialUrl = url)
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw GitHubReleaseException(
                    statusCode = code,
                    reason = UpdateErrorReason.NETWORK,
                    message = "Failed to download APK ($code)",
                )
            }
            val totalBytes = connection.contentLengthLong.takeIf { it > 0L } ?: expectedTotalBytes
            val buffer = ByteArray(BUFFER_SIZE)
            var downloadedBytes = 0L
            var lastReportedPercent = -1
            var lastReportedAtMs = 0L

            connection.inputStream.use { input ->
                destination.outputStream().use { output ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        val nowMs = System.currentTimeMillis()
                        val percent = if (totalBytes > 0L) ((downloadedBytes * 100L) / totalBytes).toInt() else -1
                        if (percent != lastReportedPercent || (nowMs - lastReportedAtMs) >= PROGRESS_THROTTLE_MS) {
                            lastReportedPercent = percent
                            lastReportedAtMs = nowMs
                            onProgress(downloadedBytes, totalBytes)
                        }
                    }
                    output.flush()
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    internal fun parseReleaseJson(jsonBody: String): ReleaseInfo {
        try {
            val root = JSONObject(jsonBody)
            val tagName = root.optString("tag_name").trim()
            if (tagName.isEmpty()) {
                throw GitHubReleaseException(
                    statusCode = null,
                    reason = UpdateErrorReason.INVALID_RESPONSE,
                    message = "Missing tag_name in release JSON",
                )
            }

            val releaseNotes = root.optString("body", "")
            val htmlUrl = root.optString("html_url", "")
            val assets = root.optJSONArray("assets") ?: throw GitHubReleaseException(
                statusCode = null,
                reason = UpdateErrorReason.INVALID_RESPONSE,
                message = "Missing assets in release JSON",
            )

            var preferredApk: Triple<String, String, Long>? = null
            var fallbackApk: Triple<String, String, Long>? = null
            var checksumUrl: String? = null

            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name").trim()
                val downloadUrl = asset.optString("browser_download_url").trim()
                val size = asset.optLong("size", 0L)

                if (!downloadUrl.startsWith("https://", ignoreCase = true)) continue

                when {
                    name.equals("checksum.txt", ignoreCase = true) -> {
                        checksumUrl = downloadUrl
                    }
                    name.startsWith("cheguei-v", ignoreCase = true) && name.endsWith(".apk", ignoreCase = true) -> {
                        preferredApk = Triple(name, downloadUrl, size)
                    }
                    name.endsWith(".apk", ignoreCase = true) && fallbackApk == null -> {
                        fallbackApk = Triple(name, downloadUrl, size)
                    }
                }
            }

            val apkAsset = preferredApk ?: fallbackApk ?: throw GitHubReleaseException(
                statusCode = null,
                reason = UpdateErrorReason.INVALID_RESPONSE,
                message = "No HTTPS APK asset found in release",
            )

            val resolvedChecksumUrl = checksumUrl ?: throw GitHubReleaseException(
                statusCode = null,
                reason = UpdateErrorReason.INVALID_RESPONSE,
                message = "No HTTPS checksum.txt asset found in release",
            )

            return ReleaseInfo(
                tagName = tagName,
                apkDownloadUrl = apkAsset.second,
                apkFileName = apkAsset.first,
                apkSizeBytes = apkAsset.third,
                checksumDownloadUrl = resolvedChecksumUrl,
                releaseNotes = releaseNotes,
                htmlUrl = htmlUrl,
            )
        } catch (e: GitHubReleaseException) {
            throw e
        } catch (e: JSONException) {
            throw GitHubReleaseException(
                statusCode = null,
                reason = UpdateErrorReason.INVALID_RESPONSE,
                message = "Invalid release JSON",
                cause = e,
            )
        }
    }

    private fun openHttpsConnectionFollowingRedirects(
        initialUrl: String,
        initialHeaders: Map<String, String> = emptyMap(),
    ): HttpsURLConnection {
        var currentUrl = initialUrl
        var headers = initialHeaders

        for (redirectCount in 0..MAX_REDIRECTS) {
            if (!currentUrl.startsWith("https://", ignoreCase = true)) {
                throw IOException("Rejected non-HTTPS URL: $currentUrl")
            }

            val connection = (URL(currentUrl).openConnection() as? HttpsURLConnection)
                ?: throw IOException("Expected HTTPS connection for $currentUrl")

            connection.instanceFollowRedirects = false
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("User-Agent", "Cheguei-Android/${BuildConfig.VERSION_NAME}")
            headers.forEach { (key, value) ->
                connection.setRequestProperty(key, value)
            }

            val code = connection.responseCode
            if (code in REDIRECT_STATUS_CODES) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("Redirect response ($code) missing Location header")
                }
                val resolvedUrl = URL(URL(currentUrl), location).toString()
                if (!resolvedUrl.startsWith("https://", ignoreCase = true)) {
                    throw IOException("Rejected non-HTTPS redirect: $resolvedUrl")
                }
                currentUrl = resolvedUrl
                headers = emptyMap()
                continue
            }

            return connection
        }

        throw IOException("Exceeded maximum redirects ($MAX_REDIRECTS)")
    }

    companion object {
        private const val TIMEOUT_MS = 10_000
        private const val MAX_REDIRECTS = 5
        private const val BUFFER_SIZE = 8192
        private const val PROGRESS_THROTTLE_MS = 100L
        private const val GITHUB_API_VERSION = "2022-11-28"
        private val REDIRECT_STATUS_CODES = setOf(301, 302, 303, 307, 308)
    }
}
