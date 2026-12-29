package dev.carloslira.cheguei.domain.update

import java.io.File
import java.security.MessageDigest

/**
 * Parses sha256sum outputs and verifies downloaded APK files via streaming SHA-256.
 */
object ChecksumVerifier {

    private const val BUFFER_SIZE = 8192
    private val HEX_64_REGEX = Regex("^[0-9a-fA-F]{64}$")
    private val SHA256_LINE_REGEX = Regex("^([0-9a-fA-F]{64})\\s+\\*?(.+)$")

    fun extractExpectedSha256(content: String, expectedFileName: String? = null): String? {
        val lines = content.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .toList()

        if (lines.isEmpty()) return null

        val parsedEntries = lines.mapNotNull { line ->
            SHA256_LINE_REGEX.matchEntire(line)?.let { match ->
                match.groupValues[1].lowercase() to match.groupValues[2].trim()
            }
        }

        if (parsedEntries.isNotEmpty()) {
            if (expectedFileName != null) {
                val matched = parsedEntries.firstOrNull { (_, fileName) ->
                    fileName == expectedFileName || fileName.substringAfterLast('/') == expectedFileName
                }
                return matched?.first
            }
            return parsedEntries.first().first
        }

        if (lines.size == 1 && HEX_64_REGEX.matches(lines.first())) {
            return lines.first().lowercase()
        }

        return null
    }

    fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(BUFFER_SIZE)
        file.inputStream().use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString(separator = "") { byte ->
            "%02x".format(byte)
        }
    }

    fun verifySha256(file: File, expectedHex: String?): Boolean {
        val normalized = expectedHex?.trim()?.lowercase() ?: return false
        if (!HEX_64_REGEX.matches(normalized)) return false
        if (!file.exists() || !file.isFile) return false
        return computeSha256(file) == normalized
    }
}
