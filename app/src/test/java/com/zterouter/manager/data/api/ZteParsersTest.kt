package com.zterouter.manager.data.api

import com.zterouter.manager.data.model.ConnectionType
import com.zterouter.manager.data.model.FirmwareProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ZteParsersTest {

    @Test
    fun parseSessionTmpToken_decodesHexEscapes() {
        val html = """<script>var _sessionTmpToken = "\x31\x32\x33\x41\x42\x63";</script>"""
        assertEquals("123ABc", ZteParsers.parseSessionTmpToken(html))
    }

    @Test
    fun parseLoginToken_extractsXmlValue() {
        val xml = """<ajax_response_xml_root>84729163</ajax_response_xml_root>"""
        assertEquals("84729163", ZteParsers.parseLoginToken(xml))
    }

    @Test
    fun parseJsonSessToken_andErrors() {
        val okJson = """{"lockingTime":0,"loginErrMsg":"","sess_token":"abc123XYZ","login_need_refresh":true}"""
        assertEquals("abc123XYZ", ZteParsers.parseJsonSessToken(okJson))
        assertNull(ZteParsers.parseJsonLoginError(okJson))
        assertTrue(ZteParsers.parseLoginNeedRefresh(okJson))

        val errJson = """{"loginErrMsg":"User or password is wrong","sess_token":"tok"}"""
        assertEquals("User or password is wrong", ZteParsers.parseJsonLoginError(errJson))
    }

    @Test
    fun detectSessionTimeout_andErrorStatus() {
        assertTrue(ZteParsers.isSessionTimeout("<IF_ERRORSTR>SessionTimeout</IF_ERRORSTR>"))
        assertNull(ZteParsers.extractErrorStatus("<IF_ERRORSTR>SUCC</IF_ERRORSTR><IF_ERRORID>0</IF_ERRORID>"))
        assertEquals("InvalidParam", ZteParsers.extractErrorStatus("<IF_ERRORSTR>InvalidParam</IF_ERRORSTR>"))
    }

    @Test
    fun parseDevices_marksBlockedAndConnectionType() {
        val xml = """
            <ajax_response_xml_root>
                <OBJ_ACCESSDEV_ID>
                    <Instance>
                        <ParaName>HostName</ParaName><ParaValue>Ahmed-iPhone</ParaValue>
                        <ParaName>MACAddress</ParaName><ParaValue>a4:83:e7:21:44:10</ParaValue>
                        <ParaName>IPAddress</ParaName><ParaValue>192.168.1.2</ParaValue>
                        <ParaName>AliasName</ParaName><ParaValue>SSID5G</ParaValue>
                        <ParaName>Active</ParaName><ParaValue>1</ParaValue>
                    </Instance>
                    <Instance>
                        <ParaName>HostName</ParaName><ParaValue>Kids-Tablet</ParaValue>
                        <ParaName>MACAddress</ParaName><ParaValue>f4:f5:d8:12:9c:04</ParaValue>
                        <ParaName>IPAddress</ParaName><ParaValue>192.168.1.9</ParaValue>
                        <ParaName>Active</ParaName><ParaValue>0</ParaValue>
                    </Instance>
                </OBJ_ACCESSDEV_ID>
            </ajax_response_xml_root>
        """.trimIndent()

        val instances = ZteParsers.parseInstances(xml)
        val devices = ZteParsers.parseDevicesFromInstances(
            instances = instances,
            defaultConnection = ConnectionType.WIFI_2G,
            blockedMacs = setOf("F4:F5:D8:12:9C:04")
        )
        assertEquals(2, devices.size)
        assertEquals(ConnectionType.WIFI_5G, devices[0].connectionType)
        assertFalse(devices[0].isBlocked)
        assertTrue(devices[1].isBlocked)
        assertFalse(devices[1].isOnline)
    }

    @Test
    fun parseWifiBands_matchesPskByInstId() {
        val conf = """
            <Instance>
                <ParaName>_InstID</ParaName><ParaValue>DEV.WIFI.AP1</ParaValue>
                <ParaName>Enable</ParaName><ParaValue>1</ParaValue>
                <ParaName>ESSID</ParaName><ParaValue>WE_Home</ParaValue>
                <ParaName>ESSIDHideEnable</ParaName><ParaValue>1</ParaValue>
                <ParaName>Channel</ParaName><ParaValue>6</ParaValue>
            </Instance>
        """.trimIndent()
        val psk = """
            <Instance>
                <ParaName>_InstID</ParaName><ParaValue>DEV.WIFI.AP1.PSK1</ParaValue>
                <ParaName>KeyPassphrase</ParaName><ParaValue>Super@Pass123</ParaValue>
            </Instance>
        """.trimIndent()

        val bands = ZteParsers.parseWifiBands(conf, psk)
        assertEquals(1, bands.size)
        assertEquals("WE_Home", bands[0].ssid)
        assertEquals("Super@Pass123", bands[0].password)
        assertTrue(bands[0].hidden)
        assertEquals("6", bands[0].channel)
    }

    @Test
    fun parseRouterInfo_prefersConnectedWan() {
        val dev = """
            <ParaName>ModelName</ParaName><ParaValue>ZXHN H188A</ParaValue>
            <ParaName>SoftwareVer</ParaName><ParaValue>V1.0.0P3N12</ParaValue>
            <ParaName>UpTime</ParaName><ParaValue>90060</ParaValue>
            <ParaName>CpuUsage1</ParaName><ParaValue>27</ParaValue>
            <ParaName>MemUsage</ParaName><ParaValue>61</ParaValue>
        """.trimIndent()
        val wan = """
            <Instance>
                <ParaName>ConnStatus</ParaName><ParaValue>Connecting</ParaValue>
                <ParaName>IPAddress</ParaName><ParaValue>0.0.0.0</ParaValue>
            </Instance>
            <Instance>
                <ParaName>ConnStatus</ParaName><ParaValue>Connected</ParaValue>
                <ParaName>IPAddress</ParaName><ParaValue>197.54.1.22</ParaValue>
            </Instance>
        """.trimIndent()
        val dsl = """
            <ParaName>DownstreamCurrRate</ParaName><ParaValue>32400</ParaValue>
            <ParaName>UpstreamCurrRate</ParaName><ParaValue>4100</ParaValue>
            <ParaName>DownstreamNoiseMargin</ParaName><ParaValue>114</ParaValue>
        """.trimIndent()

        val info = ZteParsers.parseRouterInfo(dev, wan, dsl, FirmwareProfile.ZTE_LUA)
        assertEquals("ZXHN H188A", info.modelName)
        assertEquals("197.54.1.22", info.wanIp)
        assertEquals(32.4, info.downloadSpeedMbps, 0.01)
        assertEquals(4.1, info.uploadSpeedMbps, 0.01)
        assertEquals(11.4, info.snrDownDb!!, 0.01)
        assertEquals(27, info.cpuUsagePercent)
    }

    @Test
    fun parseLegacyHelpers() {
        val html = """
            createHiddenInput("Frm_Logintoken", "17");
            Transfer_meaning('ModelName','ZXHN H108N V2.5');
            Transfer_meaning('ESSID','TEData_Home');
        """.trimIndent()
        assertEquals("17", ZteParsers.parseLegacyLoginToken(html))
        val values = ZteParsers.parseLegacyTransferValues(html)
        assertEquals("ZXHN H108N V2.5", values["ModelName"])
        assertEquals("TEData_Home", values["ESSID"])
    }
}
