package com.zenkit.scanner.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WifiQrParserTest {

    @Test
    fun parsesStandardWifiQr() {
        val credentials = WifiQrParser.parse("WIFI:T:WPA;S:ZenKit-5G;P:secret123;H:true;;")
        assertNotNull(credentials)
        assertEquals("ZenKit-5G", credentials.ssid)
        assertEquals("secret123", credentials.password)
        assertEquals("WPA", credentials.security)
        assertEquals("WPA", credentials.securityLabel)
        assertTrue(credentials.hidden)
        assertTrue(credentials.hasPassword)
        assertEquals("secret123", credentials.copyablePassword)
    }

    @Test
    fun handlesEscapedCharactersAndFieldOrder() {
        val credentials = WifiQrParser.parse("""WIFI:S:My\;Net\:1\\2;P:p\a\;ss,word;T:WPA2;""")
        assertNotNull(credentials)
        assertEquals("""My;Net:1\2""", credentials.ssid)
        assertEquals("""pa;ss,word""", credentials.password)
        assertEquals("WPA2", credentials.security)
        assertFalse(credentials.hidden)
    }

    @Test
    fun openNetworkHasNoCopyablePassword() {
        val credentials = WifiQrParser.parse("WIFI:T:nopass;S:Cafe WiFi;;")
        assertNotNull(credentials)
        assertEquals("Cafe WiFi", credentials.ssid)
        assertNull(credentials.password)
        assertFalse(credentials.hasPassword)
        assertNull(credentials.copyablePassword)
        assertEquals("开放网络", credentials.securityLabel)

        val noType = WifiQrParser.parse("WIFI:S:Guest;P:;")
        assertNotNull(noType)
        assertNull(noType.copyablePassword)
        assertEquals("开放网络", noType.securityLabel)
    }

    @Test
    fun rejectsNonWifiOrMissingSsid() {
        assertNull(WifiQrParser.parse("https://example.com"))
        assertNull(WifiQrParser.parse("WIFI:T:WPA;P:123456;;"))
        assertNull(WifiQrParser.parse("WIFI:S:   ;P:123;;"))
        assertNull(WifiQrParser.parse(""))
    }

    @Test
    fun parsesCaseInsensitivePrefixAndUnicodeSsid() {
        val credentials = WifiQrParser.parse("wifi:t:WPA2-PSK;s:咖啡店 WiFi;p:密码 123;h:TRUE;;")
        assertNotNull(credentials)
        assertEquals("咖啡店 WiFi", credentials.ssid)
        assertEquals("密码 123", credentials.password)
        assertEquals("WPA2-PSK", credentials.securityLabel)
        assertTrue(credentials.hidden)
    }

    @Test
    fun ignoresIncompleteTokensAndKeepsEscapedTrailingSemicolon() {
        val credentials = WifiQrParser.parse("WIFI:;S:Office;:nokey;P:pa\\;;")
        assertNotNull(credentials)
        assertEquals("Office", credentials.ssid)
        assertEquals("pa;", credentials.password)
        assertNull(WifiQrParser.parse("WIFI:S:;P:123;;"))
    }
}
