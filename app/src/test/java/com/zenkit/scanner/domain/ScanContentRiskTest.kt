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

    @Test
    fun promptsPrefixTargetOnlyWhenProvided() {
        ScanContentType.entries.filter { it != ScanContentType.TEXT }.forEach { type ->
            val plain = ScanContentRisk.actionPrompt(type)
            val targeted = ScanContentRisk.actionPrompt(type, "示例目标")
            assertNotNull(plain)
            assertNotNull(targeted)
            assertTrue(!plain.message.startsWith("目标："), "plain prompt for $type should not carry target")
            assertTrue(targeted.message.startsWith("目标：示例目标\n"), "targeted prompt for $type should start with target")
            assertEquals(plain.title, targeted.title)
            assertEquals(plain.confirmLabel, targeted.confirmLabel)
            assertEquals(plain.message, targeted.message.removePrefix("目标：示例目标\n"))
            assertEquals(plain, ScanContentRisk.actionPrompt(type, "   "))
        }
        assertEquals(ScanContentRisk.actionPrompt(ScanContentType.WIFI, "Home"), ScanContentRisk.actionPrompt(ScanContentType.WIFI, " Home "))
    }

    @Test
    fun linkPromptForIncludesHostAndInspectorWarnings() {
        val plain = ScanContentRisk.linkPromptFor("https://example.com/a")
        assertEquals("确认打开外部链接？", plain.title)
        assertTrue(plain.message.startsWith("目标：example.com · HTTPS\n"))
        assertTrue(!plain.message.contains("风险提醒"))
        assertTrue(plain.message.contains("浏览器"))

        val risky = ScanContentRisk.linkPromptFor("http://trusted.com@evil.example/login")
        assertTrue(risky.message.startsWith("目标：evil.example · HTTP 明文\n"))
        assertTrue(risky.message.contains("风险提醒："))
        assertTrue(risky.message.contains("明文"))
        assertTrue(risky.message.contains("@"))

        assertEquals(ScanContentRisk.openLinkPrompt(), ScanContentRisk.linkPromptFor("not a link"))
    }
}
