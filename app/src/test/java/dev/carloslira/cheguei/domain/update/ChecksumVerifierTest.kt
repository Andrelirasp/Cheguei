package dev.carloslira.cheguei.domain.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.security.MessageDigest

class ChecksumVerifierTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `extractExpectedSha256 parses sha256sum format and normalizes to lowercase`() {
        val upperHex = "A".repeat(64)
        val content = "$upperHex  cheguei-v1.1.0.apk\n"

        assertEquals(
            "a".repeat(64),
            ChecksumVerifier.extractExpectedSha256(content, "cheguei-v1.1.0.apk"),
        )
    }

    @Test
    fun `extractExpectedSha256 prefers matching filename when multiple lines exist`() {
        val hashA = "1".repeat(64)
        val hashB = "2".repeat(64)
        val content = """
            $hashA  other-file.zip
            $hashB *dist/cheguei-v1.2.0.apk
        """.trimIndent()

        assertEquals(hashB, ChecksumVerifier.extractExpectedSha256(content, "cheguei-v1.2.0.apk"))
        assertNull(ChecksumVerifier.extractExpectedSha256(content, "missing.apk"))
    }

    @Test
    fun `extractExpectedSha256 supports raw 64-hex string and rejects malformed content`() {
        val rawHex = "0123456789abcdef".repeat(4)
        assertEquals(rawHex, ChecksumVerifier.extractExpectedSha256("  $rawHex  ", "cheguei-v1.0.0.apk"))

        assertNull(ChecksumVerifier.extractExpectedSha256("", "cheguei-v1.0.0.apk"))
        assertNull(ChecksumVerifier.extractExpectedSha256("not-a-hash  cheguei.apk", "cheguei.apk"))
        assertNull(ChecksumVerifier.extractExpectedSha256("abc123", "cheguei.apk"))
    }

    @Test
    fun `verifySha256 returns true on matching file and false on mismatch or invalid hash`() {
        val payload = "cheguei-apk-binary-payload-for-test".toByteArray()
        val file = tempFolder.newFile("cheguei-update.apk").apply {
            writeBytes(payload)
        }
        val expectedHex = MessageDigest.getInstance("SHA-256")
            .digest(payload)
            .joinToString("") { "%02x".format(it) }

        assertTrue(ChecksumVerifier.verifySha256(file, expectedHex))
        assertTrue(ChecksumVerifier.verifySha256(file, expectedHex.uppercase()))
        assertFalse(ChecksumVerifier.verifySha256(file, "0".repeat(64)))
        assertFalse(ChecksumVerifier.verifySha256(file, "short"))
        assertFalse(ChecksumVerifier.verifySha256(file, null))
        assertFalse(ChecksumVerifier.verifySha256(tempFolder.newFolder("dir"), expectedHex))
    }
}
