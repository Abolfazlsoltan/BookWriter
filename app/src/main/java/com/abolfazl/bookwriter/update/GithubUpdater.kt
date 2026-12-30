package com.abolfazl.bookwriter.update

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class UpdateInfo(
    val version: String,
    val downloadUrl: String,
    val releasePage: String,
    val sha256: String
)

object GithubUpdater {
    private const val RELEASE_API =
        "https://api.github.com/repos/Abolfazlsoltan/BookWriter/releases/latest"
    private const val MAX_APK_BYTES = 100L * 1024L * 1024L

    fun checkForUpdate(currentVersion: String): UpdateInfo? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(RELEASE_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 10000
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "BookWriter-Android")
            }
            if (connection.responseCode !in 200..299) return null

            val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) return null

            val tag = json.optString("tag_name").trim()
            val latest = tag.removePrefix("v")
            if (latest.isBlank() || compareVersions(latest, currentVersion.removeSuffix("-debug")) <= 0) {
                return null
            }

            val assets = json.optJSONArray("assets") ?: return null
            val expectedName = "BookWriter-$tag.apk"
            var downloadUrl: String? = null
            var digest: String? = null
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                if (asset.optString("name") == expectedName) {
                    downloadUrl = asset.optString("browser_download_url")
                    digest = asset.optString("digest").removePrefix("sha256:").lowercase()
                    break
                }
            }

            val url = downloadUrl ?: return null
            val checksum = digest ?: return null
            if (!url.startsWith("https://github.com/") ||
                !checksum.matches(Regex("[a-f0-9]{64}"))
            ) return null

            UpdateInfo(latest, url, json.optString("html_url"), checksum)
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    fun canInstallPackages(activity: Activity): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            activity.packageManager.canRequestPackageInstalls()

    fun installPermissionIntent(activity: Activity): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${activity.packageName}"))

    suspend fun downloadAndInstall(activity: Activity, update: UpdateInfo): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                require(update.downloadUrl.startsWith("https://github.com/")) {
                    "نشانی دریافت فایل امن نیست."
                }
                val connection = (URL(update.downloadUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15000
                    readTimeout = 30000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "BookWriter-Android")
                    setRequestProperty("Accept", "application/vnd.android.package-archive")
                }
                val apkFile = try {
                    if (connection.responseCode !in 200..299) error("سرور دریافت APK پاسخ معتبر نداد.")
                    val declaredLength = connection.contentLengthLong
                    if (declaredLength > MAX_APK_BYTES) error("حجم فایل از حد مجاز بیشتر است.")

                    val folder = File(
                        activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: activity.filesDir,
                        "updates"
                    )
                    if (!folder.exists() && !folder.mkdirs()) error("ساخت پوشهٔ دریافت ممکن نشد.")
                    val output = File(folder, "BookWriter-${update.version}.apk")
                    val temporary = File(folder, output.name + ".part")
                    connection.inputStream.use { input ->
                        temporary.outputStream().buffered().use { stream ->
                            val buffer = ByteArray(64 * 1024)
                            var total = 0L
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                total += count
                                if (total > MAX_APK_BYTES) error("حجم فایل از حد مجاز بیشتر شد.")
                                stream.write(buffer, 0, count)
                            }
                        }
                    }
                    if (declaredLength > 0 && temporary.length() != declaredLength) {
                        temporary.delete()
                        error("دریافت فایل کامل نشد.")
                    }
                    val actualHash = sha256(temporary)
                    if (!actualHash.equals(update.sha256, ignoreCase = true)) {
                        temporary.delete()
                        error("صحت فایل دریافتی تأیید نشد؛ نصب متوقف شد.")
                    }
                    if (output.exists()) output.delete()
                    if (!temporary.renameTo(output)) {
                        temporary.copyTo(output, overwrite = true)
                        temporary.delete()
                    }
                    output
                } finally {
                    connection.disconnect()
                }

                verifyPackageAndCertificate(activity, apkFile)
                withContext(Dispatchers.Main) {
                    val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.files", apkFile)
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "application/vnd.android.package-archive")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    activity.startActivity(intent)
                }
                Result.success(Unit)
            } catch (error: Exception) {
                Result.failure(error)
            }
        }

    @Suppress("DEPRECATION")
    private fun verifyPackageAndCertificate(activity: Activity, apk: File) {
        val flags = if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val archiveInfo = activity.packageManager.getPackageArchiveInfo(apk.absolutePath, flags)
            ?: error("فایل، یک بستهٔ معتبر اندروید نیست.")
        require(archiveInfo.packageName == activity.packageName) {
            "این APK متعلق به برنامهٔ BookWriter نیست."
        }

        val installedInfo = activity.packageManager.getPackageInfo(activity.packageName, flags)
        val installedVersion = if (Build.VERSION.SDK_INT >= 28) installedInfo.longVersionCode
            else installedInfo.versionCode.toLong()
        val archiveVersion = if (Build.VERSION.SDK_INT >= 28) archiveInfo.longVersionCode
            else archiveInfo.versionCode.toLong()
        require(archiveVersion > installedVersion) { "نسخهٔ دریافتی جدیدتر از نسخهٔ نصب‌شده نیست." }

        val installedCertificates = certificateDigests(installedInfo)
        val archiveCertificates = certificateDigests(archiveInfo)
        require(installedCertificates.isNotEmpty() && installedCertificates.any { it in archiveCertificates }) {
            "امضای APK با امضای نسخهٔ نصب‌شده یکسان نیست؛ نصب متوقف شد."
        }
    }

    private fun certificateDigests(info: PackageInfo): Set<String> {
        val signatures: List<Signature> = if (Build.VERSION.SDK_INT >= 28) {
            info.signingInfo?.apkContentsSigners?.toList().orEmpty()
        } else {
            @Suppress("DEPRECATION")
            info.signatures?.toList().orEmpty()
        }
        return signatures.map { signature ->
            MessageDigest.getInstance("SHA-256").digest(signature.toByteArray())
                .joinToString("") { byte -> "%02x".format(byte) }
        }.toSet()
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    }

    internal fun compareVersions(left: String, right: String): Int {
        fun parts(value: String): List<Int> =
            value.substringBefore('-').substringBefore('+').split('.').map { it.toIntOrNull() ?: 0 }
        val a = parts(left)
        val b = parts(right)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }
}
