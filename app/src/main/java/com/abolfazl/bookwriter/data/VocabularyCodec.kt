package com.abolfazl.bookwriter.data

data class VocabularyEntry(
    val number: Int,
    val english: String,
    val ipa: String,
    val persianPronunciation: String,
    val persianMeaning: String,
    val example: String,
    val exampleTranslation: String
) {
    fun toTextBlock(): TextBlock {
        val cells = listOf(number.toString(), english, ipa, persianPronunciation, persianMeaning, example, exampleTranslation)
        val body = listOf(
            "شماره: " + number,
            "English: " + english,
            "IPA: " + ipa,
            "تلفظ فارسی: " + persianPronunciation,
            "معنی فارسی: " + persianMeaning,
            "Example: " + example,
            "معنی مثال: " + exampleTranslation
        ).joinToString("\n")
        return TextBlock(title = number.toString() + ". " + english, body = body, tableCells = cells)
    }
}

object VocabularyCodec {
    val headers = listOf("شماره", "English", "IPA", "تلفظ فارسی", "معنی فارسی", "Example", "معنی مثال")

    /** Strict seven-column TSV matching the supplied Word samples. Header row is mandatory. */
    fun parseTsv(source: String): List<VocabularyEntry> {
        val lines = source.replace("\r\n", "\n").replace('\r', '\n')
            .lines()
            .mapIndexed { index, raw -> index + 1 to raw }
            .filter { it.second.isNotBlank() }

        require(lines.isNotEmpty()) { "فایل خالی است." }

        val headerIndex = lines.indexOfFirst { (_, raw) ->
            raw.split('\t', ignoreCase = false, limit = 8).map { it.trim() } == headers
        }
        require(headerIndex in 0..1) {
            "سرستون‌های هفت‌گانهٔ نمونه پیدا نشدند. ترتیب لازم: " + headers.joinToString(" | ")
        }
        val headerLine = lines[headerIndex]
        val entries = mutableListOf<VocabularyEntry>()
        var expectedNumber = 1
        lines.drop(headerIndex + 1).forEach { (lineNumber, raw) ->
            val values = raw.split('\t', ignoreCase = false, limit = 8).map { it.trim() }
            require(values.size == 7) {
                "خط " + lineNumber + " باید دقیقاً ۷ ستون داشته باشد؛ هیچ ستونی را حذف نکن."
            }
            val missing = headers.indices.filter { values[it].isBlank() }.map { headers[it] }
            require(missing.isEmpty()) {
                "خط " + lineNumber + " ناقص است. این فیلدها اجباری‌اند: " + missing.joinToString("، ")
            }
            val number = values[0].toIntOrNull()
            require(number != null && number > 0) {
                "شمارهٔ خط " + lineNumber + " باید یک عدد صحیح مثبت باشد."
            }
            require(number == expectedNumber) {
                "شماره‌گذاری باید از ۱ شروع شود و پیوسته ادامه یابد؛ در خط " + lineNumber +
                    " عدد " + expectedNumber + " انتظار می‌رفت."
            }
            entries += VocabularyEntry(
                number = number,
                english = values[1],
                ipa = values[2],
                persianPronunciation = values[3],
                persianMeaning = values[4],
                example = values[5],
                exampleTranslation = values[6]
            )
            expectedNumber++
        }
        require(entries.isNotEmpty()) { "بعد از سرستون‌ها هیچ مدخل واژگانی وجود ندارد." }
        return entries
    }

    /** True when raw TSV text contains the exact sample header, optionally after a category title. */
    fun hasHeader(source: String): Boolean {
        val rows = source.replace("\r\n", "\n").replace('\r', '\n')
            .lines().filter { it.isNotBlank() }.take(2)
        return rows.any { it.split('\t', ignoreCase = false, limit = 8).map { cell -> cell.trim() } == headers }
    }

    /** Category heading used by the supplied Word files, when present before the header row. */
    fun categoryTitle(source: String): String? {
        val rows = source.replace("\r\n", "\n").replace('\r', '\n')
            .lines().filter { it.isNotBlank() }
        if (rows.size < 2) return null
        val headerAt = rows.indexOfFirst { it.split('\t', ignoreCase = false, limit = 8).map { cell -> cell.trim() } == headers }
        return if (headerAt == 1) rows.first().trim().takeIf { it.isNotBlank() } else null
    }

    fun exampleTemplate(): String = listOf(
        headers.joinToString("\t"),
        listOf("1", "mango", "/ˈmæŋɡoʊ/", "مَنگو", "انبه", "She peels the mango.", "او انبه را پوست می‌گیرد.").joinToString("\t"),
        listOf("2", "grapes", "/ɡreɪps/", "گرِیپس", "انگور", "She washes the grapes.", "او انگورها را می‌شوید.").joinToString("\t")
    ).joinToString("\n")

    fun aiInstruction(): String = """
هر واژه را دقیقاً در یک سطر TSV بنویس و ستون‌ها را با یک کاراکتر واقعی Tab جدا کن.
سطر اول باید دقیقاً همین سرستون‌ها و همین ترتیب را داشته باشد:
${headers.joinToString(" | ")}
هر هفت ستون برای تک‌تک واژه‌ها اجباری است؛ هیچ مقدار یا ستونی را خالی نگذار:
۱) شماره، ۲) متن انگلیسی، ۳) آوانگاری IPA، ۴) تلفظ فارسی، ۵) معنی فارسی،
۶) مثال کامل انگلیسی، ۷) ترجمهٔ فارسی همان مثال.
شماره‌گذاری را از ۱ آغاز کن و برای هر ردیف یکی افزایش بده.
فقط TSV خام خروجی بده؛ بدون توضیح، فهرست Markdown، جدول Markdown یا حصار کد.
قالب دقیق نمونه:
${exampleTemplate()}
""".trim()
}
