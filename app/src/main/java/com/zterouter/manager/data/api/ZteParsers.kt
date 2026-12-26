package com.zterouter.manager.data.api

import com.zterouter.manager.data.model.ConnectedDevice
import com.zterouter.manager.data.model.ConnectionType
import com.zterouter.manager.data.model.DnsConfig
import com.zterouter.manager.data.model.FirmwareProfile
import com.zterouter.manager.data.model.RouterInfo
import com.zterouter.manager.data.model.WifiBandConfig
import com.zterouter.manager.util.NetworkUtils
import java.util.Locale

/**
 * Pure parsers for ZTE ZXHN Lua XML responses and legacy .gch HTML/JS snippets.
 * Kept stateless and Android-free for fast unit testing.
 */
object ZteParsers {

    private val INSTANCE_REGEX = Regex("<Instance>(.*?)</Instance>", RegexOption.DOT_MATCHES_ALL)
    private val PARA_PAIR_REGEX = Regex(
        "<ParaName>(.*?)</ParaName>\\s*<ParaValue>(.*?)</ParaValue>",
        RegexOption.DOT_MATCHES_ALL
    )
    private val JSON_SESS_TOKEN_REGEX = Regex("\"sess_token\"\\s*:\\s*\"([^\"]+)\"")
    private val JSON_LOGIN_ERR_REGEX = Regex("\"loginErrMsg\"\\s*:\\s*\"([^\"]*)\"")
    private val JSON_NEED_REFRESH_REGEX = Regex("\"login_need_refresh\"\\s*:\\s*(true|1)")
    private val LOGIN_TOKEN_XML_REGEX = Regex("<ajax_response_xml_root>\\s*([^<]+?)\\s*</ajax_response_xml_root>")
    private val TMP_SESSION_TOKEN_REGEX = Regex("""_sessionTmpToken\s*=\s*"([^"]+)"""")
    private val IF_ERROR_STR_REGEX = Regex("<IF_ERRORSTR>([^<]*)</IF_ERRORSTR>")
    private val IF_ERROR_ID_REGEX = Regex("<IF_ERRORID>([^<]*)</IF_ERRORID>")
    private val LEGACY_TOKEN_REGEX = Regex("""Frm_Logintoken["']?\s*,\s*["']?(\d+)["']?|createHiddenInput\(["']Frm_Logintoken["']\s*,\s*["']?(\d+)""")
    private val LEGACY_TRANSFER_VAL_REGEX = Regex("""Transfer_meaning\(\s*['"]([^'"]+)['"]\s*,\s*['"]([^'"]*)['"]\s*\)""")

    fun parseJsonSessToken(body: String): String? =
        JSON_SESS_TOKEN_REGEX.find(body)?.groupValues?.get(1)

    fun parseJsonLoginError(body: String): String? =
        JSON_LOGIN_ERR_REGEX.find(body)?.groupValues?.get(1)?.takeIf { it.isNotBlank() }

    fun parseLoginNeedRefresh(body: String): Boolean =
        JSON_NEED_REFRESH_REGEX.containsMatchIn(body)

    fun parseLoginToken(body: String): String? =
        LOGIN_TOKEN_XML_REGEX.find(body)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() }

    /**
     * ZTE Lua pages embed CSRF tokens as hex-escaped JS strings like:
     * var _sessionTmpToken = "\x31\x32\x33\x41";
     */
    fun parseSessionTmpToken(html: String): String? {
        val raw = TMP_SESSION_TOKEN_REGEX.find(html)?.groupValues?.get(1) ?: return null
        return decodeHexEscapes(raw).takeIf { it.isNotBlank() }
    }

    fun decodeHexEscapes(raw: String): String {
        val hexRegex = Regex("""\\x([0-9A-Fa-f]{2})""")
        return hexRegex.replace(raw) { match ->
            match.groupValues[1].toInt(16).toChar().toString()
        }
    }

    fun extractErrorStatus(xml: String): String? {
        val errStr = IF_ERROR_STR_REGEX.find(xml)?.groupValues?.get(1)?.trim().orEmpty()
        val errId = IF_ERROR_ID_REGEX.find(xml)?.groupValues?.get(1)?.trim().orEmpty()
        if (errStr.isEmpty() && (errId.isEmpty() || errId == "0")) return null
        val okTokens = setOf("SUCC", "SUCCESS", "OK", "0", "")
        return if (errStr.uppercase(Locale.US) in okTokens) null else errStr.ifBlank { "Error $errId" }
    }

    fun isSessionTimeout(body: String): Boolean {
        return body.contains("SessionTimeout", ignoreCase = true) ||
            body.contains("ajax_session_timeout", ignoreCase = true)
    }

