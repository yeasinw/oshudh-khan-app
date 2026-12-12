package com.yeasinx.oshudhkhan.update

import com.google.gson.JsonParser
import java.io.IOException
import java.net.URI

private const val RELEASE_ORIGIN = "https://github.com/yeasinw/oshudh-khan-app/releases"
internal const val RELEASE_PAGE = RELEASE_ORIGIN + "/latest"
internal const val RELEASE_API = "https://api.github.com/repos/yeasinw/oshudh-khan-app/releases/latest"
private const val MAX_APK_BYTES = 150L * 1024 * 1024
private val hashPattern = Regex("sha256:([0-9a-fA-F]{64})")
private val versionPattern = Regex("(0|[1-9][0-9]{0,8})\\.(0|[1-9][0-9]{0,8})\\.(0|[1-9][0-9]{0,8})")

internal data class AppVersion(val major: Int, val minor: Int, val patch: Int) : Comparable<AppVersion> {
    override fun compareTo(other: AppVersion) = compareValuesBy(this, other, { it.major }, { it.minor }, { it.patch })
    override fun toString() = "$major.$minor.$patch"

    companion object {
        fun parse(value: String?): AppVersion? {
            val parts = value?.let(versionPattern::matchEntire)?.groupValues ?: return null
            return AppVersion(parts[1].toInt(), parts[2].toInt(), parts[3].toInt())
        }
    }
}

internal data class AppRelease(val version: AppVersion, val size: Long, val sha256: String) {
    val assetName get() = "OshudhKhan-v$version.apk"
    val url get() = "$RELEASE_ORIGIN/download/v$version/$assetName"
}

internal fun parseRelease(raw: String, installed: AppVersion): AppRelease? {
    try {
        val release = JsonParser.parseString(raw).asJsonObject
        if (release.get("draft").asBoolean || release.get("prerelease").asBoolean) return null
        val version = AppVersion.parse(release.get("tag_name").asString.removePrefix("v"))
            ?: throw IOException("Unexpected release version")
        if (version <= installed) return null
        val name = "OshudhKhan-v$version.apk"
        val asset = release.getAsJsonArray("assets").singleOrNull { it.asJsonObject.get("name").asString == name }
            ?.asJsonObject ?: throw IOException("The release APK is not available")
        val hash = hashPattern.matchEntire(asset.get("digest").asString)?.groupValues?.get(1)?.lowercase()
            ?: throw IOException("The release APK does not have a SHA-256 digest")
        val expected = AppRelease(version, asset.get("size").asLong, hash)
        if (asset.get("state").asString != "uploaded" || asset.get("browser_download_url").asString != expected.url ||
            expected.size !in 1..MAX_APK_BYTES
        ) throw IOException("Unexpected release APK metadata")
        return expected
    } catch (e: RuntimeException) {
        throw IOException("Invalid GitHub release response", e)
    }
}

internal fun canShowUpdateBanner(release: AppRelease?, dismissed: Set<String>): Boolean =
    release != null && release.version.toString() !in dismissed

internal fun isAllowedAssetRedirect(uri: URI): Boolean =
    uri.scheme == "https" && uri.userInfo == null && (uri.port == -1 || uri.port == 443) &&
        uri.host in setOf("release-assets.githubusercontent.com", "objects.githubusercontent.com", "github-releases.githubusercontent.com")

internal data class ApkIdentity(
    val packageName: String,
    val versionName: String?,
    val versionCode: Long,
    val signers: Set<String>
)

internal fun isMatchingUpgrade(current: ApkIdentity, candidate: ApkIdentity, expected: AppVersion): Boolean =
    candidate.packageName == current.packageName &&
        candidate.versionName == expected.toString() &&
        candidate.versionCode > current.versionCode &&
        current.signers.isNotEmpty() && candidate.signers == current.signers

internal fun AppRelease.matchesFile(bytes: Long, fileSha256: String): Boolean =
    size == bytes && sha256 == fileSha256
