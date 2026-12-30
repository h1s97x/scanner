package com.zenkit.scanner.domain

import java.util.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals

class ScanHistoryExportTest {
    @Test
    fun csvWithNoItemsContainsBomAndHeaderOnly() {
        assertEquals("\uFEFF序号,码制,类型,内容\r\n", ScanHistoryExport.csv(emptyList()))
    }

    @Test
    fun csvExportsRowsInOrderWithFormatAndContentType() {
        val items = listOf(
            ScanResult("https://example.com/a?x=1", ScanFormat.QR_CODE),
            ScanResult("12345678", ScanFormat.EAN_8),
        )

        val csv = ScanHistoryExport.csv(items)

        val expected = "\uFEFF序号,码制,类型,内容\r\n" +
            "1,二维码,网页链接,https://example.com/a?x=1\r\n" +
            "2,EAN-8,文本,12345678\r\n"
        assertEquals(expected, csv)
    }

    @Test
    fun csvQuotesCommaQuotesAndLineBreaks() {
        val items = listOf(
            ScanResult("say \"hi\",\nnext line", ScanFormat.CODE_128),
        )

        val csv = ScanHistoryExport.csv(items)

        assertEquals(
            "\uFEFF序号,码制,类型,内容\r\n1,Code 128,文本,\"say \"\"hi\"\",\nnext line\"\r\n",
            csv,
        )
    }

    @Test
    fun csvGuardsFormulaLikeValuesAsText() {
        val items = listOf(ScanResult("=HYPERLINK(\"https://example.com\")", ScanFormat.UNKNOWN))

        val csv = ScanHistoryExport.csv(items)

        val expectedData = "1,未知格式,文本,\"'=HYPERLINK(\"\"https://example.com\"\")\"\r\n"
        assertEquals("\uFEFF序号,码制,类型,内容\r\n$expectedData", csv)
    }

    @Test
    fun fileNameUsesProvidedTimestampAndTimeZone() {
        assertEquals(
            "scanner-history-19700101-000000.csv",
            ScanHistoryExport.fileName(0L, TimeZone.getTimeZone("UTC")),
        )
        assertEquals(
            "scanner-history-20270115-070000.csv",
            ScanHistoryExport.fileName(1_800_000_000_000L - 3_600_000L, TimeZone.getTimeZone("UTC")),
        )
    }
}
