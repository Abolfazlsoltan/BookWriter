package com.abolfazl.bookwriter.data

import org.junit.Assert.assertEquals
import org.junit.Test

class BookOperationsTest {
    @Test
    fun duplicateLinesAreRemovedAcrossChaptersAndFirstCopyIsKept() {
        val first = BookChapter(
            title = "آشپزخانه",
            blocks = listOf(TextBlock(title = "مواد", body = "آرد\nبرنج\nنمک"))
        )
        val second = BookChapter(
            title = "خرید",
            blocks = listOf(TextBlock(title = "فهرست", body = "آرد\nروغن\nبرنج"))
        )
        val book = BookDocument(title = "خانه", chapters = listOf(first, second))

        val (cleaned, removed) = BookOperations.removeDuplicateLines(book)

        assertEquals(2, removed)
        assertEquals("آرد\nبرنج\nنمک", cleaned.chapters[0].blocks[0].body)
        assertEquals("روغن", cleaned.chapters[1].blocks[0].body)
    }

    @Test
    fun structuredVocabularyRowsAreDeduplicatedAsWholeEntriesIgnoringSerialNumber() {
        val first = TextBlock(
            title = "1. mango",
            body = "شماره: 1\\nEnglish: mango",
            tableCells = listOf("1", "mango", "/ˈmæŋɡoʊ/", "مَنگو", "انبه", "She peels the mango.", "او انبه را پوست می‌گیرد.")
        )
        val duplicate = TextBlock(
            title = "2. mango",
            body = "شماره: 2\\nEnglish: mango",
            tableCells = listOf("2", "mango", "/ˈmæŋɡoʊ/", "مَنگو", "انبه", "She peels the mango.", "او انبه را پوست می‌گیرد.")
        )
        val distinct = TextBlock(
            title = "3. mango",
            body = "شماره: 3\\nEnglish: mango",
            tableCells = listOf("3", "mango", "/ˈmæŋɡoʊ/", "مَنگو", "انبه", "The mango is ripe.", "انبه رسیده است.")
        )
        val book = BookDocument(
            title = "واژگان",
            chapters = listOf(BookChapter(title = "میوه‌ها", blocks = listOf(first, duplicate, distinct)))
        )

        val (cleaned, removed) = BookOperations.removeDuplicateLines(book)

        assertEquals(1, removed)
        assertEquals(2, cleaned.chapters.first().blocks.size)
        assertEquals(first.tableCells, cleaned.chapters.first().blocks.first().tableCells)
        assertEquals(distinct.tableCells, cleaned.chapters.first().blocks.last().tableCells)
    }
    @Test
    fun appendsNewBatchesAfterExistingRowsAndRenumbersRepeatedSourceNumbers() {
        val first = VocabularyEntry(
            number = 1, english = "apple", ipa = "/ˈæp.əl/", persianPronunciation = "اَپِل",
            persianMeaning = "سیب", example = "I eat an apple.", exampleTranslation = "من یک سیب می‌خورم."
        ).toTextBlock()
        val existingWithGap = VocabularyEntry(
            number = 9, english = "banana", ipa = "/bəˈnæn.ə/", persianPronunciation = "بَنَنا",
            persianMeaning = "موز", example = "The banana is yellow.", exampleTranslation = "موز زرد است."
        ).toTextBlock()
        val note = TextBlock(title = "یادداشت", body = "این متن باید حفظ شود.")
        val chapter = BookChapter(title = "میوه‌ها", blocks = listOf(first, note, existingWithGap))
        val incoming = listOf(
            VocabularyEntry(
                number = 1, english = "mango", ipa = "/ˈmæŋɡoʊ/", persianPronunciation = "مَنگو",
                persianMeaning = "انبه", example = "She peels the mango.", exampleTranslation = "او انبه را پوست می‌گیرد."
            ),
            VocabularyEntry(
                number = 1, english = "grapes", ipa = "/ɡreɪps/", persianPronunciation = "گرِیپس",
                persianMeaning = "انگور", example = "She washes the grapes.", exampleTranslation = "او انگورها را می‌شوید."
            )
        )

        val updated = BookOperations.appendVocabularyEntries(chapter, incoming)
        val rows = updated.blocks.filter { it.tableCells.size == 7 }

        assertEquals(listOf("1", "2", "3", "4"), rows.map { it.tableCells[0] })
        assertEquals("1. apple", rows[0].title)
        assertEquals("شماره: 2", rows[1].body.substringBefore("\n"))
        assertEquals("3. mango", rows[2].title)
        assertEquals("4. grapes", rows[3].title)
        assertEquals(note.id, updated.blocks[1].id)
        assertEquals("این متن باید حفظ شود.", updated.blocks[1].body)
        assertEquals("She washes the grapes.", rows[3].tableCells[5])
    }

