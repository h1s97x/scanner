package com.zenkit.scanner.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScanContentRiskTest {

    @Test
    fun everyContentTypeHasASpecificRiskNotice() {
        ScanContentType.entries.forEach { type ->
            val notice = ScanContentRisk.notice(type)
            assertTrue(notice.isNotBlank(), "notice for $type should not be blank")
        }
        assertTrue(ScanContentRisk.notice(ScanContentType.WEB_LINK).contains("浏览器"))
        assertTrue(ScanContentRisk.notice(ScanContentType.WIFI).contains("Wi-Fi"))
        assertTrue(ScanContentRisk.notice(ScanContentType.PHONE).contains("拨号"))
        assertTrue(ScanContentRisk.notice(ScanContentType.TEXT).contains("不会自动打开"))
    }

    @Test
    fun externalActionsRequireConfirmationWhilePlainTextDoesNot() {
        ScanContentType.entries.filter { it != ScanContentType.TEXT }.forEach { type ->
            val prompt = ScanContentRisk.actionPrompt(type)
            assertNotNull(prompt, "prompt for $type should exist")
            assertTrue(prompt.title.isNotBlank())
            assertTrue(prompt.message.isNotBlank())
            assertTrue(prompt.confirmLabel.isNotBlank())
        }
        assertNull(ScanContentRisk.actionPrompt(ScanContentType.TEXT))

        val link = ScanContentRisk.actionPrompt(ScanContentType.WEB_LINK)
        assertEquals(ScanContentRisk.openLinkPrompt(), link)
        assertEquals("打开链接", link?.confirmLabel)
        assertTrue(link?.message.orEmpty().contains("浏览器"))

        assertEquals(
            setOf("打开链接", "去连接", "保存联系人", "打开拨号盘", "打开短信应用", "打开邮件应用"),
            ScanContentType.entries.mapNotNull { ScanContentRisk.actionPrompt(it)?.confirmLabel }.toSet(),
        )
    }
}
