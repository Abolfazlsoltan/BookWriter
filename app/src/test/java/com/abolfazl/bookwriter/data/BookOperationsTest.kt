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
}
