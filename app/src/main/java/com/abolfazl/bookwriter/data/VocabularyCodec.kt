package com.abolfazl.bookwriter.data

data class VocabularyEntry(
    val word: String,
    val meaning: String,
    val ipa: String = "",
    val example: String = "",
    val exampleTranslation: String = ""
) {
    fun toTextBlock(): TextBlock {
        val lines = buildList {
            add("معنی: $meaning")
            if (ipa.isNotBlank()) add("IPA: $ipa")
            if (example.isNotBlank()) add("مثال: $example")
            if (exampleTranslation.isNotBlank()) add("ترجمهٔ مثال: $exampleTranslation")
        }
        return TextBlock(title = word.trim(), body = lines.joinToString("\n"))
    }
}

object VocabularyCodec {
    /** Headerless TSV: word, Persian meaning, IPA, example, example translation. */
    fun parseTsv(source: String): List<VocabularyEntry> {
        val entries = mutableListOf<VocabularyEntry>()
        var firstContentRow = true
        source.replace("\r\n", "\n").replace('\r', '\n').lines().forEachIndexed { index, raw ->
            val line = raw.trimEnd()
            if (line.isBlank() || line.trimStart().startsWith("#")) return@forEachIndexed
            val columns = line.split('\t')
            if (columns.size < 2 || columns.size > 5) {
                throw IllegalArgumentException("ساختار خط ${index + 1} درست نیست؛ بین ۲ تا ۵ ستون لازم است.")
            }
            val values = columns.map { it.trim() }
            val word = values[0]
            val meaning = values[1]
            if (firstContentRow) {
                firstContentRow = false
                if (word.equals("word", true) && meaning.equals("meaning", true)) return@forEachIndexed
            }
            if (word.isBlank() || meaning.isBlank()) {
                throw IllegalArgumentException("در خط ${index + 1}، واژهٔ انگلیسی و معنی فارسی اجباری است.")
            }
            entries += VocabularyEntry(
                word = word,
                meaning = meaning,
                ipa = values.getOrElse(2) { "" },
                example = values.getOrElse(3) { "" },
                exampleTranslation = values.getOrElse(4) { "" }
            )
        }
        require(entries.isNotEmpty()) { "هیچ واژهٔ معتبری پیدا نشد." }
        return entries
    }

    fun exampleTemplate(): String = listOf(
        "apple\tسیب\t/ˈæp.əl/\tI eat an apple.\tمن یک سیب می‌خورم.",
        "borrow\tقرض گرفتن\t/ˈbɒr.əʊ/\tCan I borrow your pen?\tمی‌توانم خودکارت را قرض بگیرم؟"
    ).joinToString("\n")

    fun aiInstruction(): String = """
هر خط یک واژه باشد و ستون‌ها با Tab جدا شوند. سربرگ ننویس.
ترتیب ستون‌ها: واژه انگلیسی | معنی فارسی | IPA | مثال انگلیسی | ترجمه مثال.
فقط دو ستون اول اجباری‌اند؛ ستون‌های بعدی را در صورت نداشتن خالی بگذار.
هیچ توضیح یا شماره‌گذاری اضافه نکن.
نمونه:
${exampleTemplate()}
""".trim()
}