    /**
     * Parses ZTE Lua `<Instance><ParaName>..</ParaName><ParaValue>..</ParaValue></Instance>` blocks.
     */
    fun parseInstances(xml: String): List<Map<String, String>> {
        return INSTANCE_REGEX.findAll(xml).map { instanceMatch ->
            val map = linkedMapOf<String, String>()
            PARA_PAIR_REGEX.findAll(instanceMatch.groupValues[1]).forEach { pair ->
                val key = pair.groupValues[1].trim()
                val value = unescapeXml(pair.groupValues[2].trim())
                map[key] = value
            }
            map
        }.filter { it.isNotEmpty() }.toList()
    }

    fun parseFlatParams(xml: String): Map<String, String> {
        val map = linkedMapOf<String, String>()
        PARA_PAIR_REGEX.findAll(xml).forEach { pair ->
            map[pair.groupValues[1].trim()] = unescapeXml(pair.groupValues[2].trim())
        }
        return map
    }

    fun parseDevicesFromInstances(
        instances: List<Map<String, String>>,
        defaultConnection: ConnectionType,
        blockedMacs: Set<String>
    ): List<ConnectedDevice> {
        val normalizedBlocked = blockedMacs.map { NetworkUtils.normalizeMac(it) }.toSet()
        return instances.mapNotNull { row ->
            val macRaw = row["MACAddress"] ?: row["MacAddr"] ?: row["MAC"] ?: return@mapNotNull null
            if (macRaw.isBlank()) return@mapNotNull null
            val mac = NetworkUtils.normalizeMac(macRaw)
            if (!NetworkUtils.isValidMac(mac)) return@mapNotNull null

            val ip = row["IPAddress"] ?: row["IpAddr"] ?: row["IP"] ?: "—"
            val name = row["HostName"] ?: row["DeviceName"] ?: row["AliasName"] ?: mac
            val activeRaw = row["Active"] ?: row["Online"] ?: row["Status"] ?: "1"
            val isOnline = activeRaw == "1" || activeRaw.equals("true", true) || activeRaw.equals("Up", true)
            val alias = row["AliasName"] ?: row["InterfaceName"] ?: ""
            val connType = when {
                alias.contains("5G", true) || row["Band"]?.contains("5", true) == true || row["SSID"]?.contains("5", true) == true -> ConnectionType.WIFI_5G
                alias.contains("2.4", true) || alias.contains("SSID", true) || row["WLAN"] == "1" -> ConnectionType.WIFI_2G
                alias.contains("LAN", true) || alias.contains("ETH", true) -> ConnectionType.LAN
                else -> defaultConnection
            }

            ConnectedDevice(
                id = mac,
                name = name.ifBlank { "جهاز غير معروف" },
                mac = mac,
                ip = ip.ifBlank { "—" },
                connectionType = connType,
                isOnline = isOnline,
                isBlocked = mac in normalizedBlocked,
                lastSeenLabel = if (isOnline) "متصل الآن" else "غير متصل",
                kind = NetworkUtils.inferDeviceKind(name, mac)
            )
        }
    }

    fun parseBlockedMacs(xml: String): Set<String> {
        return parseInstances(xml).mapNotNull { row ->
            val mac = row["MACAddress"] ?: row["SrcMacAddr"] ?: row["MacAddr"] ?: return@mapNotNull null
            if (mac.isBlank() || mac == "00:00:00:00:00:00") null else NetworkUtils.normalizeMac(mac)
        }.toSet()
    }

    fun parseWifiBands(configXml: String, pskXml: String = ""): List<WifiBandConfig> {
        val ssidInstances = parseInstances(configXml)
        val pskInstances = if (pskXml.isNotBlank()) parseInstances(pskXml) else emptyList()

        return ssidInstances.mapIndexedNotNull { idx, row ->
            val ssid = row["ESSID"] ?: row["SSID"] ?: row["WLANName"] ?: return@mapIndexedNotNull null
            val viewId = row["_InstID"] ?: "DEV.WIFI.AP${idx + 1}"
            val pskRow = pskInstances.firstOrNull {
                val pskId = it["_InstID"].orEmpty()
                pskId.isNotEmpty() && viewId.isNotEmpty() && pskId.startsWith(viewId)
            } ?: pskInstances.getOrNull(idx)

            val enabledRaw = row["Enable"] ?: row["WLANEnabled"] ?: "1"
            val hiddenRaw = row["ESSIDHideEnable"] ?: row["HideSSID"] ?: row["SSIDAdvertisementEnabled"]?.let { if (it == "0") "1" else "0" } ?: "0"
            val password = pskRow?.get("KeyPassphrase")
                ?: pskRow?.get("PreSharedKey")
                ?: row["KeyPassphrase"]
                ?: row["WPAPSK"]
                ?: ""
            val is5g = viewId.contains("5", true) || ssid.contains("5G", true) || idx >= 4
            val isGuest = row["Alias"]?.contains("guest", true) == true || ssid.contains("guest", true)
            val label = when {
                isGuest -> "شبكة الضيوف"
                is5g -> "5 GHz"
                else -> "2.4 GHz"
            }

            WifiBandConfig(
                id = viewId,
                bandLabel = label,
                enabled = enabledRaw == "1" || enabledRaw.equals("true", true),
                ssid = ssid,
                password = password,
                hidden = hiddenRaw == "1" || hiddenRaw.equals("true", true),
                securityMode = row["BeaconType"] ?: row["EncryptionType"] ?: "WPA2-PSK",
                channel = row["Channel"] ?: "Auto",
                isGuest = isGuest
            )
        }
    }

