package com.zenkit.scanner.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DocumentPdfWriterTest {

    private val jpegA = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3, 4)
    private val jpegB = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE1.toByte(), 9, 8, 7)

    private fun page(jpeg: ByteArray, width: Int = 800, height: Int = 1000) =
        DocumentPdfImagePage(jpeg = jpeg, width = width, height = height)

    private fun textOf(bytes: ByteArray): String = String(bytes, Charsets.ISO_8859_1)

    @Test
    fun buildsMultiPageA4PdfWithValidStructure() {
        val pdf = DocumentPdfWriter.build(listOf(page(jpegA), page(jpegB, 1200, 600)), DocumentPdfLayout.A4)
        assertNotNull(pdf)
        val text = textOf(pdf)
        assertTrue(text.startsWith("%PDF-1.4\n"))
        assertTrue(text.endsWith("%%EOF\n"))
        assertEquals(2, Regex("/Type /Page(?!s)").findAll(text).count())
        assertTrue(text.contains("/Count 2"))
        assertTrue(text.contains("/MediaBox [0 0 595.28 841.89]"))
        assertTrue(text.contains("/Filter /DCTDecode"))
        assertTrue(text.contains(jpegA.toString(Charsets.ISO_8859_1)))
        assertTrue(text.contains(jpegB.toString(Charsets.ISO_8859_1)))

        // xref 偏移必须精确指向 xref 表
        val startXref = Regex("startxref\\n(\\d+)\\n").find(text)
        assertNotNull(startXref)
        val xrefOffset = startXref.groupValues[1].toInt()
        assertTrue(text.substring(xrefOffset).startsWith("xref\n"))
        assertTrue(text.substring(xrefOffset).contains("trailer\n<< /Size 9 /Root 1 0 R >>"))
    }

    @Test
    fun imageRatioLayoutUsesImageAspectForMediaBox() {
        val pdf = DocumentPdfWriter.build(listOf(page(jpegA, 1000, 500)), DocumentPdfLayout.IMAGE_RATIO)
        assertNotNull(pdf)
        val text = textOf(pdf)
        assertTrue(text.contains("/MediaBox [0 0 750 375]"))
        assertTrue(text.contains("q 750 0 0 375 0 0 cm /Im0 Do Q"))
    }

    @Test
    fun imageRatioLayoutCapsLongestSide() {
        val (width, height) = DocumentPdfWriter.pageSize(4000, 2000, DocumentPdfLayout.IMAGE_RATIO)
        assertEquals(842f, width, 0.01f)
        assertEquals(421f, height, 0.01f)
        val (a4Width, a4Height) = DocumentPdfWriter.pageSize(4000, 2000, DocumentPdfLayout.A4)
        assertEquals(DocumentPdfWriter.A4_WIDTH, a4Width, 0.01f)
        assertEquals(DocumentPdfWriter.A4_HEIGHT, a4Height, 0.01f)
    }

    @Test
    fun emptyOrInvalidPagesReturnNull() {
        assertNull(DocumentPdfWriter.build(emptyList(), DocumentPdfLayout.A4))
        assertNull(DocumentPdfWriter.build(listOf(page(ByteArray(0))), DocumentPdfLayout.A4))
        assertNull(DocumentPdfWriter.build(listOf(page(jpegA, 0, 100)), DocumentPdfLayout.A4))
        assertNull(DocumentPdfWriter.build(listOf(page(jpegA, 100, -1)), DocumentPdfLayout.IMAGE_RATIO))
    }

    @Test
    fun pageCountMatchesInputPages() {
        val pages = List(5) { page(jpegA) }
        val pdf = DocumentPdfWriter.build(pages, DocumentPdfLayout.A4)
        assertNotNull(pdf)
        val text = textOf(pdf)
        assertTrue(text.contains("/Count 5"))
        assertEquals(5, Regex("/Type /Page(?!s)").findAll(text).count())
        assertTrue(text.contains("/Size 18"))
    }
}
