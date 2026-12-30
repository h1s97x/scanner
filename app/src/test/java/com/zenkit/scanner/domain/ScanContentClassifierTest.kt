package com.zenkit.scanner.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScanContentClassifierTest {

    @Test
    fun acceptsOnlyValidHttpAndHttpsLinks() {
        assertEquals("https://example.com/a?b=1", ScanContentClassifier.httpUrl("  https://example.com/a?b=1  "))
        assertEquals("http://example.com", ScanContentClassifier.httpUrl("http://example.com"))
        assertEquals("HTTPS://EXAMPLE.COM/Path", ScanContentClassifier.httpUrl("HTTPS://EXAMPLE.COM/Path"))
        assertEquals("https://例子.测试/路径", ScanContentClassifier.httpUrl("https://例子.测试/路径"))
        assertEquals("https://www.example.com", ScanContentClassifier.httpUrl("  www.example.com  "))
        assertEquals("https://WWW.EXAMPLE.COM/path", ScanContentClassifier.httpUrl("WWW.EXAMPLE.COM/path"))
    }

    @Test
    fun rejectsNonWebOrMalformedLinks() {
        assertNull(ScanContentClassifier.httpUrl("javascript:alert(1)"))
        assertNull(ScanContentClassifier.httpUrl("ftp://example.com/file"))
        assertNull(ScanContentClassifier.httpUrl("file:///etc/passwd"))
        assertNull(ScanContentClassifier.httpUrl("intent://scan/#Intent;scheme=zxing;end"))
        assertNull(ScanContentClassifier.httpUrl("https://"))
        assertNull(ScanContentClassifier.httpUrl("https:///path"))
        assertNull(ScanContentClassifier.httpUrl("https://example.com/has space"))
        assertNull(ScanContentClassifier.httpUrl("www."))
        assertNull(ScanContentClassifier.httpUrl("example.com"))
        assertNull(ScanContentClassifier.httpUrl(""))
    }

    @Test
    fun classifiesCommonPayloadPrefixes() {
        assertEquals(ScanContentType.WEB_LINK, ScanContentClassifier.classify("https://example.com"))
        assertEquals(ScanContentType.WEB_LINK, ScanContentClassifier.classify("www.example.com"))
        assertEquals(ScanContentType.WIFI, ScanContentClassifier.classify("WIFI:T:WPA;S:Office;P:secret;;"))
        assertEquals(ScanContentType.CONTACT, ScanContentClassifier.classify("BEGIN:VCARD\nVERSION:3.0\nEND:VCARD"))
        assertEquals(ScanContentType.EMAIL, ScanContentClassifier.classify("mailto:hello@example.com"))
        assertEquals(ScanContentType.EMAIL, ScanContentClassifier.classify("hello@example.com"))
        assertEquals(ScanContentType.PHONE, ScanContentClassifier.classify("tel:+8613800138000"))
        assertEquals(ScanContentType.SMS, ScanContentClassifier.classify("SMSTO:10086:hello"))
        assertEquals(ScanContentType.TEXT, ScanContentClassifier.classify("6901234567892"))
        assertEquals(ScanContentType.TEXT, ScanContentClassifier.classify("普通文本"))
        assertEquals(ScanContentType.TEXT, ScanContentClassifier.classify("  "))
    }

    @Test
    fun scanResultExposesBadgeAndLinkPolicy() {
        val link = ScanResult("https://example.com/path", ScanFormat.QR_CODE)
        assertEquals("二维码 · 网页链接", link.badgeText)
        assertTrue(link.canOpenLink)
        assertEquals("https://example.com/path", link.webUrl)
        assertEquals("https://example.com/path", link.shareText)

        val text = ScanResult("hello", ScanFormat.EAN_13)
        assertEquals("EAN-13 · 文本", text.badgeText)
        assertFalse(text.canOpenLink)
        assertNull(text.webUrl)
        assertEquals("hello", text.shareText)

        val www = ScanResult("www.example.com/path", ScanFormat.QR_CODE)
        assertTrue(www.canOpenLink)
        assertEquals("https://www.example.com/path", www.webUrl)
        assertEquals(ScanContentType.WEB_LINK, www.contentType)
    }
}