    fun parseDnsConfig(xml: String): DnsConfig {
        val params = parseFlatParams(xml)
        val p = params["DNSServer1"] ?: params["DnsServer1"] ?: params["PrimaryDNS"] ?: ""
        val s = params["DNSServer2"] ?: params["DnsServer2"] ?: params["SecondaryDNS"] ?: ""
        return DnsConfig(
            primaryDns = p.takeUnless { it == "0.0.0.0" }.orEmpty(),
            secondaryDns = s.takeUnless { it == "0.0.0.0" }.orEmpty(),
            useCustom = p.isNotBlank() && p != "0.0.0.0"
        )
    }

    fun parseBlockedDomains(xml: String): List<String> {
        return parseInstances(xml).mapNotNull { row ->
            (row["URL"] ?: row["Url"] ?: row["Domain"] ?: row["Host"])?.trim()?.takeIf { it.isNotBlank() }
        }.distinct()
    }

    fun parseRouterInfo(
        devInfoXml: String,
        wanXml: String,
        dslXml: String = "",
        profile: FirmwareProfile = FirmwareProfile.ZTE_LUA
    ): RouterInfo {
        val dev = parseFlatParams(devInfoXml)
        val wanInstances = parseInstances(wanXml)
        val wan = wanInstances.firstOrNull {
            it["ConnStatus"].equals("Connected", true) || it["Status"].equals("Connected", true)
        } ?: wanInstances.firstOrNull() ?: parseFlatParams(wanXml)
        val dsl = parseFlatParams(dslXml)

        val uptimeSec = dev["UpTime"]?.toLongOrNull() ?: wan["UpTime"]?.toLongOrNull() ?: 0L
        val downKbps = dsl["DownstreamCurrRate"]?.toDoubleOrNull()
            ?: dsl["DownRate"]?.toDoubleOrNull()
            ?: 0.0
        val upKbps = dsl["UpstreamCurrRate"]?.toDoubleOrNull()
            ?: dsl["UpRate"]?.toDoubleOrNull()
            ?: 0.0

        return RouterInfo(
            modelName = dev["ModelName"] ?: dev["ProductClass"] ?: "ZTE Router",
            firmwareVersion = dev["SoftwareVer"] ?: dev["FirmwareVersion"] ?: "غير معروف",
            serialNumber = dev["SerialNumber"] ?: "",
            wanIp = wan["IPAddress"] ?: wan["ExternalIPAddress"] ?: "—",
            wanStatus = wan["ConnStatus"] ?: wan["Status"] ?: "غير معروف",
            uptimeText = NetworkUtils.formatUptimeAr(uptimeSec),
            downloadSpeedMbps = if (downKbps > 0) downKbps / 1000.0 else 0.0,
            uploadSpeedMbps = if (upKbps > 0) upKbps / 1000.0 else 0.0,
            cpuUsagePercent = dev["CpuUsage1"]?.toIntOrNull() ?: dev["CpuUsage"]?.toIntOrNull() ?: 0,
            memoryUsagePercent = dev["MemUsage"]?.toIntOrNull() ?: 0,
            snrDownDb = dsl["DownstreamNoiseMargin"]?.toDoubleOrNull()?.let { it / 10.0 },
            snrUpDb = dsl["UpstreamNoiseMargin"]?.toDoubleOrNull()?.let { it / 10.0 },
            detectedProfile = profile,
            isDemo = false
        )
    }

    fun parseLegacyLoginToken(html: String): String? {
        val m = LEGACY_TOKEN_REGEX.find(html) ?: return null
        return m.groupValues[1].ifBlank { m.groupValues[2] }.takeIf { it.isNotBlank() }
    }

    fun parseLegacyTransferValues(html: String): Map<String, String> {
        val map = linkedMapOf<String, String>()
        LEGACY_TRANSFER_VAL_REGEX.findAll(html).forEach { m ->
            map[m.groupValues[1]] = m.groupValues[2]
        }
        return map
    }

    fun unescapeXml(value: String): String {
        return value
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
    }
}
