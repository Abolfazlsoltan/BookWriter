package com.abolfazl.bookwriter.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.Normalizer
import java.util.UUID

data class TextBlock(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val body: String = "",
    val tableCells: List<String> = emptyList(),
    val fontFamily: String = "",
    val fontSize: Int = 0,
    val textColor: String = "",
    val alignment: String = "AUTO"
)

data class BookChapter(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "فصل جدید",
    val blocks: List<TextBlock> = emptyList()
)

data class BookDocument(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "کتاب بدون عنوان",
    val subtitle: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val chapters: List<BookChapter> = listOf(BookChapter(title = "فصل اول")),
    val showTitle: Boolean = true,
    val titleAlignment: String = "CENTER",
    val titleColor: String = "#1E2B2A",
    val showSubtitle: Boolean = true,
    val subtitleAlignment: String = "CENTER",
    val subtitleColor: String = "#687572",
    val showChapterTitles: Boolean = true,
    val chapterTitleAlignment: String = "START",
    val chapterTitleColor: String = "#285D56"
) {
    val blockCount: Int get() = chapters.sumOf { it.blocks.size }
    val wordCount: Int get() = chapters.sumOf { chapter ->
        chapter.blocks.sumOf { block ->
            if (block.tableCells.size == 7) 1
            else block.body.trim().split(Regex("\\s+")).count { it.isNotBlank() }
        }
    }
}

data class PrintSettings(
    val paper: String = "A4",
    val fontFamily: String = "Serif",
    val fontSize: Int = 12,
    val marginMm: Int = 18,
    val lineSpacing: Float = 1.25f,
    val direction: String = "RTL",
    val showPageNumbers: Boolean = true,
    val showChapterBreaks: Boolean = true,
    val textColor: String = "#232630",
    val tableStyle: String = "classic"
)

object BookStore {
    private const val FILE_NAME = "bookwriter-library.json"
    private const val SETTINGS_FILE = "bookwriter-print-settings.json"

