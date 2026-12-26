package com.zterouter.manager.data.api

import com.zterouter.manager.data.model.DnsConfig
import com.zterouter.manager.data.model.FirmwareProfile
import com.zterouter.manager.data.model.RouterCredentials
import com.zterouter.manager.util.NetworkUtils
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ZteLuaRouterClientTest {

    private lateinit var server: MockWebServer
    private var lastLoginPassword: String = ""
    private var lastViewBeforeWifi: String = ""
    private var lastDnsBody: String = ""
    private var lastMacFilterBody: String = ""

    @Before
    fun setUp() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                val body = request.body.readUtf8()
                return when {
                    path.startsWith("/?_type=loginData&_tag=login_entry") && request.method == "GET" ->
                        MockResponse().setBody("""{"sess_token":"initTok","loginErrMsg":""}""")

                    path.startsWith("/?_type=loginData&_tag=login_token") ->
                        MockResponse().setBody("<ajax_response_xml_root>554433</ajax_response_xml_root>")

                    path.startsWith("/?_type=loginData&_tag=login_entry") && request.method == "POST" -> {
                        lastLoginPassword = body
                        MockResponse()
                            .addHeader("Set-Cookie", "SID=abc123; Path=/")
                            .setBody("""{"sess_token":"authTok","login_need_refresh":true,"loginErrMsg":""}""")
                    }

                    path == "/" ->
                        MockResponse().setBody("""var _sessionTmpToken = "\x63\x73\x72\x66\x31";""")

                    path.startsWith("/?_type=menuView&_tag=") -> {
                        lastViewBeforeWifi = path
                        MockResponse().setBody("""var _sessionTmpToken = "\x63\x73\x72\x66\x32";""")
                    }

                    path.contains("devmgr_statusmgr_lua.lua") ->
                        MockResponse().setBody(
                            """<ParaName>ModelName</ParaName><ParaValue>ZXHN H188A</ParaValue>
                               <ParaName>SoftwareVer</ParaName><ParaValue>V1.0.0</ParaValue>
                               <ParaName>UpTime</ParaName><ParaValue>3600</ParaValue>"""
                        )

                    path.contains("accessdev_ssiddev_lua.lua") ->
                        MockResponse().setBody(
                            """<Instance>
                               <ParaName>HostName</ParaName><ParaValue>Phone-Test</ParaValue>
                               <ParaName>MACAddress</ParaName><ParaValue>AA:BB:CC:11:22:33</ParaValue>
                               <ParaName>IPAddress</ParaName><ParaValue>192.168.1.50</ParaValue>
                               <ParaName>Active</ParaName><ParaValue>1</ParaValue>
                               </Instance>"""
                        )

                    path.contains("wlan_wlanbasicadconf_lua.lua") && request.method == "GET" ->
                        MockResponse().setBody(
                            """<Instance>
                               <ParaName>_InstID</ParaName><ParaValue>DEV.WIFI.AP1</ParaValue>
                               <ParaName>ESSID</ParaName><ParaValue>MyHome</ParaValue>
                               <ParaName>Enable</ParaName><ParaValue>1</ParaValue>
                               <ParaName>ESSIDHideEnable</ParaName><ParaValue>0</ParaValue>
                               </Instance>"""
                        )

                    path.contains("wlan_wlanpsk_lua.lua") && request.method == "GET" ->
                        MockResponse().setBody(
                            """<Instance>
                               <ParaName>_InstID</ParaName><ParaValue>DEV.WIFI.AP1.PSK1</ParaValue>
                               <ParaName>KeyPassphrase</ParaName><ParaValue>Secret1234</ParaValue>
                               </Instance>"""
                        )

                    path.contains("dhcp4s_dhcps_lua.lua") && request.method == "POST" -> {
                        lastDnsBody = body
                        MockResponse().setBody("<IF_ERRORSTR>SUCC</IF_ERRORSTR>")
                    }

                    path.contains("wlan_macfilter_lua.lua") && request.method == "POST" -> {
                        lastMacFilterBody = body
                        MockResponse().setBody("<IF_ERRORSTR>SUCC</IF_ERRORSTR>")
                    }

                    else -> MockResponse().setBody("<IF_ERRORSTR>SUCC</IF_ERRORSTR>")
                }
            }
        }
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun connectAndControlRouter_usesSha256AndCsrfToken() = runTest {
        val client = ZteLuaRouterClient(schemeOverride = "http")
        val creds = RouterCredentials(
            host = "${server.hostName}:${server.port}",
            username = "admin",
            password = "MyRouterPassword",
            profile = FirmwareProfile.ZTE_LUA
        )

        val result = client.connect(creds)
        assertTrue(result.isSuccess)

        val expectedHash = NetworkUtils.sha256Hex("MyRouterPassword554433")
        assertTrue("Expected hashed password in login body", lastLoginPassword.contains(expectedHash))

        val snap = result.getOrThrow()
        assertEquals("ZXHN H188A", snap.info.modelName)
        assertEquals(1, snap.devices.size)
        assertEquals("MyHome", snap.wifiBands.first().ssid)
        assertEquals("Secret1234", snap.wifiBands.first().password)

        val dnsRes = client.setDnsConfig(DnsConfig("1.1.1.3", "1.0.0.3", true))
        assertTrue(dnsRes.isSuccess)
        assertTrue(lastDnsBody.contains("DNSServer1=1.1.1.3"))
        assertTrue(lastDnsBody.contains("_sessionTOKEN=csrf2"))

        val blockRes = client.setDeviceBlocked("aa:bb:cc:11:22:33", true, "Phone-Test")
        assertTrue(blockRes.isSuccess)
        assertTrue(lastMacFilterBody.contains("MACAddress=AA%3ABB%3ACC%3A11%3A22%3A33"))
        assertTrue(lastMacFilterBody.contains("_sessionTOKEN=csrf2"))
    }
}
