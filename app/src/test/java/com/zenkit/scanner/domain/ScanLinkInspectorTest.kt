package com.zenkit.scanner.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScanLinkInspectorTest {

    @Test
    fun normalHttpsLinkHasNoWarningsAndReportsTarget() {
        val inspection = ScanLinkInspector.inspect("https://Example.COM/path?q=1")
        assertNotNull(inspection)
        assertEquals("example.com", inspection.host)
        assertTrue(inspection.secure)
        assertTrue(inspection.warnings.isEmpty())
        assertEquals("example.com · HTTPS", inspection.targetLabel)
    }

    @Test
    fun wwwTextIsTreatedAsSecureLink() {
        val inspection = ScanLinkInspector.inspect("www.example.com/page")
        assertNotNull(inspection)
        assertEquals("www.example.com", inspection.host)
        assertTrue(inspection.secure)
        assertTrue(inspection.warnings.isEmpty())
        assertEquals("www.example.com · HTTPS", inspection.targetLabel)
    }

    @Test
    fun httpLinkWarnsAboutPlaintextTransport() {
        val inspection = ScanLinkInspector.inspect("http://example.com/login")
        assertNotNull(inspection)
        assertFalse(inspection.secure)
        assertEquals("example.com · HTTP 明文", inspection.targetLabel)
        assertTrue(inspection.warnings.any { it.contains("明文") }, "warnings=${inspection.warnings}")
    }

    @Test
    fun userInfoAtSignWarnsAboutDisguisedHost() {
        val inspection = ScanLinkInspector.inspect("https://trusted.com@evil.example/verify")
        assertNotNull(inspection)
        assertEquals("evil.example", inspection.host)
        assertTrue(inspection.warnings.any { it.contains("@") && it.contains("evil.example") }, "warnings=${inspection.warnings}")
    }

    @Test
    fun punycodeDomainIsFlagged() {
        val inspection = ScanLinkInspector.inspect("https://xn--pple-43d.com/")
        assertNotNull(inspection)
        assertTrue(inspection.warnings.any { it.contains("punycode") }, "warnings=${inspection.warnings}")
    }

    @Test
    fun ipLiteralConnectionIsFlagged() {
        val inspection = ScanLinkInspector.inspect("http://192.168.1.10:8080/admin")
        assertNotNull(inspection)
        assertEquals("192.168.1.10", inspection.host)
        assertTrue(inspection.warnings.any { it.contains("IP 地址") }, "warnings=${inspection.warnings}")
        assertTrue(inspection.warnings.any { it.contains("8080") }, "warnings=${inspection.warnings}")
    }

    @Test
    fun ipv6LiteralIsFlaggedAsIpConnection() {
        val inspection = ScanLinkInspector.inspect("https://[2001:db8::1]/")
        assertNotNull(inspection)
        assertTrue(inspection.warnings.any { it.contains("IP 地址") }, "warnings=${inspection.warnings}")
    }

    @Test
    fun standardPortsDoNotWarn() {
        val https = ScanLinkInspector.inspect("https://example.com:443/a")
        assertNotNull(https)
        assertTrue(https.warnings.isEmpty())
        val http = ScanLinkInspector.inspect("http://example.com:80/a")
        assertNotNull(http)
        assertTrue(http.warnings.none { it.contains("端口") })
        val custom = ScanLinkInspector.inspect("https://example.com:8443/a")
        assertNotNull(custom)
        assertTrue(custom.warnings.any { it.contains("8443") }, "warnings=${custom.warnings}")
    }

    @Test
    fun nonLinkTextReturnsNull() {
        assertNull(ScanLinkInspector.inspect("hello world"))
        assertNull(ScanLinkInspector.inspect("mailto:someone@example.com"))
        assertNull(ScanLinkInspector.inspect("WIFI:T:WPA;S:demo;P:12345678;;"))
    }
}
