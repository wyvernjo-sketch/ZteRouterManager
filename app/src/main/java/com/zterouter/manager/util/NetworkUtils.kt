package com.zterouter.manager.util

import com.zterouter.manager.data.model.DeviceKind
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

object NetworkUtils {

    private val IPV4_REGEX = Regex(
        "^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$"
    )

    private val MAC_REGEX = Regex("^([0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}$")
    private val DOMAIN_REGEX = Regex("^[a-zA-Z0-9]([a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?(\\.[a-zA-Z0-9]([a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?)+$")

    fun normalizeHost(raw: String): String {
        return raw.trim()
            .removePrefix("http://")
            .removePrefix("https://")
            .trimEnd('/')
            .ifBlank { "192.168.1.1" }
    }

    fun isValidIpv4(ip: String): Boolean = IPV4_REGEX.matches(ip.trim())

    fun normalizeMac(raw: String): String {
        val hex = raw.trim().uppercase(Locale.US).replace(Regex("[^0-9A-F]"), "")
        if (hex.length != 12) return raw.trim().uppercase(Locale.US)
        return hex.chunked(2).joinToString(":")
    }

    fun isValidMac(mac: String): Boolean {
        val trimmed = mac.trim()
        return MAC_REGEX.matches(trimmed) || Regex("^[0-9A-Fa-f]{12}$").matches(trimmed)
    }

    fun normalizeDomain(raw: String): String {
        return raw.trim()
            .lowercase(Locale.US)
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .substringBefore("/")
            .substringBefore("?")
            .trim()
    }

    fun isValidDomain(raw: String): Boolean {
        val clean = normalizeDomain(raw)
        return clean.isNotEmpty() && DOMAIN_REGEX.matches(clean)
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun generateStrongPassword(length: Int = 14): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789@#!"
        val random = SecureRandom()
        return buildString(length) {
            repeat(length) {
                append(alphabet[random.nextInt(alphabet.length)])
            }
        }
    }

    /** Returns 0 (invalid/too short) .. 4 (very strong). */
    fun passwordStrengthScore(password: String): Int {
        if (password.length < 8) return 0
        var score = 1
        if (password.length >= 10) score++
        if (password.any { it.isUpperCase() } && password.any { it.isLowerCase() }) score++
        if (password.any { it.isDigit() } && password.any { !it.isLetterOrDigit() }) score++
        return score.coerceIn(0, 4)
    }

    fun passwordStrengthLabelAr(score: Int): String = when (score) {
        0 -> "ضعيف جداً (8 حروف على الأقل)"
        1 -> "ضعيف"
        2 -> "متوسط"
        3 -> "قوي"
        else -> "قوي جداً"
    }

    fun inferDeviceKind(name: String, mac: String = ""): DeviceKind {
        val n = name.lowercase(Locale.US)
        return when {
            listOf("tv", "bravia", "lgwebos", "tizen", "roku", "firetv", "chromecast", "androidtv", "smarttv").any { n.contains(it) } -> DeviceKind.TV
            listOf("ipad", "tab", "tablet", "matepad").any { n.contains(it) } -> DeviceKind.TABLET
            listOf("ps4", "ps5", "playstation", "xbox", "nintendo", "switch").any { n.contains(it) } -> DeviceKind.CONSOLE
            listOf("laptop", "macbook", "desktop", "pc", "windows", "thinkpad", "dell", "hp-", "asus", "lenovo").any { n.contains(it) } -> DeviceKind.LAPTOP
            listOf("cam", "esp", "tuya", "smart", "plug", "bulb", "echo", "alexa", "printer").any { n.contains(it) } -> DeviceKind.IOT
            listOf("iphone", "galaxy", "samsung", "redmi", "xiaomi", "oppo", "realme", "vivo", "pixel", "huawei", "phone", "android", "poco").any { n.contains(it) } -> DeviceKind.PHONE
            mac.startsWith("A4:83:E7") || mac.startsWith("F0:18:98") -> DeviceKind.PHONE
            else -> DeviceKind.UNKNOWN
        }
    }

    fun buildWifiQrPayload(ssid: String, password: String, hidden: Boolean, security: String): String {
        val auth = when {
            security.contains("WPA", ignoreCase = true) -> "WPA"
            security.contains("WEP", ignoreCase = true) -> "WEP"
            password.isEmpty() -> "nopass"
            else -> "WPA"
        }
        fun esc(s: String): String = s.replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace(":", "\\:")
        return "WIFI:T:$auth;S:${esc(ssid)};P:${esc(password)};H:${if (hidden) "true" else "false"};;"
    }

    fun formatUptimeAr(totalSeconds: Long): String {
        if (totalSeconds <= 0) return "—"
        val days = totalSeconds / 86_400
        val hours = (totalSeconds % 86_400) / 3_600
        val minutes = (totalSeconds % 3_600) / 60
        return buildString {
            if (days > 0) append("${days}ي ")
            if (hours > 0 || days > 0) append("${hours}س ")
            append("${minutes}د")
        }.trim()
    }
}
