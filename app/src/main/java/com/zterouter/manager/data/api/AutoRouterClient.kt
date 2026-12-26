package com.zterouter.manager.data.api

import com.zterouter.manager.data.model.DiagnosticEntry
import com.zterouter.manager.data.model.DnsConfig
import com.zterouter.manager.data.model.FirmwareProfile
import com.zterouter.manager.data.model.QosConfig
import com.zterouter.manager.data.model.RouterCapabilities
import com.zterouter.manager.data.model.RouterCredentials
import com.zterouter.manager.data.model.RouterException
import com.zterouter.manager.data.model.RouterSnapshot
import com.zterouter.manager.data.model.WifiBandConfig

/**
 * Automatically selects ZteLuaRouterClient or ZteGchRouterClient depending on user profile or probe result.
 */
class AutoRouterClient : RouterClient {
    private var delegate: RouterClient = ZteLuaRouterClient()

    override val isDemo: Boolean get() = delegate.isDemo
    override val capabilities: RouterCapabilities get() = delegate.capabilities

    override suspend fun connect(credentials: RouterCredentials): Result<RouterSnapshot> {
        return when (credentials.profile) {
            FirmwareProfile.DEMO -> {
                delegate = MockRouterClient()
                delegate.connect(credentials)
            }
            FirmwareProfile.ZTE_LUA -> {
                delegate = ZteLuaRouterClient()
                delegate.connect(credentials)
            }
            FirmwareProfile.ZTE_GCH -> {
                delegate = ZteGchRouterClient()
                delegate.connect(credentials)
            }
            FirmwareProfile.AUTO -> {
                val luaClient = ZteLuaRouterClient()
                val luaResult = luaClient.connect(credentials)
                if (luaResult.isSuccess) {
                    delegate = luaClient
                    return luaResult
                }
                val luaErr = luaResult.exceptionOrNull()
                if (luaErr is RouterException && luaErr.isAuthError) {
                    delegate = luaClient
                    return luaResult
                }
                val gchClient = ZteGchRouterClient()
                val gchResult = gchClient.connect(credentials)
                if (gchResult.isSuccess) {
                    delegate = gchClient
                    return gchResult
                }
                delegate = luaClient
                Result.failure(
                    RouterException(
                        "تعذر اكتشاف سوفتوير الراوتر تلقائياً.\nتأكد من عنوان IP (${credentials.host}) وإنك على نفس الواي فاي، أو جرّب اختيار نوع السوفتوير يدوياً.",
                        cause = luaErr
                    )
                )
            }
        }
    }

    override suspend fun refresh(): Result<RouterSnapshot> = delegate.refresh()
    override suspend fun logout() = delegate.logout()
    override suspend fun setDeviceBlocked(mac: String, blocked: Boolean, deviceName: String) =
        delegate.setDeviceBlocked(mac, blocked, deviceName)

    override suspend fun setDeviceSpeedLimit(mac: String, downloadLimitMbps: Int?, uploadLimitMbps: Int?) =
        delegate.setDeviceSpeedLimit(mac, downloadLimitMbps, uploadLimitMbps)

    override suspend fun updateWifiBand(config: WifiBandConfig) = delegate.updateWifiBand(config)
    override suspend fun setDnsConfig(config: DnsConfig) = delegate.setDnsConfig(config)
    override suspend fun setBlockedDomains(domains: List<String>) = delegate.setBlockedDomains(domains)
    override suspend fun setQosConfig(config: QosConfig) = delegate.setQosConfig(config)
    override suspend fun reboot() = delegate.reboot()
    override fun getDiagnostics(): List<DiagnosticEntry> = delegate.getDiagnostics()
    override fun getBaseUrl(): String = delegate.getBaseUrl()
}
