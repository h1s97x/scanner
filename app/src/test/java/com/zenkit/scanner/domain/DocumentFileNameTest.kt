package com.zenkit.scanner.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DocumentFileNameTest {

    @Test
    fun sanitizeReplacesIllegalAndControlCharacters() {
        assertEquals("a_b_c_d_e_f_g_h_i_j", DocumentFileName.sanitize("a/b\\c:d*e?f\"g<h>i|j"))
        assertEquals("line one two", DocumentFileName.sanitize("  line\none\ttwo.  "))
        assertEquals(DocumentFileName.DEFAULT_STEM, DocumentFileName.sanitize("   "))
        assertEquals(DocumentFileName.DEFAULT_STEM, DocumentFileName.sanitize(null))
        assertEquals(DocumentFileName.DEFAULT_STEM, DocumentFileName.sanitize("///..."))
    }

    @Test
    fun ensurePdfNameAddsSingleExtensionAndStripsDuplicates() {
        assertEquals("report.pdf", DocumentFileName.ensurePdfName("report"))
        assertEquals("report.pdf", DocumentFileName.ensurePdfName("report.PDF"))
        assertEquals("report.pdf", DocumentFileName.ensurePdfName("report.pdf"))
        assertEquals("report.pdf", DocumentFileName.ensurePdfName("report.pdf.pdf"))
        assertEquals("扫描文档.pdf", DocumentFileName.ensurePdfName(""))
        assertEquals("a_b.pdf", DocumentFileName.ensurePdfName("a/b"))
    }

    @Test
    fun ensurePdfNameTruncatesLongStemButKeepsExtension() {
        val longName = "长".repeat(200)
        val result = DocumentFileName.ensurePdfName(longName)
        assertTrue(result.endsWith(".pdf"))
        assertEquals(DocumentFileName.MAX_LENGTH, result.length)
    }

    @Test
    fun uniqueNameAppendsIndexIgnoringCase() {
        assertEquals("扫描文档.pdf", DocumentFileName.uniqueName("扫描文档.pdf", emptyList()))
        assertEquals("扫描文档 (1).pdf", DocumentFileName.uniqueName("扫描文档.pdf", listOf("扫描文档.pdf")))
        assertEquals(
            "扫描文档 (2).pdf",
            DocumentFileName.uniqueName("扫描文档.pdf", listOf("扫描文档.pdf", "扫描文档 (1).pdf")),
        )
        assertEquals("Scan (1).pdf", DocumentFileName.uniqueName("Scan", listOf("scan.pdf")))
    }

    @Test
    fun uniqueNameKeepsLengthLimitForLongNames() {
        val longName = "a".repeat(150)
        val first = DocumentFileName.ensurePdfName(longName)
        val second = DocumentFileName.uniqueName(longName, listOf(first))
        assertTrue(second.endsWith(" (1).pdf"))
        assertTrue(second.length <= DocumentFileName.MAX_LENGTH)
        assertFalse(second.equals(first, ignoreCase = true))
    }

    @Test
    fun defaultNameMatchesTimestampPattern() {
        val name = DocumentFileName.defaultName(0L)
        assertTrue(Regex("^扫描文档_\\d{8}_\\d{6}\\.pdf$").matches(name))
    }
}