    fun load(context: Context): List<BookDocument> {
        return try {
            val file = File(context.filesDir, FILE_NAME)
            if (!file.exists()) {
                emptyList()
            } else {
                val array = JSONObject(file.readText(Charsets.UTF_8)).optJSONArray("books") ?: JSONArray()
                buildList {
                    for (i in 0 until array.length()) {
                        val item = array.optJSONObject(i) ?: continue
                        add(item.toBook())
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun save(context: Context, books: List<BookDocument>) {
        try {
            val root = JSONObject()
                .put("schemaVersion", 1)
                .put("books", JSONArray().apply { books.forEach { put(it.toJson()) } })
            File(context.filesDir, FILE_NAME).writeText(root.toString(), Charsets.UTF_8)
        } catch (_: Exception) {
            // In-memory state remains available; a later save can retry.
        }
    }

    fun loadPrintSettings(context: Context): PrintSettings {
        return try {
            val file = File(context.filesDir, SETTINGS_FILE)
            if (!file.exists()) return PrintSettings()
            val json = JSONObject(file.readText(Charsets.UTF_8))
            PrintSettings(
                paper = json.optString("paper", "A4"),
                fontFamily = json.optString("fontFamily", "Serif"),
                fontSize = json.optInt("fontSize", 12).coerceIn(8, 30),
                marginMm = json.optInt("marginMm", 18).coerceIn(5, 40),
                lineSpacing = json.optDouble("lineSpacing", 1.25).toFloat().coerceIn(1f, 2.5f),
                direction = json.optString("direction", "RTL"),
                showPageNumbers = json.optBoolean("showPageNumbers", true),
                showChapterBreaks = json.optBoolean("showChapterBreaks", true),
                textColor = json.optString("textColor", "#232630"),
                tableStyle = json.optString("tableStyle", "classic")
            )
        } catch (_: Exception) {
            PrintSettings()
        }
    }

    fun savePrintSettings(context: Context, settings: PrintSettings) {
        try {
            val json = JSONObject()
                .put("paper", settings.paper)
                .put("fontFamily", settings.fontFamily)
                .put("fontSize", settings.fontSize)
                .put("marginMm", settings.marginMm)
                .put("lineSpacing", settings.lineSpacing.toDouble())
                .put("direction", settings.direction)
                .put("showPageNumbers", settings.showPageNumbers)
                .put("showChapterBreaks", settings.showChapterBreaks)
                .put("textColor", settings.textColor)
                .put("tableStyle", settings.tableStyle)
            File(context.filesDir, SETTINGS_FILE).writeText(json.toString(), Charsets.UTF_8)
        } catch (_: Exception) {
            // Keep the active settings in memory if the local write fails.
        }
    }

    private fun BookDocument.toJson() = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("subtitle", subtitle)
        put("updatedAt", updatedAt)
        put("showTitle", showTitle)
        put("titleAlignment", titleAlignment)
        put("titleColor", titleColor)
        put("showSubtitle", showSubtitle)
        put("subtitleAlignment", subtitleAlignment)
        put("subtitleColor", subtitleColor)
        put("showChapterTitles", showChapterTitles)
        put("chapterTitleAlignment", chapterTitleAlignment)
        put("chapterTitleColor", chapterTitleColor)
        put("chapters", JSONArray().apply {
            chapters.forEach { chapter ->
                put(JSONObject().apply {
                    put("id", chapter.id)
                    put("title", chapter.title)
                    put("blocks", JSONArray().apply {
                        chapter.blocks.forEach { block ->
                            put(JSONObject().apply {
                                put("id", block.id)
                                put("title", block.title)
                                put("body", block.body)
                                put("tableCells", JSONArray().apply { block.tableCells.forEach { put(it) } })
                                put("fontFamily", block.fontFamily)
                                put("fontSize", block.fontSize)
                                put("textColor", block.textColor)
                                put("alignment", block.alignment)
                            })
                        }
                    })
                })
            }
        })
    }

    private fun JSONObject.toBook(): BookDocument {
        val chapterJson = optJSONArray("chapters") ?: JSONArray()
        val chapters = buildList {
            for (i in 0 until chapterJson.length()) {
                val chapter = chapterJson.optJSONObject(i) ?: continue
                val blockJson = chapter.optJSONArray("blocks") ?: JSONArray()
                val blocks = buildList {
                    for (j in 0 until blockJson.length()) {
                        val block = blockJson.optJSONObject(j) ?: continue
                        add(
                            TextBlock(
                                id = block.optString("id", UUID.randomUUID().toString()),
                                title = block.optString("title"),
                                body = block.optString("body"),
                                tableCells = block.optJSONArray("tableCells")?.let { cells ->
                                    buildList {
                                        for (cellIndex in 0 until cells.length()) add(cells.optString(cellIndex))
                                    }
                                } ?: emptyList(),
                                fontFamily = block.optString("fontFamily", ""),
                                fontSize = block.optInt("fontSize", 0).coerceIn(0, 72),
                                textColor = block.optString("textColor", "#232630"),
                                alignment = block.optString("alignment", "AUTO")
                            )
                        )
                    }
                }
                add(
                    BookChapter(
                        id = chapter.optString("id", UUID.randomUUID().toString()),
                        title = chapter.optString("title", "فصل"),
                        blocks = blocks
                    )
                )
            }
        }
        return BookDocument(
            id = optString("id", UUID.randomUUID().toString()),
            title = optString("title", "کتاب"),
            subtitle = optString("subtitle"),
            updatedAt = optLong("updatedAt", System.currentTimeMillis()),
            chapters = chapters.ifEmpty { listOf(BookChapter(title = "فصل اول")) },
            showTitle = optBoolean("showTitle", true),
            titleAlignment = optString("titleAlignment", "CENTER"),
            titleColor = optString("titleColor", "#1E2B2A"),
            showSubtitle = optBoolean("showSubtitle", true),
            subtitleAlignment = optString("subtitleAlignment", "CENTER"),
            subtitleColor = optString("subtitleColor", "#687572"),
            showChapterTitles = optBoolean("showChapterTitles", true),
            chapterTitleAlignment = optString("chapterTitleAlignment", "START"),
            chapterTitleColor = optString("chapterTitleColor", "#285D56")
        )
    }
}

object BookOperations {
    /**
     * Appends a vocabulary batch and owns its serial numbers.
     * Existing vocabulary rows are renumbered in their current chapter order first.
     * Numbers generated by an AI batch are never trusted as final book numbering.
     */
    fun appendVocabularyEntries(chapter: BookChapter, entries: List<VocabularyEntry>): BookChapter {
        var nextNumber = 1
        val normalizedExisting = chapter.blocks.map { block ->
            if (block.tableCells.size != 7) {
                block
            } else {
                val cells = block.tableCells
                val normalized = VocabularyEntry(
                    number = nextNumber,
                    english = cells[1],
                    ipa = cells[2],
                    persianPronunciation = cells[3],
                    persianMeaning = cells[4],
                    example = cells[5],
                    exampleTranslation = cells[6]
                ).toTextBlock().copy(id = block.id)
                nextNumber++
                normalized
            }
        }
        val appended = entries.map { entry ->
            entry.copy(number = nextNumber++).toTextBlock()
        }
        return chapter.copy(blocks = normalizedExisting + appended)
    }

    /** Renumbers every vocabulary row in printed book order, across all chapters. */
    fun renumberVocabularyEntries(book: BookDocument): BookDocument {
        var nextNumber = 1
        val chapters = book.chapters.map { chapter ->
            chapter.copy(blocks = chapter.blocks.map { block ->
                if (block.tableCells.size != 7) {
                    block
                } else {
                    val cells = block.tableCells
                    val renumbered = VocabularyEntry(
                        number = nextNumber,
                        english = cells[1],
                        ipa = cells[2],
                        persianPronunciation = cells[3],
                        persianMeaning = cells[4],
                        example = cells[5],
                        exampleTranslation = cells[6]
                    ).toTextBlock().copy(id = block.id)
                    nextNumber++
                    renumbered
                }
            })
        }
        return book.copy(chapters = chapters)
    }

    /** Move a chapter to its new zero-based position. */
    fun moveChapterToIndex(chapters: List<BookChapter>, chapterId: String, targetIndex: Int): List<BookChapter> {
        val sourceIndex = chapters.indexOfFirst { it.id == chapterId }
        if (sourceIndex < 0 || targetIndex !in chapters.indices || sourceIndex == targetIndex) return chapters
        return chapters.toMutableList().apply {
            val item = removeAt(sourceIndex)
            add(targetIndex, item)
        }
    }

    /** Move a content block to its new zero-based position within its chapter. */
    fun moveBlockToIndex(chapter: BookChapter, blockId: String, targetIndex: Int): BookChapter {
        val sourceIndex = chapter.blocks.indexOfFirst { it.id == blockId }
        if (sourceIndex < 0 || targetIndex !in chapter.blocks.indices || sourceIndex == targetIndex) return chapter
        val updated = chapter.blocks.toMutableList().apply {
            val item = removeAt(sourceIndex)
            add(targetIndex, item)
        }
        return chapter.copy(blocks = updated)
    }

    /** Append text to one existing prose block without changing any other block. */
    fun appendTextToBlock(chapter: BookChapter, blockId: String, text: String): BookChapter {
        if (text.isBlank()) return chapter
        return chapter.copy(blocks = chapter.blocks.map { block ->
            if (block.id != blockId || block.tableCells.size == 7) block
            else {
                val existing = block.body.trimEnd()
                block.copy(body = if (existing.isBlank()) text else existing + "\n\n" + text)
            }
        })
    }

    fun normalizeForDuplicate(value: String): String {
        return Normalizer.normalize(value, Normalizer.Form.NFKC)
            .replace('ي', 'ی')
            .replace('ك', 'ک')
            .lowercase()
            .replace(Regex("[\\u064B-\\u065F\\u0670]"), "")
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")
    }

    /** Removes exact repeated non-empty lines across the whole book and keeps the first copy. */
    fun removeDuplicateLines(book: BookDocument): Pair<BookDocument, Int> {
        val seen = HashSet<String>()
        var removed = 0
        val chapters = book.chapters.map { chapter ->
            val blocks = chapter.blocks.mapNotNull { block ->
                if (block.tableCells.size == 7) {
                    val rowKey = normalizeForDuplicate(block.tableCells.drop(1).joinToString(" "))
                    if (rowKey.isBlank() || seen.add(rowKey)) block else {
                        removed++
                        null
                    }
                } else {
                    val output = ArrayList<String>()
                    block.body.replace("\r\n", "\n").replace('\r', '\n').lines().forEach { line ->
                    val normalized = normalizeForDuplicate(line)
                    if (normalized.isEmpty()) {
                        if (output.lastOrNull()?.isNotEmpty() == true) output.add("")
                    } else if (seen.add(normalized)) {
                        output.add(line)
                    } else {
                        removed++
                    }
                }
                while (output.lastOrNull()?.isEmpty() == true) output.removeAt(output.lastIndex)
                    val cleaned = output.joinToString("\n")
                    if (cleaned.isBlank() && block.title.isBlank()) null else block.copy(body = cleaned)
                }
            }
            chapter.copy(blocks = blocks)
        }
        return book.copy(chapters = chapters, updatedAt = System.currentTimeMillis()) to removed
    }
}
