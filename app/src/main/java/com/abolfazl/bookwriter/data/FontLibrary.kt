package com.abolfazl.bookwriter.data

import android.content.Context
import android.graphics.Typeface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class DownloadableFont(
    val id: String,
    val name: String,
    val description: String,
    val url: String,
    val licenseUrl: String,
    val wordFamily: String
)

/**
 * Downloads open-licensed TrueType fonts to the app's private storage.
 * Font binaries are fetched only after the user explicitly chooses a font.
 */
object FontLibrary {
    val catalog = listOf(
        DownloadableFont(
            id = "vazirmatn",
            name = "Vazirmatn",
            description = "خوانا و مناسب متن فارسی و لاتین",
            url = "https://fonts.gstatic.com/s/vazirmatn/v16/Dxx78j6PP2D_kU2muijPEe1n2vVbfJRklWgzOReZ72DF_QY.ttf",
            licenseUrl = "https://raw.githubusercontent.com/google/fonts/main/ofl/vazirmatn/OFL.txt",
            wordFamily = "Vazirmatn"
        ),
        DownloadableFont(
            id = "noto-naskh-arabic",
            name = "Noto Naskh Arabic",
            description = "سبک نسخ؛ مناسب متن‌های طولانی فارسی و عربی",
            url = "https://raw.githubusercontent.com/google/fonts/main/ofl/notonaskharabic/NotoNaskhArabic%5Bwght%5D.ttf",
            licenseUrl = "https://raw.githubusercontent.com/google/fonts/main/ofl/notonaskharabic/OFL.txt",
            wordFamily = "Noto Naskh Arabic"
        ),
        DownloadableFont(
            id = "noto-sans-arabic",
            name = "Noto Sans Arabic",
            description = "سبک ساده و امروزی برای متن فارسی و عربی",
            url = "https://raw.githubusercontent.com/google/fonts/main/ofl/notosansarabic/NotoSansArabic%5Bwght%5D.ttf",
            licenseUrl = "https://raw.githubusercontent.com/google/fonts/main/ofl/notosansarabic/OFL.txt",
            wordFamily = "Noto Sans Arabic"
        ),
        DownloadableFont(
            id = "noto-kufi-arabic",
            name = "Noto Kufi Arabic",
            description = "ظاهر هندسی و مناسب عنوان‌ها",
            url = "https://raw.githubusercontent.com/google/fonts/main/ofl/notokufiarabic/NotoKufiArabic%5Bwght%5D.ttf",
            licenseUrl = "https://raw.githubusercontent.com/google/fonts/main/ofl/notokufiarabic/OFL.txt",
            wordFamily = "Noto Kufi Arabic"
        ),
        DownloadableFont(
            id = "roboto",
            name = "Roboto",
            description = "فونت رایج برای متن‌های لاتین",
            url = "https://raw.githubusercontent.com/google/fonts/main/ofl/roboto/Roboto%5Bwdth%2Cwght%5D.ttf",
            licenseUrl = "https://raw.githubusercontent.com/google/fonts/main/ofl/roboto/OFL.txt",
            wordFamily = "Roboto"
        )
    )

    private const val MAX_FONT_BYTES = 16L * 1024L * 1024L
    private const val MAX_LICENSE_BYTES = 128L * 1024L

    fun file(context: Context, id: String): File =
        File(File(context.filesDir, "fonts"), "$id.ttf")

    private fun licenseFile(context: Context, id: String): File =
        File(File(context.filesDir, "fonts"), "$id.OFL.txt")

    fun isDownloaded(context: Context, id: String): Boolean {
        val target = file(context, id)
        val license = licenseFile(context, id)
        return target.isFile && target.length() > 1024L && license.isFile && license.length() > 512L
    }

