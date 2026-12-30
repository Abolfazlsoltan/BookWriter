package com.abolfazl.bookwriter.data

import java.util.UUID

/**
 * Implements the ECMA-376 WordprocessingML embedded-font obfuscation step.
 * The first 32 font bytes are XORed against the GUID bytes in reverse order.
 */
object DocxFontEmbedding {
    fun obfuscate(fontData: ByteArray, fontKey: UUID): ByteArray {
        require(fontData.size >= 32) { "Font data must contain at least 32 bytes." }
        val guidBytes = fontKey.toString()
            .replace("-", "")
            .chunked(2)
            .map { it.toInt(16).toByte() }
            .reversed()
            .toByteArray()

        return fontData.copyOf().also { output ->
            for (index in 0 until 32) {
                val keyByte = guidBytes[index % guidBytes.size].toInt() and 0xFF
                output[index] = (output[index].toInt() xor keyByte).toByte()
            }
        }
    }
}
