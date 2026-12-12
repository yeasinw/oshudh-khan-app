package com.yeasinx.oshudhkhan.update

import java.io.IOException
import java.net.URI
import org.junit.Assert.*
import org.junit.Test

class ReleasePolicyTest {
    private val digest = "a".repeat(64)

    @Test
    fun comparesVersionsNumericallyAndRejectsUnstableNames() {
        assertTrue(version("1.0.10") > version("1.0.9"))
        assertTrue(version("2.0.1") > version("1.99.900"))
        assertNull(AppVersion.parse("1.0.12-rc.1"))
        assertNull(AppVersion.parse("1.00.12"))
        assertNull(AppVersion.parse("1.0.99999999999"))
    }

    @Test
    fun onlyNewerStableReleasesAreUpdates() {
        assertNull(parseRelease(json(), version("1.0.12")))
        assertNull(parseRelease(json(), version("1.0.13")))
        assertNull(parseRelease(json().replace("\"draft\": false", "\"draft\": true"), version("1.0.11")))
        assertNull(parseRelease(json().replace("\"prerelease\": false", "\"prerelease\": true"), version("1.0.11")))
        val candidate = parseRelease(json(), version("1.0.11"))!!
        assertEquals(version("1.0.12"), candidate.version)
        assertEquals(18000000L, candidate.size)
        assertEquals(digest, candidate.sha256)
    }

    @Test
    fun rejectsWrongAssetOriginMissingDigestUnpublishedAssetAndInvalidSize() {
        val installed = version("1.0.11")
        listOf(
            json().replace("github.com/yeasinw", "updates.invalid/yeasinw"),
            json().replace("sha256:$digest", "no digest"),
            json().replace("OshudhKhan-v1.0.12.apk", "debug.apk"),
            json().replace("uploaded", "new"),
            json().replace("18000000", "1800000000"),
            "not json"
        ).forEach { bad -> assertThrows(IOException::class.java) { parseRelease(bad, installed) } }
    }

    @Test
    fun followsOnlyHttpsGitHubAssetRedirects() {
        assertTrue(isAllowedAssetRedirect(URI.create("https://release-assets.githubusercontent.com/file?q=a")))
        assertFalse(isAllowedAssetRedirect(URI.create("http://release-assets.githubusercontent.com/file")))
        assertFalse(isAllowedAssetRedirect(URI.create("https://release-assets.githubusercontent.com@elsewhere.invalid/file")))
        assertFalse(isAllowedAssetRedirect(URI.create("https://release-assets.githubusercontent.com.elsewhere.invalid/file")))
        assertFalse(isAllowedAssetRedirect(URI.create("https://release-assets.githubusercontent.com:444/file")))
    }

    @Test
    fun laterHidesOnlyTheChosenRelease() {
        val previous = AppRelease(version("1.0.11"), 20L, digest)
        val current = AppRelease(version("1.0.12"), 20L, digest)
        assertTrue(canShowUpdateBanner(current, emptySet()))
        assertTrue(canShowUpdateBanner(current, setOf("1.0.11")))
        assertFalse(canShowUpdateBanner(current, setOf("1.0.11", "1.0.12")))
        assertFalse(canShowUpdateBanner(previous, setOf("1.0.11", "1.0.12")))
        assertFalse(canShowUpdateBanner(null, emptySet()))
    }

    @Test
    fun rejectsTamperedTruncatedOrWronglySignedApks() {
        val release = AppRelease(version("1.0.12"), 42L, digest)
        assertTrue(release.matchesFile(42, digest))
        assertFalse(release.matchesFile(41, digest))
        assertFalse(release.matchesFile(42, "b".repeat(64)))

        val current = ApkIdentity("com.yeasinx.oshudhkhan", "1.0.11", 11, setOf("official"))
        val newer = current.copy(versionName = "1.0.12", versionCode = 12)
        assertTrue(isMatchingUpgrade(current, newer, release.version))
        assertFalse(isMatchingUpgrade(current, newer.copy(packageName = "other.app"), release.version))
        assertFalse(isMatchingUpgrade(current, newer.copy(versionCode = 11), release.version))
        assertFalse(isMatchingUpgrade(current, newer.copy(versionName = "1.0.13"), release.version))
        assertFalse(isMatchingUpgrade(current, newer.copy(signers = setOf("different")), release.version))
        assertFalse(isMatchingUpgrade(current.copy(signers = emptySet()), newer.copy(signers = emptySet()), release.version))
    }

    private fun version(value: String) = requireNotNull(AppVersion.parse(value))

    private fun json() = """
        {
          "tag_name": "v1.0.12",
          "draft": false,
          "prerelease": false,
          "assets": [{
            "name": "OshudhKhan-v1.0.12.apk",
            "state": "uploaded",
            "browser_download_url": "https://github.com/yeasinw/oshudh-khan-app/releases/download/v1.0.12/OshudhKhan-v1.0.12.apk",
            "size": 18000000,
            "digest": "sha256:$digest"
          }]
        }
    """.trimIndent()
}
