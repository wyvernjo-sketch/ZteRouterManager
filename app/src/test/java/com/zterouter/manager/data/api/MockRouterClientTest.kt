package com.zterouter.manager.data.api

import com.zterouter.manager.data.model.DnsConfig
import com.zterouter.manager.data.model.DnsPreset
import com.zterouter.manager.data.model.FirmwareProfile
import com.zterouter.manager.data.model.RouterCredentials
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MockRouterClientTest {

    @Test
    fun demoMode_supportsFullInteractiveFlow() = runTest {
        val client = MockRouterClient(simulateLatencyMs = 0L)
        val initial = client.connect(RouterCredentials(profile = FirmwareProfile.DEMO)).getOrThrow()
        assertTrue(initial.info.isDemo)
        assertTrue(initial.devices.isNotEmpty())
        assertTrue(initial.dns.isAdultProtectionEnabled)

        val target = initial.devices.first { !it.isBlocked }
        client.setDeviceBlocked(target.mac, true, target.name).getOrThrow()
        val afterBlock = client.refresh().getOrThrow()
        assertTrue(afterBlock.devices.first { it.mac == target.mac }.isBlocked)

        client.setDeviceSpeedLimit(target.mac, 3, 1).getOrThrow()
        val afterLimit = client.refresh().getOrThrow()
        assertEquals(3, afterLimit.devices.first { it.mac == target.mac }.downloadLimitMbps)

        val wifi = afterLimit.wifiBands.first()
        client.updateWifiBand(wifi.copy(hidden = true, password = "NewStrong@2026")).getOrThrow()
        val afterWifi = client.refresh().getOrThrow()
        assertTrue(afterWifi.wifiBands.first().hidden)
        assertEquals("NewStrong@2026", afterWifi.wifiBands.first().password)

        client.setDnsConfig(DnsConfig(DnsPreset.ISP_DEFAULT.primary, DnsPreset.ISP_DEFAULT.secondary, false)).getOrThrow()
        val afterDns = client.refresh().getOrThrow()
        assertFalse(afterDns.dns.isAdultProtectionEnabled)

        client.setBlockedDomains(listOf("tiktok.com", "spam.net")).getOrThrow()
        val afterDomains = client.refresh().getOrThrow()
        assertEquals(listOf("tiktok.com", "spam.net"), afterDomains.blockedDomains)
    }
}
