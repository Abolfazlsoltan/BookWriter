package com.abolfazl.bookwriter.update

import android.app.Activity
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val version: String,
    val downloadUrl: String,
    val releasePage: String
)

object GithubUpdater {
    private const val RELEASE_API =
        "https://api.github.com/repos/Abolfazlsoltan/BookWriter/releases/latest"

    fun checkForUpdate(currentVersion: String): UpdateInfo? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(RELEASE_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "BookWriter-Android")
            }
            if (connection.responseCode !in 200..299) return null
            val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val latest = json.optString("tag_name").removePrefix("v").trim()
            if (latest.isBlank() || compareVersions(latest, currentVersion.removeSuffix("-debug")) <= 0) return null
            val assets = json.optJSONArray("assets") ?: return null
            var apkUrl: String? = null
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url")
                    if (!apkUrl.isNullOrBlank()) break
                }
            }
            val url = apkUrl ?: return null
            UpdateInfo(latest, url, json.optString("html_url"))
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun compareVersions(left: String, right: String): Int {
        val a = left.split('.', '-', '+').map { it.toIntOrNull() ?: 0 }
        val b = right.split('.', '-', '+').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    fun downloadAndInstall(activity: Activity, update: UpdateInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !activity.packageManager.canRequestPackageInstalls()
        ) {
            Toast.makeText(activity, "برای نصب به‌روزرسانی، اجازهٔ نصب این برنامه را در صفحهٔ بعد فعال کنید.", Toast.LENGTH_LONG).show()
            activity.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${activity.packageName}"))
            )
            return
        }

        try {
            val fileName = "BookWriter-${update.version}.apk"
            val request = DownloadManager.Request(Uri.parse(update.downloadUrl))
                .setTitle("به‌روزرسانی BookWriter")
                .setDescription("در حال دریافت نسخهٔ ${update.version}")
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalFilesDir(activity, Environment.DIRECTORY_DOWNLOADS, fileName)

            val manager = activity.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val downloadId = manager.enqueue(request)
            val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    if (intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) != downloadId) return
                    try {
                        val query = DownloadManager.Query().setFilterById(downloadId)
                        val cursor: Cursor = manager.query(query)
                        val successful = cursor.use {
                            it.moveToFirst() &&
                                it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) ==
                                DownloadManager.STATUS_SUCCESSFUL
                        }
                        if (!successful) {
                            Toast.makeText(activity, "دریافت فایل به‌روزرسانی ناموفق بود.", Toast.LENGTH_LONG).show()
                            return
                        }
                        val file = File(activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), fileName)
                        val contentUri = FileProvider.getUriForFile(
                            activity, "${activity.packageName}.files", file
                        )
                        val installIntent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(contentUri, "application/vnd.android.package-archive")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        activity.startActivity(installIntent)
                    } catch (_: Exception) {
                        Toast.makeText(activity, "بازکردن نصب‌کنندهٔ اندروید ممکن نشد.", Toast.LENGTH_LONG).show()
                    } finally {
                        try { activity.unregisterReceiver(this) } catch (_: Exception) { }
                    }
                }
            }
            ContextCompat.registerReceiver(activity, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            Toast.makeText(activity, "دانلود به‌روزرسانی آغاز شد.", Toast.LENGTH_LONG).show()
        } catch (_: Exception) {
            Toast.makeText(activity, "شروع دانلود به‌روزرسانی ممکن نشد.", Toast.LENGTH_LONG).show()
        }
    }
}
