package com.zterouter.manager.data.api

import com.zterouter.manager.data.model.DiagnosticEntry
import com.zterouter.manager.data.model.DnsConfig
import com.zterouter.manager.data.model.QosConfig
import com.zterouter.manager.data.model.RouterCapabilities
import com.zterouter.manager.data.model.RouterCredentials
import com.zterouter.manager.data.model.RouterSnapshot
import com.zterouter.manager.data.model.WifiBandConfig

/**
 * Clean adapter interface for router backends.
 * Supports swapping ZTE Lua, ZTE legacy .gch, Demo Mode, or future brands (Huawei / TP-Link / OpenWrt).
 */
interface RouterClient {
    val isDemo: Boolean
    val capabilities: RouterCapabilities

    suspend fun connect(credentials: RouterCredentials): Result<RouterSnapshot>
    suspend fun refresh(): Result<RouterSnapshot>
    suspend fun logout()

    suspend fun setDeviceBlocked(mac: String, blocked: Boolean, deviceName: String = ""): Result<Unit>
    suspend fun setDeviceSpeedLimit(
        mac: String,
        downloadLimitMbps: Int?,
        uploadLimitMbps: Int?
    ): Result<Unit>

    suspend fun updateWifiBand(config: WifiBandConfig): Result<Unit>
    suspend fun setDnsConfig(config: DnsConfig): Result<Unit>
    suspend fun setBlockedDomains(domains: List<String>): Result<Unit>
    suspend fun setQosConfig(config: QosConfig): Result<Unit>
    suspend fun reboot(): Result<Unit>

    fun getDiagnostics(): List<DiagnosticEntry>
    fun getBaseUrl(): String
}
