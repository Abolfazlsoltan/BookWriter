package com.abolfazl.bookwriter.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class VocabularyCodecTest {
    private val header = "شماره\tEnglish\tIPA\tتلفظ فارسی\tمعنی فارسی\tExample\tمعنی مثال"

    @Test
    fun parsesAllSevenRequiredColumnsAndPreservesSampleStructure() {
        val source = header + "\n" +
            "1\tmango\t/ˈmæŋɡoʊ/\tمَنگو\tانبه\tShe peels the mango.\tاو انبه را پوست می‌گیرد.\n" +
            "2\tgrapes\t/ɡreɪps/\tگرِیپس\tانگور\tShe washes the grapes.\tاو انگورها را می‌شوید."
        val entries = VocabularyCodec.parseTsv(source)

        assertEquals(2, entries.size)
        assertEquals(1, entries[0].number)
        assertEquals("mango", entries[0].english)
        assertEquals("/ˈmæŋɡoʊ/", entries[0].ipa)
        assertEquals("مَنگو", entries[0].persianPronunciation)
        assertEquals("انبه", entries[0].persianMeaning)
        assertEquals("She peels the mango.", entries[0].example)
        assertEquals("او انبه را پوست می‌گیرد.", entries[0].exampleTranslation)
        assertEquals(
            listOf("1", "mango", "/ˈmæŋɡoʊ/", "مَنگو", "انبه", "She peels the mango.", "او انبه را پوست می‌گیرد."),
            entries[0].toTextBlock().tableCells
        )
        assertEquals(
            "شماره: 1\nEnglish: mango\nIPA: /ˈmæŋɡoʊ/\nتلفظ فارسی: مَنگو\nمعنی فارسی: انبه\nExample: She peels the mango.\nمعنی مثال: او انبه را پوست می‌گیرد.",
            entries[0].toTextBlock().body
        )
    }

    @Test
    fun rejectsMissingColumnsOrAnyBlankRequiredField() {
        assertThrows(IllegalArgumentException::class.java) {
            VocabularyCodec.parseTsv(header + "\n1\tmango\t/ˈmæŋɡoʊ/\tمَنگو\tانبه\tShe peels the mango.")
        }
        assertThrows(IllegalArgumentException::class.java) {
            VocabularyCodec.parseTsv(header + "\n1\tmango\t/ˈmæŋɡoʊ/\t\tانبه\tShe peels the mango.\tاو انبه را پوست می‌گیرد.")
        }
        assertThrows(IllegalArgumentException::class.java) {
            VocabularyCodec.parseTsv(header + "\n1\tmango\t/ˈmæŋɡoʊ/\tمَنگو\tانبه\tShe peels the mango.\tاو انبه را پوست می‌گیرد.\textra")
        }
    }

    @Test
    fun requiresExactSampleHeadersAndPositiveNumbersButAllowsBatchRestarts() {
        assertThrows(IllegalArgumentException::class.java) {
            VocabularyCodec.parseTsv("word\tmeaning\n1\tmango")
        }
        val repeatedBatchNumbers = VocabularyCodec.parseTsv(
            header + "\n1\tmango\t/ˈmæŋɡoʊ/\tمَنگو\tانبه\tShe peels the mango.\tاو انبه را پوست می‌گیرد." +
                "\n1\tgrapes\t/ɡreɪps/\tگرِیپس\tانگور\tShe washes the grapes.\tاو انگورها را می‌شوید."
        )
        assertEquals(listOf(1, 1), repeatedBatchNumbers.map { it.number })
        assertThrows(IllegalArgumentException::class.java) {
            VocabularyCodec.parseTsv(header + "\n0\tmango\t/ˈmæŋɡoʊ/\tمَنگو\tانبه\tShe peels the mango.\tاو انبه را پوست می‌گیرد.")
        }
    }

    @Test
    fun recognizesOriginalWordSampleCategoryHeadingBeforeItsTable() {
        val source = "میوه‌ها\n" + header + "\n" +
            "1\tmango\t/ˈmæŋɡoʊ/\tمَنگو\tانبه\tShe peels the mango.\tاو انبه را پوست می‌گیرد."
        assertTrue(VocabularyCodec.hasHeader(source))
        assertEquals("میوه‌ها", VocabularyCodec.categoryTitle(source))
        assertEquals(1, VocabularyCodec.parseTsv(source).size)
    }

    @Test
    fun ignoresBlankLinesButRequiresHeaderAndAtLeastOneEntry() {
        val source = "\n" + header + "\n\n" +
            "1\tapple\t/ˈæp.əl/\tاَپِل\tسیب\tI eat an apple.\tمن یک سیب می‌خورم.\n"
        assertEquals(1, VocabularyCodec.parseTsv(source).size)
        assertThrows(IllegalArgumentException::class.java) {
            VocabularyCodec.parseTsv(header)
        }
    }
}
