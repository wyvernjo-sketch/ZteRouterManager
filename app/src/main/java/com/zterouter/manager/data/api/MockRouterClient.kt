package com.zterouter.manager.data.api

import com.zterouter.manager.data.model.ConnectedDevice
import com.zterouter.manager.data.model.ConnectionType
import com.zterouter.manager.data.model.DeviceKind
import com.zterouter.manager.data.model.DiagnosticEntry
import com.zterouter.manager.data.model.DnsConfig
import com.zterouter.manager.data.model.DnsPreset
import com.zterouter.manager.data.model.FirmwareProfile
import com.zterouter.manager.data.model.QosConfig
import com.zterouter.manager.data.model.RouterCapabilities
import com.zterouter.manager.data.model.RouterCredentials
import com.zterouter.manager.data.model.RouterInfo
import com.zterouter.manager.data.model.RouterSnapshot
import com.zterouter.manager.data.model.WifiBandConfig
import com.zterouter.manager.util.NetworkUtils
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

/**
 * Interactive offline Demo Mode simulating a realistic Egyptian home ZTE ZXHN H188A (WE) router.
 */
class MockRouterClient(
    private val simulateLatencyMs: Long = 280L
) : RouterClient {

    override val isDemo: Boolean = true

    override val capabilities: RouterCapabilities = RouterCapabilities(
        supportsWifiConfig = true,
        supportsHideSsid = true,
        supportsMacBlocking = true,
        supportsDnsConfig = true,
        supportsUrlFilter = true,
        supportsPerDeviceSpeedLimit = true,
        supportsPerDeviceDataQuota = false, // Always honest!
        supportsReboot = true,
        supportsQos = true,
        supportsGuestWifi = true,
        noteAr = "الوضع التجريبي شغال ببيانات محاكاة لراوتر WE ZTE ZXHN H188A. كل التعديلات هنا آمنة وبتظهر فوراً بدون ما تأثر على راوترك الحقيقي."
    )

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
    private val diagnostics = mutableListOf<DiagnosticEntry>()

    private var info = RouterInfo(
        modelName = "ZTE ZXHN H188A (WE)",
        firmwareVersion = "V1.0.0P3N12_EG",
        serialNumber = "ZTEGCE4A91B2",
        wanIp = "197.54.112.84",
        wanStatus = "Connected",
        uptimeText = "4ي 11س 28د",
        downloadSpeedMbps = 32.4,
        uploadSpeedMbps = 4.2,
        cpuUsagePercent = 24,
        memoryUsagePercent = 58,
        snrDownDb = 11.4,
        snrUpDb = 13.8,
        detectedProfile = FirmwareProfile.DEMO,
        isDemo = true
    )

    private val devices = mutableListOf(
        ConnectedDevice(
            id = "A4:83:E7:21:44:10",
            name = "iPhone 15 (أحمد)",
            mac = "A4:83:E7:21:44:10",
            ip = "192.168.1.2",
            connectionType = ConnectionType.WIFI_5G,
            isOnline = true,
            estimatedUsedGb = 18.6,
            currentRateMbps = 8.4,
            kind = DeviceKind.PHONE
        ),
        ConnectedDevice(
            id = "3C:5A:B4:88:12:0F",
            name = "Samsung Smart TV",
            mac = "3C:5A:B4:88:12:0F",
            ip = "192.168.1.5",
            connectionType = ConnectionType.LAN,
            isOnline = true,
            downloadLimitMbps = 15,
            estimatedUsedGb = 42.1,
            currentRateMbps = 11.2,
            kind = DeviceKind.TV
        ),
        ConnectedDevice(
            id = "80:FA:5B:9D:10:C2",
            name = "Dell Latitude (الشغل)",
            mac = "80:FA:5B:9D:10:C2",
            ip = "192.168.1.8",
            connectionType = ConnectionType.WIFI_5G,
            isOnline = true,
            estimatedUsedGb = 14.3,
            currentRateMbps = 3.1,
            kind = DeviceKind.LAPTOP
        ),
        ConnectedDevice(
            id = "B8:27:EB:61:A2:33",
            name = "Redmi Note 12",
            mac = "B8:27:EB:61:A2:33",
            ip = "192.168.1.11",
            connectionType = ConnectionType.WIFI_2G,
            isOnline = true,
            downloadLimitMbps = 5,
            uploadLimitMbps = 1,
            localQuotaAlertGb = 15.0,
            estimatedUsedGb = 12.8,
            currentRateMbps = 2.6,
            kind = DeviceKind.PHONE
        ),
        ConnectedDevice(
            id = "70:88:6B:45:77:9E",
            name = "PlayStation 5",
            mac = "70:88:6B:45:77:9E",
            ip = "192.168.1.14",
            connectionType = ConnectionType.LAN,
            isOnline = true,
            estimatedUsedGb = 29.5,
            currentRateMbps = 5.4,
            kind = DeviceKind.CONSOLE
        ),
        ConnectedDevice(
            id = "F4:F5:D8:12:9C:04",
            name = "iPad Kids",
            mac = "F4:F5:D8:12:9C:04",
            ip = "192.168.1.19",
            connectionType = ConnectionType.WIFI_2G,
            isOnline = false,
            isBlocked = true,
            estimatedUsedGb = 6.2,
            currentRateMbps = 0.0,
            lastSeenLabel = "محظور منذ ساعتين",
            kind = DeviceKind.TABLET
        )
    )

    private val wifiBands = mutableListOf(
        WifiBandConfig(
            id = "DEV.WIFI.AP1",
            bandLabel = "2.4 GHz",
            enabled = true,
            ssid = "WE_Home_2.4G",
            password = "Home@2026#Safe",
            hidden = false,
            securityMode = "WPA2-PSK",
            channel = "6"
        ),
        WifiBandConfig(
            id = "DEV.WIFI.AP5",
            bandLabel = "5 GHz",
            enabled = true,
            ssid = "WE_Home_5G",
            password = "Home@2026#Fast",
            hidden = false,
            securityMode = "WPA2-PSK",
            channel = "36"
        ),
        WifiBandConfig(
            id = "DEV.WIFI.AP2",
            bandLabel = "شبكة الضيوف",
            enabled = false,
            ssid = "WE_Guests",
            password = "Guest@1234",
            hidden = false,
            securityMode = "WPA2-PSK",
            channel = "Auto",
            isGuest = true
        )
    )

    private var dnsConfig = DnsConfig(
        primaryDns = DnsPreset.CLOUDFLARE_FAMILY.primary,
        secondaryDns = DnsPreset.CLOUDFLARE_FAMILY.secondary,
        useCustom = true
    )

    private val blockedDomains = mutableListOf("example-adult-site.com", "betting-spam.net")

    private var qosConfig = QosConfig(
        enabled = true,
        globalDownloadLimitMbps = 30,
        globalUploadLimitMbps = 4,
        gamingPriority = true
    )

    private fun log(method: String, path: String, summary: String) {
        if (diagnostics.size > 40) diagnostics.removeAt(0)
        diagnostics.add(DiagnosticEntry(timeFormat.format(Date()), method, path, 200, "[DEMO] $summary"))
    }

    private fun snapshot(): RouterSnapshot = RouterSnapshot(
        info = info,
        capabilities = capabilities,
        devices = devices.toList(),
        wifiBands = wifiBands.toList(),
        dns = dnsConfig,
        blockedDomains = blockedDomains.toList(),
        qos = qosConfig
    )

    override suspend fun connect(credentials: RouterCredentials): Result<RouterSnapshot> {
        if (simulateLatencyMs > 0) delay(simulateLatencyMs)
        log("POST", "/?_type=loginData&_tag=login_entry", "تم الاتصال بالوضع التجريبي بنجاح")
        return Result.success(snapshot())
    }

    override suspend fun refresh(): Result<RouterSnapshot> {
        if (simulateLatencyMs > 0) delay(simulateLatencyMs / 2)
        info = info.copy(
            cpuUsagePercent = (18..42).random(),
            memoryUsagePercent = (54..66).random(),
            downloadSpeedMbps = (29.5 + Random.nextDouble(0.0, 5.5)).let { "%.1f".format(Locale.US, it).toDouble() }
        )
        log("GET", "/?_type=menuData&_tag=accessdev_ssiddev_lua.lua", "تحديث حالة الأجهزة (${devices.count { it.isOnline }} متصل)")
        return Result.success(snapshot())
    }

    override suspend fun logout() {
        log("POST", "/?_type=loginData&_tag=logout_entry", "تم تسجيل الخروج من الوضع التجريبي")
    }

    override suspend fun setDeviceBlocked(mac: String, blocked: Boolean, deviceName: String): Result<Unit> {
        if (simulateLatencyMs > 0) delay(simulateLatencyMs / 2)
        val norm = NetworkUtils.normalizeMac(mac)
        val idx = devices.indexOfFirst { it.mac == norm }
        if (idx >= 0) {
            devices[idx] = devices[idx].copy(
                isBlocked = blocked,
                isOnline = if (blocked) false else true,
                currentRateMbps = if (blocked) 0.0 else devices[idx].currentRateMbps.coerceAtLeast(1.2),
                lastSeenLabel = if (blocked) "محظور الآن" else "متصل الآن"
            )
        } else if (blocked) {
            devices.add(
                ConnectedDevice(
                    id = norm,
                    name = deviceName.ifBlank { "جهاز مضاف يدوياً" },
                    mac = norm,
                    ip = "—",
                    connectionType = ConnectionType.UNKNOWN,
                    isOnline = false,
                    isBlocked = true,
                    lastSeenLabel = "محظور الآن"
                )
            )
        }
        log("POST", "/?_type=menuData&_tag=wlan_macfilter_lua.lua", if (blocked) "حظر $norm" else "فك حظر $norm")
        return Result.success(Unit)
    }

    override suspend fun setDeviceSpeedLimit(
        mac: String,
        downloadLimitMbps: Int?,
        uploadLimitMbps: Int?
    ): Result<Unit> {
        if (simulateLatencyMs > 0) delay(simulateLatencyMs / 2)
        val norm = NetworkUtils.normalizeMac(mac)
        val idx = devices.indexOfFirst { it.mac == norm }
        if (idx >= 0) {
            devices[idx] = devices[idx].copy(
                downloadLimitMbps = downloadLimitMbps,
                uploadLimitMbps = uploadLimitMbps
            )
        }
        log("POST", "/?_type=menuData&_tag=qos_basic_lua.lua", "تحديد سرعة $norm -> D:${downloadLimitMbps ?: "مفتوح"} / U:${uploadLimitMbps ?: "مفتوح"}")
        return Result.success(Unit)
    }

    override suspend fun updateWifiBand(config: WifiBandConfig): Result<Unit> {
        if (simulateLatencyMs > 0) delay(simulateLatencyMs)
        val idx = wifiBands.indexOfFirst { it.id == config.id }
        if (idx >= 0) wifiBands[idx] = config
        log("POST", "/?_type=menuData&_tag=wlan_wlanbasicadconf_lua.lua", "تحديث ${config.bandLabel} (إخفاء=${config.hidden})")
        return Result.success(Unit)
    }

    override suspend fun setDnsConfig(config: DnsConfig): Result<Unit> {
        if (simulateLatencyMs > 0) delay(simulateLatencyMs / 2)
        dnsConfig = config
        log("POST", "/?_type=menuData&_tag=dhcp4s_dhcps_lua.lua", "تغيير DNS إلى ${config.primaryDns.ifBlank { "ISP" }}")
        return Result.success(Unit)
    }

    override suspend fun setBlockedDomains(domains: List<String>): Result<Unit> {
        if (simulateLatencyMs > 0) delay(simulateLatencyMs / 2)
        blockedDomains.clear()
        blockedDomains.addAll(domains.map { NetworkUtils.normalizeDomain(it) }.filter { it.isNotBlank() }.distinct())
        log("POST", "/?_type=menuData&_tag=firewall_urlfilter_lua.lua", "تحديث حظر المواقع (${blockedDomains.size})")
        return Result.success(Unit)
    }

    override suspend fun setQosConfig(config: QosConfig): Result<Unit> {
        if (simulateLatencyMs > 0) delay(simulateLatencyMs / 2)
        qosConfig = config
        log("POST", "/?_type=menuData&_tag=qos_basic_lua.lua", "تحديث QoS (مفعل=${config.enabled})")
        return Result.success(Unit)
    }

    override suspend fun reboot(): Result<Unit> {
        if (simulateLatencyMs > 0) delay(simulateLatencyMs)
        info = info.copy(uptimeText = "0ي 0س 1د")
        log("POST", "/?_type=menuData&_tag=devmgr_restartmgr_lua.lua", "محاكاة إعادة تشغيل الراوتر")
        return Result.success(Unit)
    }

    override fun getDiagnostics(): List<DiagnosticEntry> = diagnostics.toList()
    override fun getBaseUrl(): String = "http://192.168.1.1"
}
