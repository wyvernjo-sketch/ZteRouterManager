package com.zterouter.manager.util

import com.zterouter.manager.data.model.DeviceKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkUtilsTest {

    @Test
    fun validateIpv4() {
        assertTrue(NetworkUtils.isValidIpv4("1.1.1.3"))
        assertTrue(NetworkUtils.isValidIpv4("192.168.1.1"))
        assertFalse(NetworkUtils.isValidIpv4("999.1.1.1"))
        assertFalse(NetworkUtils.isValidIpv4("not-an-ip"))
    }

    @Test
    fun validateAndNormalizeMac() {
        assertTrue(NetworkUtils.isValidMac("aa:bb:cc:dd:ee:ff"))
        assertTrue(NetworkUtils.isValidMac("AA-BB-CC-DD-EE-FF"))
        assertTrue(NetworkUtils.isValidMac("aabbccddeeff"))
        assertFalse(NetworkUtils.isValidMac("AA:BB:CC"))
        assertEquals("AA:BB:CC:DD:EE:FF", NetworkUtils.normalizeMac("aa-bb-cc-dd-ee-ff"))
        assertEquals("AA:BB:CC:DD:EE:FF", NetworkUtils.normalizeMac("aabbccddeeff"))
    }

    @Test
    fun normalizeAndValidateDomain() {
        assertEquals("tiktok.com", NetworkUtils.normalizeDomain("https://www.tiktok.com/feed?x=1"))
        assertTrue(NetworkUtils.isValidDomain("https://www.example.com/path"))
        assertFalse(NetworkUtils.isValidDomain("not a domain"))
    }

    @Test
    fun passwordStrengthAndQr() {
        assertEquals(0, NetworkUtils.passwordStrengthScore("12345"))
        assertEquals(4, NetworkUtils.passwordStrengthScore("MyHome@2026#"))
        assertEquals(14, NetworkUtils.generateStrongPassword(14).length)
        assertEquals(
            "WIFI:T:WPA;S:WE_Home;P:Pass\\;123;H:true;;",
            NetworkUtils.buildWifiQrPayload("WE_Home", "Pass;123", true, "WPA2-PSK")
        )
    }

    @Test
    fun inferDeviceKindAndUptime() {
        assertEquals(DeviceKind.PHONE, NetworkUtils.inferDeviceKind("Redmi-Note-12"))
        assertEquals(DeviceKind.TV, NetworkUtils.inferDeviceKind("Samsung Smart TV"))
        assertEquals(DeviceKind.CONSOLE, NetworkUtils.inferDeviceKind("PS5-Living"))
        assertEquals("1ي 1س 1د", NetworkUtils.formatUptimeAr(90060))
    }
}