    @Test
    fun numberingContinuesAcrossChaptersInPrintedBookOrder() {
        val fruit = VocabularyEntry(
            number = 77, english = "apple", ipa = "/ˈæp.əl/", persianPronunciation = "اَپِل",
            persianMeaning = "سیب", example = "I eat an apple.", exampleTranslation = "من یک سیب می‌خورم."
        ).toTextBlock()
        val otherFruit = VocabularyEntry(
            number = 1, english = "mango", ipa = "/ˈmæŋɡoʊ/", persianPronunciation = "مَنگو",
            persianMeaning = "انبه", example = "She peels the mango.", exampleTranslation = "او انبه را پوست می‌گیرد."
        ).toTextBlock()
        val animal = VocabularyEntry(
            number = 1, english = "cat", ipa = "/kæt/", persianPronunciation = "کَت",
            persianMeaning = "گربه", example = "The cat is sleeping.", exampleTranslation = "گربه خوابیده است."
        ).toTextBlock()
        val book = BookDocument(
            title = "واژگان",
            chapters = listOf(
                BookChapter(title = "میوه‌ها", blocks = listOf(fruit, otherFruit)),
                BookChapter(title = "حیوانات", blocks = listOf(animal))
            )
        )

        val renumbered = BookOperations.renumberVocabularyEntries(book)
        val numbers = renumbered.chapters.flatMap { chapter ->
            chapter.blocks.filter { it.tableCells.size == 7 }.map { it.tableCells[0] }
        }

        assertEquals(listOf("1", "2", "3"), numbers)
        assertEquals("1. apple", renumbered.chapters[0].blocks[0].title)
        assertEquals("3. cat", renumbered.chapters[1].blocks[0].title)
    }
    @Test
    fun docxFontObfuscationUsesReversedGuidBytesAndIsReversible() {
        val key = java.util.UUID.fromString("001B70DC-AA60-4AD5-90EC-18A0948E1EAE")
        val source = ByteArray(64) { it.toByte() }
        val encoded = DocxFontEmbedding.obfuscate(source, key)

        val expectedKey = byteArrayOf(
            0xAE.toByte(), 0x1E, 0x8E.toByte(), 0x94.toByte(),
            0xA0.toByte(), 0x18, 0xEC.toByte(), 0x90.toByte(),
            0xD5.toByte(), 0x4A, 0x60, 0xAA.toByte(),
            0xDC.toByte(), 0x70, 0x1B, 0x00
        )
        for (index in 0 until 32) {
            assertEquals(
                (source[index].toInt() xor (expectedKey[index % 16].toInt() and 0xFF)).toByte(),
                encoded[index]
            )
        }
        for (index in 32 until source.size) assertEquals(source[index], encoded[index])
        assertEquals(true, source.contentEquals(DocxFontEmbedding.obfuscate(encoded, key)))
    }

    @Test
    fun chapterAndBlockCanBeMovedToExactPositionsWithoutLosingContent() {
        val firstBlock = TextBlock(title = "first", body = "one")
        val secondBlock = TextBlock(title = "second", body = "two")
        val firstChapter = BookChapter(title = "first", blocks = listOf(firstBlock, secondBlock))
        val secondChapter = BookChapter(title = "second", blocks = listOf(TextBlock(title = "third", body = "three")))

        val movedChapters = BookOperations.moveChapterToIndex(listOf(firstChapter, secondChapter), secondChapter.id, 0)
        assertEquals(listOf(secondChapter.id, firstChapter.id), movedChapters.map { it.id })

        val movedChapter = BookOperations.moveBlockToIndex(firstChapter, firstBlock.id, 1)
        assertEquals(listOf(secondBlock.id, firstBlock.id), movedChapter.blocks.map { it.id })
        assertEquals("one", movedChapter.blocks[1].body)
        assertEquals(firstChapter, BookOperations.moveBlockToIndex(firstChapter, "missing", 1))
    }

    @Test
    fun appendingTextExtendsOnlyTheSelectedProseBlockAndPreservesExistingText() {
        val first = TextBlock(title = "Part 1", body = "Original paragraph")
        val second = TextBlock(title = "Part 2", body = "Keep this unchanged")
        val chapter = BookChapter(title = "Chapter", blocks = listOf(first, second))

        val updated = BookOperations.appendTextToBlock(chapter, first.id, "Added paragraph")

        assertEquals("Original paragraph\n\nAdded paragraph", updated.blocks[0].body)
        assertEquals("Keep this unchanged", updated.blocks[1].body)
        assertEquals(chapter, BookOperations.appendTextToBlock(chapter, "missing", "ignored"))
        assertEquals(chapter, BookOperations.appendTextToBlock(chapter, first.id, "   "))
    }

    @Test
    fun eachStructuredVocabularyEntryCountsAsExactlyOneWord() {
        val shortExample = VocabularyEntry(
            number = 1, english = "apple", ipa = "/ˈæp.əl/", persianPronunciation = "اَپِل",
            persianMeaning = "سیب", example = "I eat it.", exampleTranslation = "من آن را می‌خورم."
        ).toTextBlock()
        val longExample = VocabularyEntry(
            number = 2, english = "look forward to", ipa = "/lʊk ˈfɔːrwərd tuː/",
            persianPronunciation = "لوک فوروِرد تو", persianMeaning = "مشتاقانه منتظر بودن",
            example = "I am really looking forward to seeing all of my friends next weekend.",
            exampleTranslation = "من واقعاً مشتاق دیدن همهٔ دوستانم در آخر هفتهٔ آینده هستم."
        ).toTextBlock()
        val book = BookDocument(
            title = "واژگان",
            chapters = listOf(BookChapter(title = "واژه‌ها", blocks = listOf(shortExample, longExample)))
        )
        val ordinaryBook = BookDocument(
            title = "متن",
            chapters = listOf(BookChapter(title = "یادداشت", blocks = listOf(TextBlock(body = "این یک متن معمولی است."))))
        )

        assertEquals(7, shortExample.tableCells.size)
        assertEquals(7, longExample.tableCells.size)
        assertEquals(2, book.wordCount)
        assertEquals(5, ordinaryBook.wordCount)
    }

}
