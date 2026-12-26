package com.zterouter.manager.data.model

enum class FirmwareProfile(val labelAr: String, val descriptionAr: String) {
    AUTO("تلقائي (موصى به)", "يكتشف نوع سوفتوير ZTE تلقائياً"),
    ZTE_LUA("ZTE حديث (Lua)", "H188A / H168N V3.5 / H288A / H168A / F6600P"),
    ZTE_GCH("ZTE كلاسيكي (.gch)", "H108N / H168N V3.1 والموديلات الأقدم"),
    DEMO("وضع تجريبي (Demo)", "بيانات محاكاة كاملة لتجربة كل المزايا بدون راوتر")
}

enum class ConnectionType(val labelAr: String) {
    WIFI_2G("واي فاي 2.4G"),
    WIFI_5G("واي فاي 5G"),
    LAN("كابل LAN"),
    UNKNOWN("غير محدد")
}

enum class DeviceKind {
    PHONE,
    LAPTOP,
    TV,
    TABLET,
    CONSOLE,
    IOT,
    UNKNOWN
}

data class RouterCapabilities(
    val supportsWifiConfig: Boolean = true,
    val supportsHideSsid: Boolean = true,
    val supportsMacBlocking: Boolean = true,
    val supportsDnsConfig: Boolean = true,
    val supportsUrlFilter: Boolean = true,
    val supportsPerDeviceSpeedLimit: Boolean = false,
    val supportsPerDeviceDataQuota: Boolean = false,
    val supportsReboot: Boolean = true,
    val supportsQos: Boolean = false,
    val supportsGuestWifi: Boolean = false,
    val noteAr: String = ""
)

data class RouterCredentials(
    val host: String = "192.168.1.1",
    val username: String = "admin",
    val password: String = "",
    val profile: FirmwareProfile = FirmwareProfile.AUTO
)

data class RouterInfo(
    val modelName: String = "ZTE Router",
    val firmwareVersion: String = "غير معروف",
    val serialNumber: String = "",
    val wanIp: String = "—",
    val wanStatus: String = "غير معروف",
    val uptimeText: String = "—",
    val downloadSpeedMbps: Double = 0.0,
    val uploadSpeedMbps: Double = 0.0,
    val cpuUsagePercent: Int = 0,
    val memoryUsagePercent: Int = 0,
    val snrDownDb: Double? = null,
    val snrUpDb: Double? = null,
    val detectedProfile: FirmwareProfile = FirmwareProfile.AUTO,
    val isDemo: Boolean = false
)

data class ConnectedDevice(
    val id: String,
    val name: String,
    val mac: String,
    val ip: String,
    val connectionType: ConnectionType,
    val isOnline: Boolean,
    val isBlocked: Boolean = false,
    val downloadLimitMbps: Int? = null, // null = unlimited
    val uploadLimitMbps: Int? = null,   // null = unlimited
    val localQuotaAlertGb: Double? = null, // local reminder/target only on stock ZTE
    val estimatedUsedGb: Double = 0.0,
    val currentRateMbps: Double = 0.0,
    val lastSeenLabel: String = "الآن",
    val kind: DeviceKind = DeviceKind.UNKNOWN,
    val customAlias: String? = null
) {
    val displayName: String
        get() = customAlias?.takeIf { it.isNotBlank() } ?: name.ifBlank { mac }
}

data class WifiBandConfig(
    val id: String, // e.g. "wlan_2g", "wlan_5g", "guest"
    val bandLabel: String, // "2.4 GHz", "5 GHz", "شبكة ضيوف"
    val enabled: Boolean,
    val ssid: String,
    val password: String,
    val hidden: Boolean,
    val securityMode: String = "WPA2-PSK",
    val channel: String = "Auto",
    val isGuest: Boolean = false
)

enum class DnsPreset(
    val id: String,
    val titleAr: String,
    val subtitleAr: String,
    val primary: String,
    val secondary: String,
    val blocksAdultContent: Boolean,
    val blocksAds: Boolean = false
) {
    CLOUDFLARE_FAMILY(
        id = "cf_family",
        titleAr = "Cloudflare Family",
        subtitleAr = "حجب المواقع الإباحية + البرمجيات الخبيثة (موصى به)",
        primary = "1.1.1.3",
        secondary = "1.0.0.3",
        blocksAdultContent = true
    ),
    OPENDNS_FAMILY(
        id = "opendns_family",
        titleAr = "OpenDNS FamilyShield",
        subtitleAr = "حماية عائلية وحجب المحتوى الإباحي",
        primary = "208.67.222.123",
        secondary = "208.67.220.123",
        blocksAdultContent = true
    ),
    ADGUARD_FAMILY(
        id = "adguard_family",
        titleAr = "AdGuard Family",
        subtitleAr = "حجب المواقع الإباحية + الإعلانات المزعجة",
        primary = "94.140.14.15",
        secondary = "94.140.15.16",
        blocksAdultContent = true,
        blocksAds = true
    ),
    CLOUDFLARE_FAST(
        id = "cf_fast",
        titleAr = "Cloudflare سريع",
        subtitleAr = "تصفح أسرع واستجابة أفضل للألعاب بدون حجب",
        primary = "1.1.1.1",
        secondary = "1.0.0.1",
        blocksAdultContent = false
    ),
    ISP_DEFAULT(
        id = "isp_default",
        titleAr = "تلقائي من الشركة (ISP)",
        subtitleAr = "استخدام DNS الافتراضي من شركة الإنترنت",
        primary = "",
        secondary = "",
        blocksAdultContent = false
    );

    companion object {
        fun match(primary: String, secondary: String): DnsPreset? {
            val p = primary.trim()
            val s = secondary.trim()
            if (p.isEmpty() && s.isEmpty()) return ISP_DEFAULT
            return entries.firstOrNull { it.primary == p && (it.secondary == s || s.isEmpty()) }
        }
    }
}

data class DnsConfig(
    val primaryDns: String = "",
    val secondaryDns: String = "",
    val useCustom: Boolean = false
) {
    val activePreset: DnsPreset?
        get() = DnsPreset.match(primaryDns, secondaryDns)

    val isAdultProtectionEnabled: Boolean
        get() = activePreset?.blocksAdultContent == true
}

data class QosConfig(
    val enabled: Boolean = false,
    val globalDownloadLimitMbps: Int? = null,
    val globalUploadLimitMbps: Int? = null,
    val gamingPriority: Boolean = false
)

data class DiagnosticEntry(
    val timestamp: String,
    val method: String,
    val path: String,
    val statusCode: Int?,
    val summary: String
)

data class RouterSnapshot(
    val info: RouterInfo,
    val capabilities: RouterCapabilities,
    val devices: List<ConnectedDevice>,
    val wifiBands: List<WifiBandConfig>,
    val dns: DnsConfig,
    val blockedDomains: List<String>,
    val qos: QosConfig
)

class RouterException(
    message: String,
    val isAuthError: Boolean = false,
    val isUnsupported: Boolean = false,
    cause: Throwable? = null
) : Exception(message, cause)
