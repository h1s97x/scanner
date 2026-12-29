package com.zenkit.scanner.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ContactActionParserTest {

    @Test
    fun parsesVCardWithFoldAndCommonFields() {
        val raw = """
            BEGIN:VCARD
            VERSION:3.0
            FN:张三
            N:张;三;;;
            ORG:ZenKit\, Inc.
            TITLE:工程师
            item1.TEL;TYPE=CELL:+86 138 0000 0000
            TEL;TYPE=WORK:010-12345678
            EMAIL;TYPE=INTERNET:zhangsan@example.com
            NOTE:第一行
             续行内容
            END:VCARD
        """.trimIndent()

        val info = ContactActionParser.parseVCard(raw)
        assertNotNull(info)
        assertEquals("张三", info.name)
        assertEquals(listOf("+8613800000000", "010-12345678"), info.phones)
        assertEquals(listOf("zhangsan@example.com"), info.emails)
        assertEquals("ZenKit, Inc.", info.org)
        assertEquals("工程师", info.title)

        // 没有 FN 时用 N 拼出姓名
        val fromN = ContactActionParser.parseVCard("BEGIN:VCARD\nN:李;明;;;\nEND:VCARD")
        assertNotNull(fromN)
        assertEquals("明 李", fromN.name)
    }

    @Test
    fun exposesPrimaryContactFieldsAndFirstWinsDuplicates() {
        val info = ContactActionParser.parseVCard(
            "BEGIN:VCARD\nFN:甲\nFN:乙\nN:张;三;;;\nORG:First\nORG:Second\nTITLE:One\nTITLE:Two\n" +
                "TEL:+8613800000000\nTEL:+8613900000000\nEMAIL:a@b.com\nEMAIL:c@d.com\nEND:VCARD",
        )
        assertNotNull(info)
        assertEquals("甲", info.name)
        assertEquals("+8613800000000", info.primaryPhone)
        assertEquals("a@b.com", info.primaryEmail)
        assertEquals("First", info.org)
        assertEquals("One", info.title)
        assertTrue(!info.isEmpty)

        val empty = ContactInfo()
        assertNull(empty.primaryPhone)
        assertNull(empty.primaryEmail)
    }

    @Test
    fun rejectsEmptyOrNonVCardContent() {
        assertNull(ContactActionParser.parseVCard("hello"))
        assertNull(ContactActionParser.parseVCard("BEGIN:VCARD\nVERSION:3.0\nEND:VCARD"))
    }

    @Test
    fun parsesTelNumbers() {
        assertEquals("+8613800000000", ContactActionParser.parsePhone("TEL:+86 138 0000 0000"))
        assertEquals("10086", ContactActionParser.parsePhone("tel:10086;ext=1"))
        assertNull(ContactActionParser.parsePhone("TEL:"))
        assertNull(ContactActionParser.parsePhone("https://example.com"))
    }

    @Test
    fun handlesMixedCaseTelPrefixAndDuplicatePhones() {
        val info = ContactActionParser.parseVCard(
            "BEGIN:VCARD\nTEL;TYPE=CELL:Tel:+86 138\nTEL:TEL:+86138\nEMAIL:bad-email\nEND:VCARD",
        )
        assertNotNull(info)
        assertEquals(listOf("+86138"), info.phones)
        assertTrue(info.emails.isEmpty())
        assertEquals("+86999888", ContactActionParser.parsePhone("Tel:+86 999 888"))
    }

    @Test
    fun unescapesVCardTextInSinglePass() {
        val info = ContactActionParser.parseVCard(
            "BEGIN:VCARD\nFN:Line1\\nLine2\nORG:Path\\\\n\nTITLE:A\\;B\\,C\nN:C:\\temp\r\nEND:VCARD",
        )
        assertNotNull(info)
        assertEquals("Line1\nLine2", info.name)
        assertEquals("Path\\n", info.org)
        assertEquals("A;B,C", info.title)
    }

    @Test
    fun parsesSmsFormats() {
        assertEquals(SmsInfo("10086", "查话费"), ContactActionParser.parseSms("SMSTO:10086:查话费"))
        assertEquals(SmsInfo("10086", null), ContactActionParser.parseSms("SMSTO:10086"))
        assertEquals(
            SmsInfo("10086", "查 话费"),
            ContactActionParser.parseSms("SMS:10086?body=%E6%9F%A5+%E8%AF%9D%E8%B4%B9"),
        )
        assertNull(ContactActionParser.parseSms("SMS:"))
        // 非法百分号编码回退原文，不抛异常
        assertEquals(SmsInfo("10086", "%E4%ZZ"), ContactActionParser.parseSms("SMS:10086?body=%E4%ZZ"))
        assertEquals(SmsInfo("10086", null), ContactActionParser.parseSms("SMS:10086?body=   "))
        assertEquals(SmsInfo("10086", null), ContactActionParser.parseSms("SMSTO:10086:   "))
        assertNull(ContactActionParser.parseSms("SMSTO:   :body"))
        assertNull(ContactActionParser.parseSms("https://example.com"))
    }

    @Test
    fun parsesMailtoAndBareEmail() {
        assertEquals(
            EmailInfo("hi@example.com", "主题", "正文 内容"),
            ContactActionParser.parseEmail("MAILTO:hi@example.com?subject=%E4%B8%BB%E9%A2%98&body=%E6%AD%A3%E6%96%87+%E5%86%85%E5%AE%B9"),
        )
        assertEquals(EmailInfo("hi@example.com"), ContactActionParser.parseEmail("hi@example.com"))
        assertNull(ContactActionParser.parseEmail("MAILTO:not-an-email"))
        assertNull(ContactActionParser.parseEmail("plain text"))
        assertEquals(EmailInfo("hi@example.com"), ContactActionParser.parseEmail("MAILTO:bad,a@b,hi@example.com"))
        assertEquals(EmailInfo("hi@example.com", null, null), ContactActionParser.parseEmail("mailto:hi@example.com?subject=&body="))
        assertNull(ContactActionParser.parseEmail("MAILTO:"))
    }
}
