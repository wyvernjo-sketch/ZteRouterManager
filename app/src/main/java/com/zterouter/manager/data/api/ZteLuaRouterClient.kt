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
 * Client for modern ZTE ZXHN Lua web admin firmware
 * (e.g. WE/ISP H188A, H168N V3.5, H288A, H168A, H2640, F6600P).
 *
 * Implements ZTE's required flow:
 * 1) GET /?_type=loginData&_tag=login_entry -> sess_token
 * 2) GET /?_type=loginData&_tag=login_token -> XML login token
 * 3) POST /?_type=loginData&_tag=login_entry with SHA256(password + login_token)
 * 4) Pre-request GET /?_type=menuView&_tag=<view> before menuData calls to avoid SessionTimeout
 * 5) Extract hex-escaped _sessionTmpToken for POST mutations
 */
class ZteLuaRouterClient(
    private val schemeOverride: String? = null
) : RouterClient {

    override val isDemo: Boolean = false

    override val capabilities: RouterCapabilities = RouterCapabilities(
        supportsWifiConfig = true,
        supportsHideSsid = true,
        supportsMacBlocking = true,
        supportsDnsConfig = true,
        supportsUrlFilter = true,
        supportsPerDeviceSpeedLimit = false, // Most ISP ZTE Lua builds hide per-IP bandwidth caps
        supportsPerDeviceDataQuota = false,
        supportsReboot = true,
        supportsQos = true,
        supportsGuestWifi = false,
        noteAr = "راوترات ZTE الحديثة تدعم الواي فاي وإخفاء الشبكة وقطع النت (MAC Filter) والـ DNS وحجب الروابط. تحديد سرعة أو كوتا لكل جهاز يختلف حسب سوفتوير الشركة."
    )

    private val cookieStore = ConcurrentHashMap<String, MutableList<Cookie>>()
    private val cookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val existing = cookieStore.getOrPut(url.host) { mutableListOf() }
            synchronized(existing) {
                cookies.forEach { incoming ->
                    existing.removeAll { it.name == incoming.name }
                    existing.add(incoming)
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val list = cookieStore[url.host] ?: return emptyList()
            synchronized(list) {
                return list.toList()
            }
        }
    }

    private val http: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .build()

    private val mutex = Mutex()
    private val diagnostics = CopyOnWriteArrayList<DiagnosticEntry>()
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    private var baseUrl: String = "http://192.168.1.1"
    private var credentials: RouterCredentials? = null
    private var sessionToken: String = ""
    private var tmpSessionToken: String = ""
    private var loggedIn: Boolean = false
    private var cachedSnapshot: RouterSnapshot? = null

    override fun getBaseUrl(): String = baseUrl

    override fun getDiagnostics(): List<DiagnosticEntry> = diagnostics.toList()

    private fun logDiag(method: String, path: String, code: Int?, summary: String) {
        if (diagnostics.size > 60) {
            diagnostics.removeAt(0)
        }
        diagnostics.add(
            DiagnosticEntry(
                timestamp = timeFormat.format(Date()),
                method = method,
                path = path,
                statusCode = code,
                summary = summary
            )
        )
    }

    override suspend fun connect(credentials: RouterCredentials): Result<RouterSnapshot> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    val host = NetworkUtils.normalizeHost(credentials.host)
                    val scheme = schemeOverride ?: "http"
                    baseUrl = "$scheme://$host"
                    this@ZteLuaRouterClient.credentials = credentials
                    cookieStore.clear()
                    loginLocked(credentials)
                    val snapshot = fetchSnapshotLocked()
                    cachedSnapshot = snapshot
                    Result.success(snapshot)
                } catch (e: RouterException) {
                    Result.failure(e)
                } catch (e: Exception) {
                    logDiag("CONN", baseUrl, null, "Error: ${e.message}")
                    Result.failure(
                        RouterException(
                            "تعذر الاتصال بالراوتر على $baseUrl. تأكد إنك متصل بواي فاي البيت وإن العنوان صحيح.",
                            cause = e
                        )
                    )
                }
            }
        }

    override suspend fun refresh(): Result<RouterSnapshot> = withContext(Dispatchers.IO) {
        mutex.withLock {
            try {
                if (!loggedIn) {
                    val creds = credentials
                        ?: return@withLock Result.failure(RouterException("يرجى تسجيل الدخول أولاً", isAuthError = true))
                    loginLocked(creds)
                }
                val snapshot = fetchSnapshotLocked()
                cachedSnapshot = snapshot
                Result.success(snapshot)
            } catch (e: RouterException) {
                if (e.message?.contains("SessionTimeout", true) == true && credentials != null) {
                    try {
                        loginLocked(credentials!!)
                        val snapshot = fetchSnapshotLocked()
                        cachedSnapshot = snapshot
                        return@withLock Result.success(snapshot)
                    } catch (retryError: Exception) {
                        return@withLock Result.failure(retryError)
                    }
                }
                Result.failure(e)
            } catch (e: Exception) {
                Result.failure(RouterException("فشل تحديث بيانات الراوتر: ${e.message}", cause = e))
            }
        }
    }

    override suspend fun logout() {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                if (!loggedIn) return@withLock
                try {
                    val body = FormBody.Builder()
                        .add("IF_LogOff", "1")
                        .add("_sessionTOKEN", tmpSessionToken.ifBlank { sessionToken })
                        .build()
                    execPost("/?_type=loginData&_tag=logout_entry", body)
                } catch (_: Exception) {
                    // Best-effort logout to free ZTE's single admin session
                } finally {
                    loggedIn = false
                    sessionToken = ""
                    tmpSessionToken = ""
                    cookieStore.clear()
                }
            }
        }
    }

    override suspend fun setDeviceBlocked(
        mac: String,
        blocked: Boolean,
        deviceName: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            try {
                val normalizedMac = NetworkUtils.normalizeMac(mac)
                if (!NetworkUtils.isValidMac(normalizedMac)) {
                    return@withLock Result.failure(RouterException("عنوان MAC غير صالح"))
                }
                ensureView("netFilter") // Authorize MAC filter menu on Lua firmware
                val existingXml = runCatching {
                    execGet("/?_type=menuData&_tag=wlan_macfilter_lua.lua")
                }.getOrDefault("")
                val instances = ZteParsers.parseInstances(existingXml)

                if (blocked) {
                    val alreadyPresent = instances.any {
                        NetworkUtils.normalizeMac(it["MACAddress"] ?: it["SrcMacAddr"].orEmpty()) == normalizedMac
                    }
                    if (!alreadyPresent) {
                        val body = FormBody.Builder()
                            .add("IF_ACTION", "Apply")
                            .add("_InstID", "-1")
                            .add("Enable", "1")
                            .add("Mode", "1") // Deny list mode
                            .add("MACAddress", normalizedMac)
                            .add("Name", deviceName.take(24).ifBlank { "BlockedDevice" })
                            .add("_sessionTOKEN", activeToken())
                            .build()
                        val resp = execPost("/?_type=menuData&_tag=wlan_macfilter_lua.lua", body)
                        verifyMutationResponse(resp, "حظر الجهاز")
                    }
                } else {
                    val target = instances.firstOrNull {
                        NetworkUtils.normalizeMac(it["MACAddress"] ?: it["SrcMacAddr"].orEmpty()) == normalizedMac
                    }
                    val instId = target?.get("_InstID")
                    if (!instId.isNullOrBlank()) {
                        val body = FormBody.Builder()
                            .add("IF_ACTION", "Delete")
                            .add("_InstID", instId)
                            .add("_sessionTOKEN", activeToken())
                            .build()
                        val resp = execPost("/?_type=menuData&_tag=wlan_macfilter_lua.lua", body)
                        verifyMutationResponse(resp, "فك حظر الجهاز")
                    }
                }
                Result.success(Unit)
            } catch (e: RouterException) {
                Result.failure(e)
            } catch (e: Exception) {
                Result.failure(RouterException("تعذر تعديل حظر الجهاز: ${e.message}", cause = e))
            }
        }
    }

    override suspend fun setDeviceSpeedLimit(
        mac: String,
        downloadLimitMbps: Int?,
        uploadLimitMbps: Int?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        Result.failure(
            RouterException(
                "هذا الموديل من راوتر ZTE لا يوفر API موحد لتحديد السرعة لكل جهاز. يمكنك استخدام جودة الخدمة (QoS) من تبويب الحماية أو فتح صفحة الراوتر الرسمية.",
                isUnsupported = true
            )
        )
    }

    override suspend fun updateWifiBand(config: WifiBandConfig): Result<Unit> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    if (config.ssid.isBlank() || config.ssid.length > 32) {
                        return@withLock Result.failure(RouterException("اسم الشبكة يجب أن يكون بين 1 و 32 حرفاً"))
                    }
                    if (config.password.length < 8) {
                        return@withLock Result.failure(RouterException("باسوورد الواي فاي يجب ألا يقل عن 8 حروف"))
                    }
                    ensureView("wlanBasic")
                    val ssidBody = FormBody.Builder()
                        .add("IF_ACTION", "Apply")
                        .add("_InstID", config.id)
                        .add("Enable", if (config.enabled) "1" else "0")
                        .add("ESSID", config.ssid)
                        .add("ESSIDHideEnable", if (config.hidden) "1" else "0")
                        .add("BeaconType", config.securityMode)
                        .add("Channel", config.channel)
                        .add("_sessionTOKEN", activeToken())
                        .build()
                    val ssidResp = execPost("/?_type=menuData&_tag=wlan_wlanbasicadconf_lua.lua", ssidBody)
                    verifyMutationResponse(ssidResp, "تحديث إعدادات الواي فاي")

                    val pskBody = FormBody.Builder()
                        .add("IF_ACTION", "Apply")
                        .add("_InstID", "${config.id}.PSK1")
                        .add("KeyPassphrase", config.password)
                        .add("_sessionTOKEN", activeToken())
                        .build()
                    val pskResp = execPost("/?_type=menuData&_tag=wlan_wlanpsk_lua.lua", pskBody)
                    verifyMutationResponse(pskResp, "تغيير باسوورد الواي فاي")
                    Result.success(Unit)
                } catch (e: RouterException) {
                    Result.failure(e)
                } catch (e: Exception) {
                    Result.failure(RouterException("تعذر تحديث الواي فاي: ${e.message}", cause = e))
                }
            }
        }

    override suspend fun setDnsConfig(config: DnsConfig): Result<Unit> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    if (config.primaryDns.isNotBlank() && !NetworkUtils.isValidIpv4(config.primaryDns)) {
                        return@withLock Result.failure(RouterException("عنوان DNS الأساسي غير صالح"))
                    }
                    if (config.secondaryDns.isNotBlank() && !NetworkUtils.isValidIpv4(config.secondaryDns)) {
                        return@withLock Result.failure(RouterException("عنوان DNS الثانوي غير صالح"))
                    }
                    ensureView("lanMgrIpv4")
                    val primary = config.primaryDns.ifBlank { "0.0.0.0" }
                    val secondary = config.secondaryDns.ifBlank { "0.0.0.0" }
                    val body = FormBody.Builder()
                        .add("IF_ACTION", "Apply")
                        .add("DNSServer1", primary)
                        .add("DNSServer2", secondary)
                        .add("ISPDNS", if (config.primaryDns.isBlank()) "1" else "0")
                        .add("_sessionTOKEN", activeToken())
                        .build()
                    val resp = execPost("/?_type=menuData&_tag=dhcp4s_dhcps_lua.lua", body)
                    verifyMutationResponse(resp, "تحديث الـ DNS")
                    Result.success(Unit)
                } catch (e: RouterException) {
                    Result.failure(e)
                } catch (e: Exception) {
                    Result.failure(RouterException("تعذر تعديل إعدادات الـ DNS: ${e.message}", cause = e))
                }
            }
        }

    override suspend fun setBlockedDomains(domains: List<String>): Result<Unit> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    ensureView("urlFilter")
                    val existingXml = runCatching {
                        execGet("/?_type=menuData&_tag=firewall_urlfilter_lua.lua")
                    }.getOrDefault("")
                    val existing = ZteParsers.parseInstances(existingXml)

                    // Delete removed entries
                    existing.forEach { row ->
                        val url = row["URL"] ?: row["Url"] ?: row["Domain"] ?: return@forEach
                        val instId = row["_InstID"] ?: return@forEach
                        if (domains.none { it.equals(url, ignoreCase = true) }) {
                            val delBody = FormBody.Builder()
                                .add("IF_ACTION", "Delete")
                                .add("_InstID", instId)
                                .add("_sessionTOKEN", activeToken())
                                .build()
                            execPost("/?_type=menuData&_tag=firewall_urlfilter_lua.lua", delBody)
                        }
                    }

                    // Add new entries
                    val existingUrls = existing.mapNotNull { it["URL"] ?: it["Url"] ?: it["Domain"] }
                        .map { it.lowercase(Locale.US) }.toSet()
                    domains.forEach { raw ->
                        val clean = NetworkUtils.normalizeDomain(raw)
                        if (clean.isNotBlank() && clean !in existingUrls) {
                            val addBody = FormBody.Builder()
                                .add("IF_ACTION", "Apply")
                                .add("_InstID", "-1")
                                .add("Enable", "1")
                                .add("URL", clean)
                                .add("Action", "Drop")
                                .add("_sessionTOKEN", activeToken())
                                .build()
                            val resp = execPost("/?_type=menuData&_tag=firewall_urlfilter_lua.lua", addBody)
                            verifyMutationResponse(resp, "إضافة موقع للحظر ($clean)")
                        }
                    }
                    Result.success(Unit)
                } catch (e: RouterException) {
                    Result.failure(e)
                } catch (e: Exception) {
                    Result.failure(RouterException("تعذر تحديث قائمة حظر المواقع: ${e.message}", cause = e))
                }
            }
        }

    override suspend fun setQosConfig(config: QosConfig): Result<Unit> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    ensureView("qosBasic")
                    val body = FormBody.Builder()
                        .add("IF_ACTION", "Apply")
                        .add("Enable", if (config.enabled) "1" else "0")
                        .add("DownBandwidth", ((config.globalDownloadLimitMbps ?: 0) * 1000).toString())
                        .add("UpBandwidth", ((config.globalUploadLimitMbps ?: 0) * 1000).toString())
                        .add("_sessionTOKEN", activeToken())
                        .build()
                    val resp = execPost("/?_type=menuData&_tag=qos_basic_lua.lua", body)
                    verifyMutationResponse(resp, "تحديث إعدادات QoS")
                    Result.success(Unit)
                } catch (e: RouterException) {
                    Result.failure(e)
                } catch (e: Exception) {
                    Result.failure(RouterException("تعذر تحديث إعدادات السرعة (QoS): ${e.message}", cause = e))
                }
            }
        }

    override suspend fun reboot(): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            try {
                ensureView("rebootAndReset")
                val body = FormBody.Builder()
                    .add("IF_ACTION", "Restart")
                    .add("Btn_restart", "")
                    .add("_sessionTOKEN", activeToken())
                    .build()
                val resp = execPost("/?_type=menuData&_tag=devmgr_restartmgr_lua.lua", body)
                val err = ZteParsers.extractErrorStatus(resp)
                if (err != null && !ZteParsers.isSessionTimeout(resp)) {
                    throw RouterException("فشل إعادة تشغيل الراوتر: $err")
                }
                loggedIn = false
                Result.success(Unit)
            } catch (e: RouterException) {
                Result.failure(e)
            } catch (e: Exception) {
                Result.failure(RouterException("تعذر إرسال أمر إعادة التشغيل: ${e.message}", cause = e))
            }
        }
    }

    private fun loginLocked(creds: RouterCredentials) {
        val entryJson = execGet("/?_type=loginData&_tag=login_entry")
        val initialToken = ZteParsers.parseJsonSessToken(entryJson)
            ?: throw RouterException(
                "الراوتر لا يستجيب بصيغة ZTE الحديثة (Lua). جرّب اختيار 'ZTE كلاسيكي (.gch)' أو 'تلقائي'.",
                isUnsupported = true
            )
        sessionToken = initialToken

        val tokenXml = execGet("/?_type=loginData&_tag=login_token")
        val loginToken = ZteParsers.parseLoginToken(tokenXml)
            ?: throw RouterException("تعذر قراءة رمز تسجيل الدخول (login_token) من الراوتر.")

        val hashedPwd = NetworkUtils.sha256Hex(creds.password + loginToken)
        val loginBody = FormBody.Builder()
            .add("action", "login")
            .add("Username", creds.username.trim())
            .add("Password", hashedPwd)
            .add("_sessionTOKEN", sessionToken)
            .build()

        val loginResp = execPost("/?_type=loginData&_tag=login_entry", loginBody)
        val loginErr = ZteParsers.parseJsonLoginError(loginResp)
        if (loginErr != null) {
            throw RouterException(
                "بيانات الدخول غير صحيحة أو يوجد جلسة مفتوحة في المتصفح: $loginErr",
                isAuthError = true
            )
        }
        val newSessToken = ZteParsers.parseJsonSessToken(loginResp)
        if (newSessToken != null) {
            sessionToken = newSessToken
        }
        if (!ZteParsers.parseLoginNeedRefresh(loginResp) && newSessToken == null) {
            throw RouterException("فشل تسجيل الدخول للراوتر. تأكد من اسم المستخدم وكلمة المرور.", isAuthError = true)
        }

        // Prime session landing page and grab temporary CSRF token
        val homeHtml = runCatching { execGet("/") }.getOrDefault("")
        ZteParsers.parseSessionTmpToken(homeHtml)?.let { tmpSessionToken = it }
        loggedIn = true
    }

    private fun fetchSnapshotLocked(): RouterSnapshot {
        // Pre-navigate view pages before calling menuData (required by newer ZTE Lua firmwares)
        val devXml = fetchWithView(
            views = listOf("statusMgr", "devInfo"),
            dataTags = listOf("devmgr_statusmgr_lua.lua", "status_dev_info_lua.lua")
        )
        val wanXml = fetchWithView(
            views = listOf("ethWanStatus", "dslWanStatus", "wanStatus"),
            dataTags = listOf("wan_internet_lua.lua&TypeUplink=2&pageType=1", "wan_dsl_status_lua.lua")
        )
        val dslXml = runCatching {
            ensureView("dslStatus")
            execGet("/?_type=menuData&_tag=dsl_interface_status_lua.lua")
        }.getOrDefault("")

        val blockedMacsXml = runCatching {
            ensureView("netFilter")
            execGet("/?_type=menuData&_tag=wlan_macfilter_lua.lua")
        }.getOrDefault("")
        val blockedMacs = ZteParsers.parseBlockedMacs(blockedMacsXml)

        ensureView("localNetStatus")
        val lanXml = runCatching {
            execGet("/?_type=menuData&_tag=accessdev_landev_lua.lua")
        }.getOrDefault("")
        val wifiDevXml = runCatching {
            execGet("/?_type=menuData&_tag=accessdev_ssiddev_lua.lua")
        }.getOrDefault("")

        val lanDevices = ZteParsers.parseDevicesFromInstances(
            ZteParsers.parseInstances(lanXml),
            ConnectionType.LAN,
            blockedMacs
        )
        val wifiDevices = ZteParsers.parseDevicesFromInstances(
            ZteParsers.parseInstances(wifiDevXml),
            ConnectionType.WIFI_2G,
            blockedMacs
        )
        val allDevices = mergeDevices(lanDevices, wifiDevices, blockedMacs)

        val wifiConfXml = runCatching {
            ensureView("wlanBasic")
            execGet("/?_type=menuData&_tag=wlan_wlanbasicadconf_lua.lua")
        }.getOrDefault("")
        val wifiPskXml = runCatching {
            execGet("/?_type=menuData&_tag=wlan_wlanpsk_lua.lua")
        }.getOrDefault("")
        val wifiBands = ZteParsers.parseWifiBands(wifiConfXml, wifiPskXml)

        val dnsXml = runCatching {
            ensureView("lanMgrIpv4")
            execGet("/?_type=menuData&_tag=dhcp4s_dhcps_lua.lua")
        }.getOrDefault("")
        val dns = ZteParsers.parseDnsConfig(dnsXml)

        val urlFilterXml = runCatching {
            ensureView("urlFilter")
            execGet("/?_type=menuData&_tag=firewall_urlfilter_lua.lua")
        }.getOrDefault("")
        val blockedDomains = ZteParsers.parseBlockedDomains(urlFilterXml)

        val qosXml = runCatching {
            ensureView("qosBasic")
            execGet("/?_type=menuData&_tag=qos_basic_lua.lua")
        }.getOrDefault("")
        val qosParams = ZteParsers.parseFlatParams(qosXml)
        val qos = QosConfig(
            enabled = qosParams["Enable"] == "1",
            globalDownloadLimitMbps = qosParams["DownBandwidth"]?.toIntOrNull()?.takeIf { it > 0 }?.div(1000),
            globalUploadLimitMbps = qosParams["UpBandwidth"]?.toIntOrNull()?.takeIf { it > 0 }?.div(1000)
        )

        val info = ZteParsers.parseRouterInfo(devXml, wanXml, dslXml, FirmwareProfile.ZTE_LUA)
        return RouterSnapshot(
            info = info,
            capabilities = capabilities,
            devices = allDevices,
            wifiBands = wifiBands,
            dns = dns,
            blockedDomains = blockedDomains,
            qos = qos
        )
    }

    private fun mergeDevices(
        lan: List<ConnectedDevice>,
        wifi: List<ConnectedDevice>,
        blockedMacs: Set<String>
    ): List<ConnectedDevice> {
        val map = linkedMapOf<String, ConnectedDevice>()
        (wifi + lan).forEach { dev ->
            if (dev.mac !in map || (dev.isOnline && !map[dev.mac]!!.isOnline)) {
                map[dev.mac] = dev
            }
        }
        blockedMacs.forEach { mac ->
            if (mac !in map) {
                map[mac] = ConnectedDevice(
                    id = mac,
                    name = "جهاز محظور",
                    mac = mac,
                    ip = "—",
                    connectionType = ConnectionType.UNKNOWN,
                    isOnline = false,
                    isBlocked = true,
                    lastSeenLabel = "محظور"
                )
            }
        }
        return map.values.sortedWith(compareByDescending<ConnectedDevice> { it.isOnline }.thenByDescending { it.isBlocked })
    }

    private fun fetchWithView(views: List<String>, dataTags: List<String>): String {
        for (view in views) {
            runCatching { ensureView(view) }
            for (tag in dataTags) {
                val resp = runCatching { execGet("/?_type=menuData&_tag=$tag") }.getOrNull() ?: continue
                if (resp.isNotBlank() && !ZteParsers.isSessionTimeout(resp)) {
                    return resp
                }
            }
        }
        return ""
    }

    private fun ensureView(viewTag: String) {
        val html = execGet("/?_type=menuView&_tag=$viewTag&Menu3Location=0")
        ZteParsers.parseSessionTmpToken(html)?.let { tmpSessionToken = it }
    }

    private fun activeToken(): String = tmpSessionToken.ifBlank { sessionToken }

    private fun verifyMutationResponse(resp: String, actionName: String) {
        if (ZteParsers.isSessionTimeout(resp)) {
            throw RouterException("انتهت جلسة الراوتر (SessionTimeout). أعد تسجيل الدخول أو اقفل صفحة الراوتر من المتصفح.", isAuthError = true)
        }
        val err = ZteParsers.extractErrorStatus(resp)
        if (err != null) {
            throw RouterException("فشل تنفيذ ($actionName): $err")
        }
    }

    private fun execGet(path: String): String {
        val req = Request.Builder()
            .url(baseUrl + path)
            .header("X-Requested-With", "XMLHttpRequest")
            .header("Referer", "$baseUrl/")
            .get()
            .build()
        http.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            logDiag("GET", path, resp.code, summarizeBody(body))
            if (!resp.isSuccessful) {
                throw RouterException("HTTP ${resp.code} من الراوتر عند طلب $path")
            }
            return body
        }
    }

    private fun execPost(path: String, formBody: FormBody): String {
        val req = Request.Builder()
            .url(baseUrl + path)
            .header("X-Requested-With", "XMLHttpRequest")
            .header("Referer", "$baseUrl/")
            .post(formBody)
            .build()
        http.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            logDiag("POST", path, resp.code, summarizeBody(body))
            if (!resp.isSuccessful) {
                throw RouterException("HTTP ${resp.code} من الراوتر عند حفظ الإعدادات")
            }
            return body
        }
    }

    private fun summarizeBody(body: String): String = when {
        body.isBlank() -> "رد فارغ"
        ZteParsers.isSessionTimeout(body) -> "SessionTimeout"
        body.contains("<IF_ERRORSTR>") -> "XML: ${ZteParsers.extractErrorStatus(body) ?: "OK"}"
        body.contains("sess_token") -> "JSON (login_entry)"
        body.contains("<ajax_response_xml_root>") -> "XML token"
        body.contains("<Instance>") -> "XML (${ZteParsers.parseInstances(body).size} عناصر)"
        body.contains("_sessionTmpToken") -> "HTML view + CSRF token"
        else -> "${body.length} bytes"
    }
}
