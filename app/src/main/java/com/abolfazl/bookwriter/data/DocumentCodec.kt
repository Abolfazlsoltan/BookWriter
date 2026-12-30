package com.abolfazl.bookwriter.data

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.util.Xml
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.roundToInt

object DocumentCodec {
    suspend fun importText(context: Context, uri: Uri, displayName: String): String =
        withContext(Dispatchers.IO) {
            val extension = displayName.substringAfterLast('.', "").lowercase()
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IllegalArgumentException("فایل قابل خواندن نیست.")
            input.use {
                when (extension) {
                    "txt", "md", "csv", "tsv" -> it.readBytes().toString(Charsets.UTF_8)
                    "docx" -> readDocx(it)
                    "pdf" -> readPdf(context, it)
                    else -> throw IllegalArgumentException("این قالب پشتیبانی نمی‌شود: ." + extension)
                }
            }
        }

    private fun readPdf(context: Context, input: InputStream): String {
        PDFBoxResourceLoader.init(context.applicationContext)
        PDDocument.load(input).use { document ->
            return PDFTextStripper().getText(document).orEmpty().trim()
        }
    }

    private fun readDocx(input: InputStream): String {
        val documentXml = ZipInputStream(input).use { zip ->
            var found: ByteArray? = null
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == "word/document.xml") {
                    found = zip.readBytes()
                    break
                }
                zip.closeEntry()
            }
            found ?: throw IllegalArgumentException("ساختار Word معتبر نیست.")
        }
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        parser.setInput(ByteArrayInputStream(documentXml), "UTF-8")
        val out = StringBuilder()
        var inText = false
        val tab = 9.toChar()
        val newline = 10.toChar()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            val tag = parser.name?.substringAfter(':')
            when (event) {
                XmlPullParser.START_TAG -> when (tag) {
                    "t" -> inText = true
                    "tab" -> out.append(tab)
                    "br", "cr" -> out.append(newline)
                }
                XmlPullParser.TEXT -> if (inText) out.append(parser.text)
                XmlPullParser.END_TAG -> when (tag) {
                    "t" -> inText = false
                    "p" -> if (out.isNotEmpty() && out.last() != newline) out.append(newline)
                    "tc" -> {
                        while (out.isNotEmpty() && out.last() == newline) out.setLength(out.length - 1)
                        out.append(tab)
                    }
                    "tr" -> {
                        while (out.isNotEmpty() && out.last() == tab) out.setLength(out.length - 1)
                        if (out.isNotEmpty() && out.last() != newline) out.append(newline)
                    }
                }
            }
            event = parser.next()
        }
        return out.toString().trim()
    }

    suspend fun exportPdf(context: Context, book: BookDocument, settings: PrintSettings, target: File) =
        withContext(Dispatchers.IO) {
            target.parentFile?.mkdirs()
            val document = PdfDocument()
            val (pageWidth, pageHeight) = pageSize(settings.paper)
            val margin = (settings.marginMm * 72f / 25.4f).roundToInt().coerceAtLeast(24)
            val contentWidth = (pageWidth - margin * 2).coerceAtLeast(120)
            val bottom = pageHeight - margin
            val baseTypeface = typefaceFor(settings.fontFamily)
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(35, 38, 48)
                textSize = settings.fontSize * 1.34f
                typeface = baseTypeface
            }
            val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(25, 28, 40)
                textSize = settings.fontSize * 1.72f
                typeface = Typeface.create(baseTypeface, Typeface.BOLD)
            }
            val chapterPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(70, 57, 145)
                textSize = settings.fontSize * 2.05f
                typeface = Typeface.create(baseTypeface, Typeface.BOLD)
            }

            var pageNumber = 0
            var page: PdfDocument.Page? = null
            var canvas: Canvas? = null
            var y = margin.toFloat()
            val direction = if (settings.direction == "RTL") TextDirectionHeuristics.FIRSTSTRONG_RTL
                else TextDirectionHeuristics.FIRSTSTRONG_LTR

            fun finishCurrentPage() {
                val activePage = page ?: return
                val activeCanvas = canvas ?: return
                if (settings.showPageNumbers) {
                    val footer = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.GRAY
                        textSize = 9f
                        textAlign = Paint.Align.CENTER
                    }
                    activeCanvas.drawText(pageNumber.toString(), pageWidth / 2f, pageHeight - margin / 2f, footer)
                }
                document.finishPage(activePage)
                page = null
                canvas = null
            }

            fun startPage() {
                finishCurrentPage()
                pageNumber++
                val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                page = document.startPage(info)
                canvas = page!!.canvas
                canvas!!.drawColor(Color.WHITE)
                y = margin.toFloat()
            }

            fun drawTextFlow(text: String, paint: TextPaint, gapAfter: Float) {
                if (text.isBlank()) return
                val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, contentWidth)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setTextDirection(direction)
                    .setIncludePad(true)
                    .setLineSpacing((settings.lineSpacing - 1f).coerceAtLeast(0f) * paint.textSize, 1f)
                    .build()
                var firstLine = 0
                while (firstLine < layout.lineCount) {
                    if (page == null) startPage()
                    val available = bottom - y
                    val startTop = layout.getLineTop(firstLine)
                    var endLine = firstLine
                    while (endLine < layout.lineCount) {
                        val required = layout.getLineBottom(endLine) - startTop
                        if (required > available) break
                        endLine++
                    }
                    if (endLine == firstLine) {
                        startPage()
                        continue
                    }
                    val chunkHeight = layout.getLineBottom(endLine - 1) - startTop
                    val activeCanvas = canvas!!
                    activeCanvas.save()
                    activeCanvas.clipRect(margin.toFloat(), y, (pageWidth - margin).toFloat(),
                        minOf(bottom.toFloat(), y + chunkHeight + 1f))
                    activeCanvas.translate(margin.toFloat(), y - startTop)
                    layout.draw(activeCanvas)
                    activeCanvas.restore()
                    y += chunkHeight + gapAfter
                    firstLine = endLine
                    if (firstLine < layout.lineCount) startPage()
                }
            }

            val vocabularyHeaders = listOf("شماره", "English", "IPA", "تلفظ فارسی", "معنی فارسی", "Example", "معنی مثال")
            val vocabularyColumnFractions = floatArrayOf(0.08f, 0.13f, 0.12f, 0.15f, 0.15f, 0.19f, 0.18f)
            val vocabularyBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(190, 199, 196)
                style = Paint.Style.STROKE
                strokeWidth = 0.6f
            }
            fun drawVocabularyRow(cells: List<String>, header: Boolean) {
                val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (header) Color.WHITE else Color.rgb(35, 38, 48)
                    textSize = (settings.fontSize * 0.94f).coerceAtLeast(8f)
                    typeface = if (header) Typeface.create(baseTypeface, Typeface.BOLD) else baseTypeface
                }
                val cellWidths = vocabularyColumnFractions.map { (contentWidth * it).roundToInt().coerceAtLeast(24) }
                val layouts = cells.mapIndexed { index, value ->
                    val width = (cellWidths[index] - 8).coerceAtLeast(16)
                    val cellDirection = if (value.any { it in '\u0600'..'\u06FF' })
                        TextDirectionHeuristics.FIRSTSTRONG_RTL else TextDirectionHeuristics.FIRSTSTRONG_LTR
                    StaticLayout.Builder.obtain(value, 0, value.length, cellPaint, width)
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setTextDirection(cellDirection)
                        .setIncludePad(true)
                        .build()
                }
                val padding = 4f
                val rowHeight = layouts.maxOf { it.height }.toFloat() + padding * 2
                if (page == null) startPage()
                if (y + rowHeight > bottom) {
                    startPage()
                    if (!header) drawVocabularyRow(vocabularyHeaders, true)
                }
                val activeCanvas = canvas!!
                val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (header) Color.rgb(22, 122, 111) else Color.WHITE
                    style = Paint.Style.FILL
                }
                var x = margin.toFloat()
                layouts.forEachIndexed { index, layout ->
                    val cellWidth = cellWidths[index].toFloat()
                    activeCanvas.drawRect(x, y, x + cellWidth, y + rowHeight, backgroundPaint)
                    activeCanvas.drawRect(x, y, x + cellWidth, y + rowHeight, vocabularyBorderPaint)
                    activeCanvas.save()
                    activeCanvas.translate(x + padding, y + padding)
                    layout.draw(activeCanvas)
                    activeCanvas.restore()
                    x += cellWidth
                }
                y += rowHeight
            }
            fun drawVocabularyTable(rows: List<List<String>>) {
                drawVocabularyRow(vocabularyHeaders, true)
                rows.forEach { drawVocabularyRow(it, false) }
                y += 6f
            }

            try {
                startPage()
                drawTextFlow(book.title.ifBlank { "بدون عنوان" }, chapterPaint, 16f)
                if (book.subtitle.isNotBlank()) drawTextFlow(book.subtitle, headingPaint, 12f)
                book.chapters.forEachIndexed { index, chapter ->
                    if (settings.showChapterBreaks && index > 0) startPage()
                    drawTextFlow(chapter.title, chapterPaint, 12f)
                    var blockIndex = 0
                    while (blockIndex < chapter.blocks.size) {
                        val block = chapter.blocks[blockIndex]
                        if (block.tableCells.size == 7) {
                            val rows = mutableListOf<List<String>>()
                            while (blockIndex < chapter.blocks.size && chapter.blocks[blockIndex].tableCells.size == 7) {
                                rows += chapter.blocks[blockIndex].tableCells
                                blockIndex++
                            }
                            drawVocabularyTable(rows)
                        } else {
                            if (block.title.isNotBlank()) drawTextFlow(block.title, headingPaint, 5f)
                            if (block.body.isNotBlank()) drawTextFlow(block.body, bodyPaint, 11f)
                            blockIndex++
                        }
                    }
                }
                finishCurrentPage()
                target.outputStream().use { document.writeTo(it) }
            } finally { document.close() }
        }

    suspend fun exportDocx(book: BookDocument, settings: PrintSettings, target: File) =
        withContext(Dispatchers.IO) {
            target.parentFile?.mkdirs()
            ZipOutputStream(target.outputStream().buffered()).use { zip ->
                fun entry(name: String, value: String) {
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(value.toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }
                entry("[Content_Types].xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
<Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
</Types>""")
                entry("_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>""")
                entry("word/_rels/document.xml.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>""")

                val fontName = settings.fontFamily.replace("Serif", "Times New Roman")
                    .replace("Sans", "Arial").replace("Monospace", "Courier New")
                val (width, height) = pageSizeTwips(settings.paper)
                val margin = (settings.marginMm * 56.7f).roundToInt()
                val tableWidth = (width - margin * 2).coerceAtLeast(3000)
                val columnWeights = intArrayOf(6, 13, 12, 15, 15, 19, 20)
                val columnWidths = columnWeights.map { tableWidth * it / 100 }
                val body = StringBuilder()
                fun vocabularyCell(text: String, cellWidth: Int, header: Boolean): String {
                    val isRtl = text.any { it in '\u0600'..'\u06FF' }
                    val alignment = if (isRtl) "right" else "left"
                    val bidi = if (isRtl) "<w:bidi/>" else ""
                    val bold = if (header) "<w:b/><w:bCs/>" else ""
                    val shade = if (header) "<w:shd w:fill=\"167A6F\" w:val=\"clear\"/>" else ""
                    val color = if (header) "FFFFFF" else "232630"
                    return "<w:tc><w:tcPr><w:tcW w:w=\"" + cellWidth + "\" w:type=\"dxa\"/>" +
                        "<w:vAlign w:val=\"center\"/>" + shade + "</w:tcPr>" +
                        "<w:p><w:pPr>" + bidi + "<w:jc w:val=\"" + alignment + "\"/></w:pPr>" +
                        "<w:r><w:rPr><w:rFonts w:ascii=\"" + fontName + "\" w:hAnsi=\"" + fontName +
                        "\" w:cs=\"" + fontName + "\"/><w:color w:val=\"" + color + "\"/>" +
                        "<w:sz w:val=\"" + (settings.fontSize * 2) + "\"/><w:szCs w:val=\"" +
                        (settings.fontSize * 2) + "\"/>" + bold + (if (isRtl) "<w:rtl/>" else "") +
                        "</w:rPr><w:t xml:space=\"preserve\">" + xmlEscape(text) +
                        "</w:t></w:r></w:p></w:tc>"
                }
                fun vocabularyTable(rows: List<List<String>>): String {
                    val headers = listOf("شماره", "English", "IPA", "تلفظ فارسی", "معنی فارسی", "Example", "معنی مثال")
                    val output = StringBuilder()
                    output.append("<w:tbl><w:tblPr><w:tblW w:w=\"").append(tableWidth)
                        .append("\" w:type=\"dxa\"/><w:tblLayout w:type=\"fixed\"/>")
                    output.append("<w:tblBorders><w:top w:val=\"single\" w:sz=\"6\" w:color=\"AAB8B4\"/>")
                    output.append("<w:left w:val=\"single\" w:sz=\"6\" w:color=\"AAB8B4\"/>")
                    output.append("<w:bottom w:val=\"single\" w:sz=\"6\" w:color=\"AAB8B4\"/>")
                    output.append("<w:right w:val=\"single\" w:sz=\"6\" w:color=\"AAB8B4\"/>")
                    output.append("<w:insideH w:val=\"single\" w:sz=\"4\" w:color=\"D4DCDA\"/>")
                    output.append("<w:insideV w:val=\"single\" w:sz=\"4\" w:color=\"D4DCDA\"/></w:tblBorders>")
                    output.append("<w:tblCellMar><w:top w:w=\"70\" w:type=\"dxa\"/><w:left w:w=\"65\" w:type=\"dxa\"/>")
                    output.append("<w:bottom w:w=\"70\" w:type=\"dxa\"/><w:right w:w=\"65\" w:type=\"dxa\"/></w:tblCellMar></w:tblPr><w:tblGrid>")
                    columnWidths.forEach { output.append("<w:gridCol w:w=\"").append(it).append("\"/>") }
                    output.append("</w:tblGrid><w:tr><w:trPr><w:tblHeader/></w:trPr>")
                    headers.forEachIndexed { index, value -> output.append(vocabularyCell(value, columnWidths[index], true)) }
                    output.append("</w:tr>")
                    rows.forEach { row ->
                        output.append("<w:tr>")
                        row.forEachIndexed { index, value -> output.append(vocabularyCell(value, columnWidths[index], false)) }
                        output.append("</w:tr>")
                    }
                    output.append("</w:tbl>")
                    return output.toString()
                }
                fun paragraph(text: String, size: Int, bold: Boolean = false) {
                    val escaped = xmlEscape(text)
                    val rtl = if (settings.direction == "RTL") "<w:bidi/>" else ""
                    val align = if (settings.direction == "RTL") "right" else "left"
                    body.append("""<w:p><w:pPr>$rtl<w:jc w:val="$align"/><w:spacing w:after="100" w:line="${(settings.lineSpacing * 240).roundToInt()}" w:lineRule="auto"/></w:pPr>""")
                    body.append("""<w:r><w:rPr><w:rFonts w:ascii="$fontName" w:hAnsi="$fontName" w:cs="$fontName"/><w:sz w:val="$size"/><w:szCs w:val="$size"/>""")
                    if (bold) body.append("<w:b/><w:bCs/>")
                    if (settings.direction == "RTL") body.append("<w:rtl/>")
                    body.append("""</w:rPr><w:t xml:space="preserve">$escaped</w:t></w:r></w:p>""")
                }
                paragraph(book.title.ifBlank { "بدون عنوان" }, settings.fontSize * 2, true)
                if (book.subtitle.isNotBlank()) paragraph(book.subtitle, settings.fontSize + 4)
                book.chapters.forEachIndexed { index, chapter ->
                    if (index > 0 && settings.showChapterBreaks) body.append("""<w:p><w:r><w:br w:type="page"/></w:r></w:p>""")
                    paragraph(chapter.title, settings.fontSize + 6, true)
                    var blockIndex = 0
                    while (blockIndex < chapter.blocks.size) {
                        val block = chapter.blocks[blockIndex]
                        if (block.tableCells.size == 7) {
                            val rows = mutableListOf<List<String>>()
                            while (blockIndex < chapter.blocks.size && chapter.blocks[blockIndex].tableCells.size == 7) {
                                rows += chapter.blocks[blockIndex].tableCells
                                blockIndex++
                            }
                            body.append(vocabularyTable(rows))
                        } else {
                            if (block.title.isNotBlank()) paragraph(block.title, settings.fontSize + 2, true)
                            val normalizedBody = block.body.replace(13.toChar().toString() + 10.toChar(), 10.toChar().toString())
                            normalizedBody.lines().forEach { line ->
                                if (line.isNotEmpty()) paragraph(line, settings.fontSize * 2) else body.append("<w:p/>")
                            }
                            blockIndex++
                        }
                    }
                }
                val section = """<w:sectPr><w:pgSz w:w="$width" w:h="$height"/><w:pgMar w:top="$margin" w:right="$margin" w:bottom="$margin" w:left="$margin" w:header="360" w:footer="360" w:gutter="0"/></w:sectPr>"""
                entry("word/document.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>$body$section</w:body></w:document>""")
                entry("word/styles.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
<w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/><w:rPr><w:rFonts w:ascii="$fontName" w:hAnsi="$fontName"/></w:rPr></w:style>
</w:styles>""")
            }
        }

    private fun xmlEscape(value: String): String = value
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;").replace("'", "&apos;")

    private fun typefaceFor(family: String): Typeface = when (family) {
        "Sans" -> Typeface.create("sans-serif", Typeface.NORMAL)
        "Monospace" -> Typeface.create("monospace", Typeface.NORMAL)
        else -> Typeface.create("serif", Typeface.NORMAL)
    }

    private fun pageSize(paper: String): Pair<Int, Int> = when (paper) {
        "A5" -> 420 to 595
        "B5" -> 498 to 709
        else -> 595 to 842
    }
    private fun pageSizeTwips(paper: String): Pair<Int, Int> = when (paper) {
        "A5" -> 8391 to 11906
        "B5" -> 10318 to 14570
        else -> 11906 to 16838
    }
}
