package com.yeasinx.oshudhkhan.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.URI
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

private const val RESPONSE_LIMIT = 512 * 1024

internal class ReleaseClient(private val context: Context) {
    private val folder get() = File(context.cacheDir, "app-updates")

    @Suppress("DEPRECATION")
    private fun packageInfo() = context.packageManager.getPackageInfo(context.packageName, signingFlags)
    val installedVersion: AppVersion? by lazy { AppVersion.parse(packageInfo().versionName) }

    suspend fun latest(): String? = withContext(Dispatchers.IO) {
        val connection = connect(URI.create(RELEASE_API), "application/vnd.github+json")
        try {
            when (val code = connection.responseCode) {
                404 -> null // No public stable release.
                200 -> connection.inputStream.buffered().use { input ->
                    val output = ByteArrayOutputStream()
                    val bytes = ByteArray(8192)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(bytes)
                        if (read < 0) break
                        if (output.size() + read > RESPONSE_LIMIT) throw IOException("Release response too large")
                        output.write(bytes, 0, read)
                    }
                    output.toString(Charsets.UTF_8.name())
                }
                else -> throw IOException("Release check returned HTTP $code")
            }
        } finally {
            connection.disconnect()
        }
    }

    suspend fun download(release: AppRelease, onProgress: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        if (!folder.isDirectory && !folder.mkdirs()) throw IOException("Could not create APK cache")
        val partial = File.createTempFile("update-", ".part.apk", folder)
        try {
            val connection = openAsset(release)
            try {
                val responseSize = connection.getHeaderField("Content-Length")?.toLongOrNull()
                if (responseSize != null && responseSize != release.size) throw IOException("APK size did not match")
                val digest = MessageDigest.getInstance("SHA-256")
                var count = 0L
                var progress = 0
                connection.inputStream.buffered().use { input ->
                    partial.outputStream().buffered().use { output ->
                        val buffer = ByteArray(32768)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val bytes = input.read(buffer)
                            if (bytes < 0) break
                            count += bytes
                            if (count > release.size) throw IOException("APK exceeded the expected size")
                            digest.update(buffer, 0, bytes)
                            output.write(buffer, 0, bytes)
                            val percent = (count * 100 / release.size).toInt()
                            if (percent != progress) {
                                onProgress(percent)
                                progress = percent
                            }
                        }
                    }
                }
                if (!release.matchesFile(count, digest.digest().toHex())) {
                    throw IOException("APK failed the integrity check")
                }
            } finally {
                connection.disconnect()
            }
            currentCoroutineContext().ensureActive()
            verifyApk(partial, release)
            currentCoroutineContext().ensureActive()
            val apk = File(folder, release.assetName)
            if (!partial.renameTo(apk)) throw IOException("Could not save the update")
            apk
        } finally {
            partial.delete()
        }
    }

    suspend fun discardOldDownloads() = withContext(Dispatchers.IO) {
        // A downloaded file is only offered again while this app process holds its verified state.
        folder.listFiles()?.forEach { if (it.isFile) it.delete() }
    }

    private fun openAsset(release: AppRelease): HttpsURLConnection {
        var uri = URI.create(release.url)
        repeat(5) {
            val connection = connect(uri, "application/octet-stream")
            try {
                when (val code = connection.responseCode) {
                    200 -> return connection
                    301, 302, 303, 307, 308 -> {
                        val location = connection.getHeaderField("Location") ?: throw IOException("Missing APK location")
                        val redirect = uri.resolve(location)
                        if (!isAllowedAssetRedirect(redirect)) throw IOException("Unexpected APK download host")
                        uri = redirect
                    }
                    else -> throw IOException("APK download returned HTTP $code")
                }
            } catch (e: Exception) {
                connection.disconnect()
                throw e
            }
            connection.disconnect()
        }
        throw IOException("Too many APK redirects")
    }

    private fun connect(uri: URI, accept: String) = (uri.toURL().openConnection() as HttpsURLConnection).apply {
        instanceFollowRedirects = false
        connectTimeout = 10_000
        readTimeout = 15_000
        useCaches = false
        setRequestProperty("Accept", accept)
        setRequestProperty("Accept-Encoding", "identity")
        setRequestProperty("User-Agent", "OshudhKhan/Android")
    }

    @Suppress("DEPRECATION")
    private fun verifyApk(file: File, release: AppRelease) {
        val current = packageInfo()
        val apk = context.packageManager.getPackageArchiveInfo(file.absolutePath, signingFlags)
            ?: throw IOException("Not a readable APK")
        if (!isMatchingUpgrade(current.identity(), apk.identity(), release.version)) {
            throw IOException("The APK is not a signed update for this installation")
        }
    }

    private fun PackageInfo.identity() = ApkIdentity(packageName, versionName, code(), signers())

    @Suppress("DEPRECATION")
    private val signingFlags get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        PackageManager.GET_SIGNING_CERTIFICATES
    } else PackageManager.GET_SIGNATURES

    @Suppress("DEPRECATION")
    private fun PackageInfo.code() =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) longVersionCode else versionCode.toLong()

    @Suppress("DEPRECATION")
    private fun PackageInfo.signers() =
        (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) signingInfo?.apkContentsSigners else signatures)
            .orEmpty().map { it.toByteArray().toHex() }.toSet()

    private fun ByteArray.toHex() = joinToString("") { "%02x".format(it.toInt() and 0xff) }
}
