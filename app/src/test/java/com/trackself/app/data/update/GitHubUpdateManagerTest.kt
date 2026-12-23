package com.trackself.app.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubUpdateManagerTest {

    @Test
    fun semVerParsesValidTagsAndStripsPrefixesAndSuffixes() {
        assertEquals(SemVer(1, 0, 0), SemVer.parse("1.0.0"))
        assertEquals(SemVer(1, 2, 3), SemVer.parse("v1.2.3"))
        assertEquals(SemVer(2, 1, 0), SemVer.parse("V2.1"))
        assertEquals(SemVer(1, 0, 0), SemVer.parse("1.0.0-debug"))
        assertEquals(SemVer(1, 4, 2), SemVer.parse("v1.4.2+build42"))
        assertEquals(SemVer(1, 0, 2), SemVer.parse("v.1.0.2"))
        assertEquals(SemVer(1, 1, 0), SemVer.parse("  v. 1.1.0 "))
        assertEquals(SemVer(1, 0, 2), SemVer.parse("vv.1.0.2"))
        assertEquals(SemVer(1, 1, 0), SemVer.parse("V.v 1.1.0-beta.1"))
        assertNull(SemVer.parse(""))
        assertNull(SemVer.parse("v."))
        assertNull(SemVer.parse("   "))
        assertNull(SemVer.parse("invalid"))
        assertNull(SemVer.parse("1"))
        assertNull(SemVer.parse("1.2.3.4"))
    }

    @Test
    fun normalizeReleaseTag_handlesCommonGitHubTagTypos() {
        assertEquals("1.0.2", normalizeReleaseTag("v1.0.2"))
        assertEquals("1.0.2", normalizeReleaseTag("V1.0.2"))
        assertEquals("1.0.2", normalizeReleaseTag("v.1.0.2"))
        assertEquals("1.1.0", normalizeReleaseTag("  v. 1.1.0 "))
        assertEquals("1.1.0", normalizeReleaseTag("vv1.1.0"))
        assertEquals("1.0.1", normalizeReleaseTag("1.0.1"))
        assertEquals("1.1.0-beta.1", normalizeReleaseTag("v1.1.0-beta.1"))
        assertEquals("1.1.0-beta.1", normalizeReleaseTag("v.1.1.0-beta.1"))
        assertEquals("1.4.2+build42", normalizeReleaseTag("V.1.4.2+build42"))
        assertEquals("", normalizeReleaseTag(""))
        assertEquals("", normalizeReleaseTag("v."))
        assertEquals("", normalizeReleaseTag("   .. V "))
        assertEquals("version-1.0", normalizeReleaseTag("version-1.0"))
    }

    @Test
    fun semVerComparesCandidateAgainstCurrentVersion() {
        assertTrue(SemVer.isNewerVersion("1.0.0", "1.0.1"))
        assertTrue(SemVer.isNewerVersion("1.0.0", "v1.0.1"))
        assertFalse(SemVer.isNewerVersion("1.0.1", "v1.0.1"))
        assertFalse(SemVer.isNewerVersion("1.0.1-debug", "v1.0.1"))
        assertTrue(SemVer.isNewerVersion("1.0.1", "1.0.2"))
        assertTrue(SemVer.isNewerVersion("1.0.1", "v1.1.0"))
        assertTrue(SemVer.isNewerVersion("1.0.0-debug", "v1.1.0"))
        assertTrue(SemVer.isNewerVersion("1.9.9", "2.0.0"))
        assertFalse(SemVer.isNewerVersion("1.0.0", "1.0.0"))
        assertFalse(SemVer.isNewerVersion("1.0.0-debug", "v1.0.0"))
        assertFalse(SemVer.isNewerVersion("1.2.0", "1.1.9"))
        assertFalse(SemVer.isNewerVersion("1.0.0", "not-a-version"))
    }

    @Test
    fun isAllowedGitHubUrlEnforcesHttpsAndGitHubHosts() {
        assertTrue(isAllowedGitHubUrl("https://api.github.com/repos/mentzerson/TrackSelf/releases/latest"))
        assertTrue(isAllowedGitHubUrl("https://github.com/mentzerson/TrackSelf/releases/download/v1.1.0/app-release.apk"))
        assertTrue(isAllowedGitHubUrl("https://objects.githubusercontent.com/github-production-release-asset/123"))
        assertTrue(isAllowedGitHubUrl("https://release-assets.githubusercontent.com/foo/bar.apk"))

        assertFalse(isAllowedGitHubUrl("http://github.com/mentzerson/TrackSelf/releases"))
        assertFalse(isAllowedGitHubUrl("https://evil.example.com/github.com/app.apk"))
        assertFalse(isAllowedGitHubUrl("https://notgithub.com/app.apk"))
        assertFalse(isAllowedGitHubUrl(""))
    }

    @Test
    fun selectBestApkAssetPrefersSignedReleaseApk() {
        val debugAsset = ReleaseApkAsset(
            name = "app-debug.apk",
            downloadUrl = "https://github.com/mentzerson/TrackSelf/releases/download/v1.1.0/app-debug.apk",
            sizeBytes = 15_000_000L
        )
        val unsignedAsset = ReleaseApkAsset(
            name = "app-release-unsigned.apk",
            downloadUrl = "https://github.com/mentzerson/TrackSelf/releases/download/v1.1.0/app-release-unsigned.apk",
            sizeBytes = 3_000_000L
        )
        val releaseAsset = ReleaseApkAsset(
            name = "TrackSelf-v1.1.0-release.apk",
            downloadUrl = "https://github.com/mentzerson/TrackSelf/releases/download/v1.1.0/TrackSelf-v1.1.0-release.apk",
            sizeBytes = 3_100_000L
        )
        val nonApk = ReleaseApkAsset(
            name = "checksums.txt",
            downloadUrl = "https://github.com/mentzerson/TrackSelf/releases/download/v1.1.0/checksums.txt",
            sizeBytes = 128L
        )
        val untrustedApk = ReleaseApkAsset(
            name = "TrackSelf-release.apk",
            downloadUrl = "https://evil.example.com/TrackSelf-release.apk",
            sizeBytes = 3_100_000L
        )

        val chosen = selectBestApkAsset(listOf(debugAsset, unsignedAsset, nonApk, untrustedApk, releaseAsset))
        assertNotNull(chosen)
        assertEquals(releaseAsset, chosen)

        assertEquals(debugAsset, selectBestApkAsset(listOf(nonApk, debugAsset)))
        assertNull(selectBestApkAsset(listOf(nonApk, untrustedApk)))
    }

    /** Same behaviour as `JSONObject.NULL`, whose toString() is "null". */
    private object JsonNull {
        override fun toString() = "null"
    }

    @Test
    fun explicitJsonNullIsNeverRenderedAsText() {
        assertEquals("", cleanJsonString(JsonNull))
        assertEquals("", cleanJsonString(null))
        assertEquals("TrackSelf v1.1.0", cleanJsonString("  TrackSelf v1.1.0 "))
    }

    @Test
    fun autoCheckIsDueAfterTheCooldownOrAClockJump() {
        val now = 1_800_000_000_000L
        val cooldown = GitHubUpdateManager.AUTO_CHECK_COOLDOWN_MS
        assertTrue(isAutoCheckDue(lastCheckedAt = 0L, now = now))
        assertFalse(isAutoCheckDue(lastCheckedAt = now - 1L, now = now))
        assertFalse(isAutoCheckDue(lastCheckedAt = now, now = now))
        assertTrue(isAutoCheckDue(lastCheckedAt = now - cooldown, now = now))
        assertTrue(isAutoCheckDue(lastCheckedAt = now + 1L, now = now))
    }

    @Test
    fun changelogContainsInitialReleaseEntry() {
        assertTrue(AppChangelog.entries.isNotEmpty())
        assertEquals(listOf("1.1.0", "1.0.1", "1.0.0"), AppChangelog.entries.map { it.version })
        AppChangelog.entries.forEach { entry ->
            assertTrue(entry.version, entry.title.isNotBlank() && entry.date.isNotBlank())
            assertTrue(entry.version, entry.highlights.isNotEmpty() && entry.highlights.none { it.isBlank() })
        }
    }
}
