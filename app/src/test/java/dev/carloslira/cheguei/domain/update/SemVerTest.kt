package dev.carloslira.cheguei.domain.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SemVerTest {

    @Test
    fun `parse handles leading v, build metadata, and prerelease suffixes`() {
        assertEquals(SemVer(1, 2, 3), SemVer.parse("v1.2.3"))
        assertEquals(SemVer(1, 2, 3), SemVer.parse("V1.2.3"))
        assertEquals(SemVer(1, 0, 0), SemVer.parse("1.0.0-debug"))
        assertEquals(SemVer(2, 0, 1), SemVer.parse("v2.0.1+42"))
        assertEquals(SemVer(3, 4, 5), SemVer.parse("  v3.4.5-rc.1+build.9  "))
    }

    @Test
    fun `parse returns null for invalid version strings`() {
        assertNull(SemVer.parse(""))
        assertNull(SemVer.parse("   "))
        assertNull(SemVer.parse("1.2"))
        assertNull(SemVer.parse("1.2.3.4"))
        assertNull(SemVer.parse("v1.a.3"))
        assertNull(SemVer.parse("v-1.0.0"))
        assertNull(SemVer.parse("latest"))
    }

    @Test
    fun `isNewer compares major, minor, patch numerically`() {
        assertTrue(SemVer.isNewer(remoteTag = "v1.1.0", currentVersion = "1.0.0"))
        assertTrue(SemVer.isNewer(remoteTag = "v1.0.10", currentVersion = "v1.0.2"))
        assertTrue(SemVer.isNewer(remoteTag = "v2.0.0", currentVersion = "1.9.99"))

        assertFalse(SemVer.isNewer(remoteTag = "v1.0.0", currentVersion = "1.0.0-debug"))
        assertFalse(SemVer.isNewer(remoteTag = "v1.0.0", currentVersion = "1.0.0"))
        assertFalse(SemVer.isNewer(remoteTag = "v0.9.9", currentVersion = "1.0.0"))
        assertFalse(SemVer.isNewer(remoteTag = "invalid", currentVersion = "1.0.0"))
        assertFalse(SemVer.isNewer(remoteTag = "v1.1.0", currentVersion = "invalid"))
    }
}
