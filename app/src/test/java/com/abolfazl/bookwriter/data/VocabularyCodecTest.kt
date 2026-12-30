package com.abolfazl.bookwriter.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class VocabularyCodecTest {
    @Test
    fun parsesCompactHeaderlessTsvAndKeepsOptionalColumns() {
        val source = "apple\tسیب\t/ˈæp.əl/\tI eat an apple.\tمن یک سیب می‌خورم.\nborrow\tقرض گرفتن"
        val entries = VocabularyCodec.parseTsv(source)
        assertEquals(2, entries.size)
        assertEquals("apple", entries[0].word)
        assertEquals("/ˈæp.əl/", entries[0].ipa)
        assertEquals("", entries[1].ipa)
        assertEquals("معنی: سیب\nIPA: /ˈæp.əl/\nمثال: I eat an apple.\nترجمهٔ مثال: من یک سیب می‌خورم.", entries[0].toTextBlock().body)
    }

    @Test
    fun rejectsMissingMeaningAndTooManyColumns() {
        assertThrows(IllegalArgumentException::class.java) {
            VocabularyCodec.parseTsv("apple\t")
        }
        assertThrows(IllegalArgumentException::class.java) {
            VocabularyCodec.parseTsv("apple\tسیب\ta\tb\tc\td")
        }
    }

    @Test
    fun ignoresBlankCommentAndOptionalHeaderLines() {
        val entries = VocabularyCodec.parseTsv("# vocabulary\nword\tmeaning\n\napple\tسیب")
        assertEquals(1, entries.size)
    }
}
