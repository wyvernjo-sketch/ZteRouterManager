package com.zterouter.manager.data.api

import com.zterouter.manager.data.model.ConnectedDevice
import com.zterouter.manager.data.model.ConnectionType
import com.zterouter.manager.data.model.DiagnosticEntry
import com.zterouter.manager.data.model.DnsConfig
import com.zterouter.manager.data.model.FirmwareProfile
import com.zterouter.manager.data.model.QosConfig
import com.zterouter.manager.data.model.RouterCapabilities
import com.zterouter.manager.data.model.RouterCredentials
import com.zterouter.manager.data.model.RouterException
import com.zterouter.manager.data.model.RouterInfo
import com.zterouter.manager.data.model.RouterSnapshot
import com.zterouter.manager.data.model.WifiBandConfig
import com.zterouter.manager.util.NetworkUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

/**
 * Client for legacy ZTE ZXHN `.gch` firmware (e.g. ZXHN H108N V2.5, H168N V3.1).
 * Uses classic `getpage.gch` form submission with `Frm_Logintoken`.
 */
class ZteGchRouterClient(
    private val schemeOverride: String? = null
) : RouterClient {

    override val isDemo: Boolean = false

    override val capabilities: RouterCapabilities = RouterCapabilities(
        supportsWifiConfig = true,
        supportsHideSsid = true,
        supportsMacBlocking = true,
        supportsDnsConfig = true,
        supportsUrlFilter = true,
        supportsPerDeviceSpeedLimit = false,
        supportsPerDeviceDataQuota = false,
        supportsReboot = true,
        supportsQos = false,
        supportsGuestWifi = false,
        noteAr = "موديلات ZTE الكلاسيكية (.gch) مثل H108N قد تختلف فيها أسماء الصفحات حسب إصدار WE/TE-Data. لو عملية ما اشتغلتش، استخدم زر فتح صفحة الراوتر الرسمية من داخل التطبيق."
    )

    private val cookieStore = ConcurrentHashMap<String, MutableList<Cookie>>()
    private val cookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val existing = cookieStore.getOrPut(url.host) { mutableListOf() }
            synchronized(existing) {
                cookies.forEach { c ->
                    existing.removeAll { it.name == c.name }
                    existing.add(c)
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val list = cookieStore[url.host] ?: return emptyList()
            synchronized(list) { return list.toList() }
        }
    }

    private val http: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val mutex = Mutex()
    private val diagnostics = CopyOnWriteArrayList<DiagnosticEntry>()
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    private var baseUrl: String = "http://192.168.1.1"
    private var credentials: RouterCredentials? = null
    private var loggedIn: Boolean = false

    override fun getBaseUrl(): String = baseUrl

    override fun getDiagnostics(): List<DiagnosticEntry> = diagnostics.toList()

    private fun logDiag(method: String, path: String, code: Int?, summary: String) {
        if (diagnostics.size > 60) diagnostics.removeAt(0)
        diagnostics.add(DiagnosticEntry(timeFormat.format(Date()), method, path, code, summary))
    }

    override suspend fun connect(credentials: RouterCredentials): Result<RouterSnapshot> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    val host = NetworkUtils.normalizeHost(credentials.host)
                    baseUrl = "${schemeOverride ?: "http"}://$host"
                    this@ZteGchRouterClient.credentials = credentials
                    cookieStore.clear()
                    loginLocked(credentials)
                    Result.success(fetchSnapshotLocked())
                } catch (e: RouterException) {
                    Result.failure(e)
                } catch (e: Exception) {
                    Result.failure(RouterException("تعذر الاتصال براوتر ZTE الكلاسيكي: ${e.message}", cause = e))
                }
            }
        }

    override suspend fun refresh(): Result<RouterSnapshot> = withContext(Dispatchers.IO) {
        mutex.withLock {
            try {
                if (!loggedIn && credentials != null) {
                    loginLocked(credentials!!)
                }
                Result.success(fetchSnapshotLocked())
            } catch (e: Exception) {
                Result.failure(RouterException("فشل تحديث البيانات: ${e.message}", cause = e))
            }
        }
    }

    override suspend fun logout() {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                if (loggedIn) {
                    runCatching {
                        execPost("/", FormBody.Builder().add("logout", "1").build())
                    }
                    loggedIn = false
                    cookieStore.clear()
                }
            }
        }
    }

    override suspend fun setDeviceBlocked(mac: String, blocked: Boolean, deviceName: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    val normalizedMac = NetworkUtils.normalizeMac(mac)
                    val macParts = normalizedMac.split(":")
                    if (macParts.size != 6) {
                        return@withLock Result.failure(RouterException("عنوان MAC غير صالح"))
                    }
                    val body = FormBody.Builder()
                        .add("IF_ACTION", if (blocked) "new" else "delete")
                        .add("IF_ERRORSTR", "SUCC")
                        .add("IF_ERRORPARAM", "SUCC")
                        .add("IF_ERRORTYPE", "-1")
                        .add("Name", deviceName.take(20).ifBlank { "Device" })
                        .add("MACAddress", normalizedMac)
                        .add("Enable", "1")
                        .build()
                    execPost("/getpage.gch?pid=1002&nextpage=net_wlan_macfilter_t.gch", body)
                    Result.success(Unit)
                } catch (e: Exception) {
                    Result.failure(RouterException("تعذر تعديل MAC Filter على الراوتر الكلاسيكي: ${e.message}", cause = e))
                }
            }
        }

    override suspend fun setDeviceSpeedLimit(mac: String, downloadLimitMbps: Int?, uploadLimitMbps: Int?): Result<Unit> =
        Result.failure(RouterException("موديلات ZTE الكلاسيكية (.gch) لا تدعم تحديد السرعة لكل جهاز.", isUnsupported = true))

    override suspend fun updateWifiBand(config: WifiBandConfig): Result<Unit> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    val basicBody = FormBody.Builder()
                        .add("IF_ACTION", "apply")
                        .add("Enable", if (config.enabled) "1" else "0")
                        .add("ESSID", config.ssid)
                        .add("ESSIDHideEnable", if (config.hidden) "1" else "0")
                        .add("Channel", if (config.channel.equals("Auto", true)) "0" else config.channel)
                        .build()
                    execPost("/getpage.gch?pid=1002&nextpage=net_wlan_conf1_t.gch", basicBody)

                    val secBody = FormBody.Builder()
                        .add("IF_ACTION", "apply")
                        .add("BeaconType", "11i")
                        .add("KeyPassphrase", config.password)
                        .build()
                    execPost("/getpage.gch?pid=1002&nextpage=net_wlan_secrity1_t.gch", secBody)
                    Result.success(Unit)
                } catch (e: Exception) {
                    Result.failure(RouterException("تعذر تحديث الواي فاي: ${e.message}", cause = e))
                }
            }
        }

    override suspend fun setDnsConfig(config: DnsConfig): Result<Unit> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    val body = FormBody.Builder()
                        .add("IF_ACTION", "apply")
                        .add("DNSServers1", config.primaryDns.ifBlank { "0.0.0.0" })
                        .add("DNSServers2", config.secondaryDns.ifBlank { "0.0.0.0" })
                        .add("DnsEnable", if (config.primaryDns.isNotBlank()) "1" else "0")
                        .build()
                    execPost("/getpage.gch?pid=1002&nextpage=net_dhcp_dynamic_t.gch", body)
                    Result.success(Unit)
                } catch (e: Exception) {
                    Result.failure(RouterException("تعذر تعديل DNS: ${e.message}", cause = e))
                }
            }
        }

    override suspend fun setBlockedDomains(domains: List<String>): Result<Unit> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    domains.forEach { domain ->
                        val body = FormBody.Builder()
                            .add("IF_ACTION", "new")
                            .add("Url", NetworkUtils.normalizeDomain(domain))
                            .add("Enable", "1")
                            .build()
                        execPost("/getpage.gch?pid=1002&nextpage=sec_url_filter_t.gch", body)
                    }
                    Result.success(Unit)
                } catch (e: Exception) {
                    Result.failure(RouterException("تعذر تحديث حظر المواقع: ${e.message}", cause = e))
                }
            }
        }

    override suspend fun setQosConfig(config: QosConfig): Result<Unit> =
        Result.failure(RouterException("إدارة QoS غير موحدة في الموديلات الكلاسيكية. يمكنك تعديلها من صفحة الراوتر الرسمية.", isUnsupported = true))

    override suspend fun reboot(): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            try {
                val body = FormBody.Builder()
                    .add("IF_ACTION", "devrestart")
                    .add("IF_ERRORSTR", "SUCC")
                    .build()
                execPost("/getpage.gch?pid=1002&nextpage=manager_dev_conf_t.gch", body)
                loggedIn = false
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(RouterException("تعذر إعادة تشغيل الراوتر: ${e.message}", cause = e))
            }
        }
    }

    private fun loginLocked(creds: RouterCredentials) {
        val landing = execGet("/")
        val token = ZteParsers.parseLegacyLoginToken(landing)
        val rnd = System.currentTimeMillis().toString().takeLast(6)
        val formBuilder = FormBody.Builder()
            .add("frashnum", "")
            .add("action", "login")
            .add("Username", creds.username.trim())
            .add("Password", creds.password)
            .add("Frm_Logintoken", token ?: "0")
            .add("Frm_Username", creds.username.trim())
            .add("Frm_Password", creds.password)
            .add("UserRandomNum", rnd)
        val resp = execPost("/", formBuilder.build())
        if (resp.contains("Frm_Login") && (resp.contains("incorrect", true) || resp.contains("error", true))) {
            throw RouterException("اسم المستخدم أو كلمة المرور غير صحيحة.", isAuthError = true)
        }
        loggedIn = true
    }

    private fun fetchSnapshotLocked(): RouterSnapshot {
        val statusHtml = runCatching { execGet("/getpage.gch?pid=1002&nextpage=status_dev_info_t.gch") }.getOrDefault("")
        val statusMap = ZteParsers.parseLegacyTransferValues(statusHtml)

        val dslHtml = runCatching { execGet("/getpage.gch?pid=1002&nextpage=status_dsl_info_t.gch") }.getOrDefault("")
        val dslMap = ZteParsers.parseLegacyTransferValues(dslHtml)

        val wifiHtml = runCatching { execGet("/getpage.gch?pid=1002&nextpage=net_wlan_conf1_t.gch") }.getOrDefault("")
        val wifiMap = ZteParsers.parseLegacyTransferValues(wifiHtml)

        val secHtml = runCatching { execGet("/getpage.gch?pid=1002&nextpage=net_wlan_secrity1_t.gch") }.getOrDefault("")
        val secMap = ZteParsers.parseLegacyTransferValues(secHtml)

        val dhcpHtml = runCatching { execGet("/getpage.gch?pid=1002&nextpage=net_dhcp_dynamic_t.gch") }.getOrDefault("")
        val dhcpMap = ZteParsers.parseLegacyTransferValues(dhcpHtml)

        val downKbps = dslMap["DownRate"]?.toDoubleOrNull() ?: dslMap["DownstreamCurrRate"]?.toDoubleOrNull() ?: 0.0
        val upKbps = dslMap["UpRate"]?.toDoubleOrNull() ?: dslMap["UpstreamCurrRate"]?.toDoubleOrNull() ?: 0.0

        val info = RouterInfo(
            modelName = statusMap["ModelName"] ?: "ZTE Legacy (.gch)",
            firmwareVersion = statusMap["SoftwareVer"] ?: "غير معروف",
            serialNumber = statusMap["SerialNumber"] ?: "",
            wanIp = statusMap["IPAddress"] ?: "—",
            wanStatus = if (statusHtml.isNotBlank()) "متصل" else "غير معروف",
            uptimeText = "—",
            downloadSpeedMbps = downKbps / 1000.0,
            uploadSpeedMbps = upKbps / 1000.0,
            detectedProfile = FirmwareProfile.ZTE_GCH,
            isDemo = false
        )

        val wifiBands = listOf(
            WifiBandConfig(
                id = "IGD.LD1.WLAN1",
                bandLabel = "2.4 GHz",
                enabled = wifiMap["Enable"] != "0",
                ssid = wifiMap["ESSID"] ?: "WiFi_Home",
                password = secMap["KeyPassphrase"] ?: "",
                hidden = wifiMap["ESSIDHideEnable"] == "1",
                channel = wifiMap["Channel"]?.takeIf { it != "0" } ?: "Auto"
            )
        )

        val dns = DnsConfig(
            primaryDns = dhcpMap["DNSServers1"]?.takeUnless { it == "0.0.0.0" }.orEmpty(),
            secondaryDns = dhcpMap["DNSServers2"]?.takeUnless { it == "0.0.0.0" }.orEmpty()
        )

        val devices = extractLegacyDevices(dhcpHtml)

        return RouterSnapshot(
            info = info,
            capabilities = capabilities,
            devices = devices,
            wifiBands = wifiBands,
            dns = dns,
            blockedDomains = emptyList(),
            qos = QosConfig()
        )
    }

    private fun extractLegacyDevices(html: String): List<ConnectedDevice> {
        val map = ZteParsers.parseLegacyTransferValues(html)
        val devices = mutableListOf<ConnectedDevice>()
        for (i in 0 until 32) {
            val mac = map["MACAddr$i"] ?: map["MACAddress$i"] ?: continue
            if (!NetworkUtils.isValidMac(mac)) continue
            val norm = NetworkUtils.normalizeMac(mac)
            val ip = map["IPAddr$i"] ?: map["IPAddress$i"] ?: "—"
            val name = map["HostName$i"]?.ifBlank { norm } ?: norm
            devices.add(
                ConnectedDevice(
                    id = norm,
                    name = name,
                    mac = norm,
                    ip = ip,
                    connectionType = ConnectionType.WIFI_2G,
                    isOnline = true,
                    kind = NetworkUtils.inferDeviceKind(name, norm)
                )
            )
        }
        return devices
    }

    private fun execGet(path: String): String {
        val req = Request.Builder().url(baseUrl + path).get().build()
        http.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            logDiag("GET", path, resp.code, "${body.length} bytes")
            if (!resp.isSuccessful) throw RouterException("HTTP ${resp.code} على $path")
            return body
        }
    }

    private fun execPost(path: String, formBody: FormBody): String {
        val req = Request.Builder().url(baseUrl + path).post(formBody).build()
        http.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            logDiag("POST", path, resp.code, "${body.length} bytes")
            if (!resp.isSuccessful) throw RouterException("HTTP ${resp.code} على $path")
            return body
        }
    }
}