    fun typeface(context: Context, family: String): Typeface? {
        val id = family.removePrefix("font:")
        if (id == family || catalog.none { it.id == id }) return null
        val fontFile = file(context, id)
        if (!fontFile.isFile || fontFile.length() <= 1024L || !licenseFile(context, id).isFile) return null
        return try {
            Typeface.createFromFile(fontFile)
        } catch (_: Exception) {
            null
        }
    }

    fun wordFamily(family: String): String {
        val id = family.removePrefix("font:")
        return catalog.firstOrNull { it.id == id }?.wordFamily ?: when (family) {
            "Serif" -> "Times New Roman"
            "Monospace" -> "Courier New"
            else -> "Arial"
        }
    }

    suspend fun download(context: Context, id: String): File = withContext(Dispatchers.IO) {
        val font = catalog.firstOrNull { it.id == id }
            ?: error("این فونت در فهرست رسمی برنامه وجود ندارد.")
        val directory = File(context.filesDir, "fonts")
        if (!directory.exists() && !directory.mkdirs()) error("ساخت پوشهٔ فونت‌ها ناموفق بود.")
        val target = file(context, id)
        val temporary = File(directory, "$id.ttf.part")
        val licenseTarget = licenseFile(context, id)
        val temporaryLicense = File(directory, "$id.OFL.txt.part")
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(font.url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15000
                readTimeout = 45000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "BookWriter-Android")
                setRequestProperty("Accept", "font/ttf, application/octet-stream")
            }
            if (connection.responseCode !in 200..299) error("سرور فونت پاسخ معتبر نداد.")
            val declared = connection.contentLengthLong
            if (declared > MAX_FONT_BYTES) error("حجم فونت از حد مجاز بیشتر است.")
            connection.inputStream.use { input ->
                temporary.outputStream().buffered().use { output ->
                    val buffer = ByteArray(32 * 1024)
                    var total = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > MAX_FONT_BYTES) error("حجم فونت از حد مجاز بیشتر شد.")
                        output.write(buffer, 0, count)
                    }
                }
            }
            if (temporary.length() < 1024L) error("فایل فونت ناقص است.")
            val header = ByteArray(4)
            temporary.inputStream().use { input -> input.read(header) }
            val validHeader = header.contentEquals(byteArrayOf(0, 1, 0, 0)) ||
                header.contentEquals("OTTO".toByteArray()) ||
                header.contentEquals("ttcf".toByteArray())
            if (!validHeader) error("فایل دریافت‌شده، فونت TrueType معتبر نیست.")
            Typeface.createFromFile(temporary)

            var licenseConnection: HttpURLConnection? = null
            try {
                licenseConnection = (URL(font.licenseUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15000
                    readTimeout = 20000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "BookWriter-Android")
                    setRequestProperty("Accept", "text/plain")
                }
                if (licenseConnection.responseCode !in 200..299) error("دریافت مجوز فونت ناموفق بود.")
                val licenseLength = licenseConnection.contentLengthLong
                if (licenseLength > MAX_LICENSE_BYTES) error("حجم مجوز فونت غیرعادی است.")
                val licenseText = licenseConnection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                if (!licenseText.contains("SIL OPEN FONT LICENSE", ignoreCase = true) ||
                    !licenseText.contains("Version 1.1")
                ) error("متن مجوز فونت معتبر نیست.")
                temporaryLicense.writeText(licenseText, Charsets.UTF_8)
            } finally {
                licenseConnection?.disconnect()
            }

            if (target.exists()) target.delete()
            if (!temporary.renameTo(target)) {
                temporary.copyTo(target, overwrite = true)
                temporary.delete()
            }
            if (licenseTarget.exists()) licenseTarget.delete()
            if (!temporaryLicense.renameTo(licenseTarget)) {
                temporaryLicense.copyTo(licenseTarget, overwrite = true)
                temporaryLicense.delete()
            }
            target
        } catch (error: Exception) {
            temporary.delete()
            temporaryLicense.delete()
            throw error
        } finally {
            connection?.disconnect()
        }
    }
}
