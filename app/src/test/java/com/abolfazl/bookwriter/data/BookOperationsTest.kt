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
}
