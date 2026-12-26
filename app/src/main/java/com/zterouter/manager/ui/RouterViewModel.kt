package com.zterouter.manager.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zterouter.manager.data.api.AutoRouterClient
import com.zterouter.manager.data.api.RouterClient
import com.zterouter.manager.data.local.AppPreferences
import com.zterouter.manager.data.model.ConnectedDevice
import com.zterouter.manager.data.model.DiagnosticEntry
import com.zterouter.manager.data.model.DnsConfig
import com.zterouter.manager.data.model.DnsPreset
import com.zterouter.manager.data.model.FirmwareProfile
import com.zterouter.manager.data.model.QosConfig
import com.zterouter.manager.data.model.RouterCredentials
import com.zterouter.manager.data.model.RouterSnapshot
import com.zterouter.manager.data.model.WifiBandConfig
import com.zterouter.manager.util.NetworkUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RouterUiState(
    val isConnected: Boolean = false,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val credentials: RouterCredentials = RouterCredentials(),
    val rememberPassword: Boolean = true,
    val snapshot: RouterSnapshot? = null,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
    val diagnostics: List<DiagnosticEntry> = emptyList(),
    val showWebView: Boolean = false,
    val routerBaseUrl: String = "http://192.168.1.1"
)

class RouterViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = AppPreferences(application.applicationContext)
    private val client: RouterClient = AutoRouterClient()

    private val _uiState = MutableStateFlow(
        RouterUiState(
            credentials = prefs.loadCredentials(),
            rememberPassword = prefs.isRememberPassword()
        )
    )
    val uiState: StateFlow<RouterUiState> = _uiState.asStateFlow()

    fun updateCredentials(
        host: String = _uiState.value.credentials.host,
        username: String = _uiState.value.credentials.username,
        password: String = _uiState.value.credentials.password,
        profile: FirmwareProfile = _uiState.value.credentials.profile
    ) {
        _uiState.update {
            it.copy(
                credentials = RouterCredentials(host, username, password, profile),
                errorMessage = null
            )
        }
    }

    fun updateRememberPassword(remember: Boolean) {
        _uiState.update { it.copy(rememberPassword = remember) }
    }

    fun connect(forceDemo: Boolean = false) {
        val current = _uiState.value
        val creds = if (forceDemo) {
            current.credentials.copy(profile = FirmwareProfile.DEMO)
        } else {
            current.credentials.copy(
                host = NetworkUtils.normalizeHost(current.credentials.host),
                username = current.credentials.username.trim().ifBlank { "admin" }
            )
        }

        if (!forceDemo && creds.password.isBlank()) {
            _uiState.update { it.copy(errorMessage = "من فضلك اكتب باسوورد الراوتر (مكتوب على ظهر الراوتر لو مغيرتوش).") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = client.connect(creds)
            result.fold(
                onSuccess = { snap ->
                    if (!forceDemo) {
                        prefs.saveCredentials(creds, _uiState.value.rememberPassword)
                    }
                    _uiState.update {
                        it.copy(
                            isConnected = true,
                            isLoading = false,
                            snapshot = decorateWithLocalPrefs(snap),
                            diagnostics = client.getDiagnostics(),
                            routerBaseUrl = client.getBaseUrl(),
                            errorMessage = null,
                            snackbarMessage = if (snap.info.isDemo) {
                                "تم تشغيل الوضع التجريبي (Demo Mode)"
                            } else {
                                "تم الاتصال بالراوتر: ${snap.info.modelName}"
                            }
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isConnected = false,
                            isLoading = false,
                            diagnostics = client.getDiagnostics(),
                            errorMessage = err.message ?: "تعذر الاتصال بالراوتر"
                        )
                    }
                }
            )
        }
    }

    fun refresh(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) _uiState.update { it.copy(isRefreshing = true) }
            client.refresh().fold(
                onSuccess = { snap ->
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            snapshot = decorateWithLocalPrefs(snap),
                            diagnostics = client.getDiagnostics()
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            diagnostics = client.getDiagnostics(),
                            snackbarMessage = err.message ?: "فشل التحديث"
                        )
                    }
                }
            )
        }
    }

    fun toggleDeviceBlocked(device: ConnectedDevice) {
        val newBlocked = !device.isBlocked
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            client.setDeviceBlocked(device.mac, newBlocked, device.displayName).fold(
                onSuccess = {
                    val snap = client.refresh().getOrNull() ?: _uiState.value.snapshot?.let { current ->
                        current.copy(
                            devices = current.devices.map { d ->
                                if (d.mac == device.mac) d.copy(isBlocked = newBlocked, isOnline = !newBlocked) else d
                            }
                        )
                    }
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            snapshot = snap?.let(::decorateWithLocalPrefs),
                            diagnostics = client.getDiagnostics(),
                            snackbarMessage = if (newBlocked) {
                                "تم قطع النت عن ${device.displayName}"
                            } else {
                                "تم إعادة النت لـ ${device.displayName}"
                            }
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            diagnostics = client.getDiagnostics(),
                            snackbarMessage = err.message ?: "تعذر تنفيذ العملية"
                        )
                    }
                }
            )
        }
    }

    fun blockManualMac(macRaw: String, label: String) {
        val mac = NetworkUtils.normalizeMac(macRaw)
        if (!NetworkUtils.isValidMac(mac)) {
            postMessage("عنوان MAC غير صحيح (مثال: AA:BB:CC:DD:EE:FF)")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            client.setDeviceBlocked(mac, true, label.ifBlank { "جهاز محظور" }).fold(
                onSuccess = {
                    if (label.isNotBlank()) prefs.saveDeviceAlias(mac, label)
                    refresh(silent = false)
                    postMessage("تم حظر الجهاز $mac")
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            snackbarMessage = err.message ?: "تعذر حظر الجهاز"
                        )
                    }
                }
            )
        }
    }

    fun saveDeviceDetails(
        device: ConnectedDevice,
        customAlias: String,
        downLimitMbps: Int?,
        upLimitMbps: Int?,
        localQuotaAlertGb: Double?
    ) {
        prefs.saveDeviceAlias(device.mac, customAlias)
        prefs.saveLocalQuotaAlertGb(device.mac, localQuotaAlertGb)

        viewModelScope.launch {
            val speedChanged = downLimitMbps != device.downloadLimitMbps || upLimitMbps != device.uploadLimitMbps
            if (speedChanged) {
                client.setDeviceSpeedLimit(device.mac, downLimitMbps, upLimitMbps).fold(
                    onSuccess = {
                        refresh(silent = true)
                        postMessage("تم حفظ بيانات الجهاز وتحديد السرعة")
                    },
                    onFailure = { err ->
                        _uiState.update { state ->
                            state.copy(
                                snapshot = state.snapshot?.let(::decorateWithLocalPrefs),
                                snackbarMessage = err.message ?: "تم حفظ الاسم والتنبيه المحلي"
                            )
                        }
                    }
                )
            } else {
                _uiState.update { state ->
                    state.copy(
                        snapshot = state.snapshot?.let(::decorateWithLocalPrefs),
                        snackbarMessage = "تم حفظ الاسم والتنبيه المحلي لـ ${customAlias.ifBlank { device.name }}"
                    )
                }
            }
        }
    }

    fun updateWifiBand(updated: WifiBandConfig) {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            client.updateWifiBand(updated).fold(
                onSuccess = {
                    refresh(silent = false)
                    postMessage("تم حفظ إعدادات ${updated.bandLabel} بنجاح")
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            diagnostics = client.getDiagnostics(),
                            snackbarMessage = err.message ?: "تعذر حفظ إعدادات الواي فاي"
                        )
                    }
                }
            )
        }
    }

    fun togglePrimaryWifiHidden() {
        val band = _uiState.value.snapshot?.wifiBands?.firstOrNull() ?: run {
            postMessage("تعذر قراءة إعدادات الواي فاي من الراوتر")
            return
        }
        updateWifiBand(band.copy(hidden = !band.hidden))
    }

    fun applyDnsPreset(preset: DnsPreset) {
        applyDnsConfig(
            DnsConfig(
                primaryDns = preset.primary,
                secondaryDns = preset.secondary,
                useCustom = preset != DnsPreset.ISP_DEFAULT
            )
        )
    }

    fun applyDnsConfig(config: DnsConfig) {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            client.setDnsConfig(config).fold(
                onSuccess = {
                    refresh(silent = false)
                    val msg = if (config.isAdultProtectionEnabled) {
                        "تم تفعيل حجب المواقع الإباحية (${config.activePreset?.titleAr})"
                    } else if (config.primaryDns.isBlank()) {
                        "تم استعادة DNS الشركة الافتراضي"
                    } else {
                        "تم تحديث DNS إلى ${config.primaryDns}"
                    }
                    postMessage(msg)
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            diagnostics = client.getDiagnostics(),
                            snackbarMessage = err.message ?: "تعذر تحديث الـ DNS"
                        )
                    }
                }
            )
        }
    }

    fun addBlockedDomain(rawDomain: String) {
        val clean = NetworkUtils.normalizeDomain(rawDomain)
        if (!NetworkUtils.isValidDomain(clean)) {
            postMessage("اكتب اسم موقع صحيح مثل example.com")
            return
        }
        val current = _uiState.value.snapshot?.blockedDomains.orEmpty()
        if (current.any { it.equals(clean, ignoreCase = true) }) {
            postMessage("الموقع موجود بالفعل في قائمة الحظر")
            return
        }
        saveBlockedDomains(current + clean, "تم إضافة $clean إلى قائمة الحظر")
    }

    fun removeBlockedDomain(domain: String) {
        val updated = _uiState.value.snapshot?.blockedDomains.orEmpty()
            .filterNot { it.equals(domain, ignoreCase = true) }
        saveBlockedDomains(updated, "تم إزالة $domain من قائمة الحظر")
    }

    private fun saveBlockedDomains(domains: List<String>, successMsg: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            client.setBlockedDomains(domains).fold(
                onSuccess = {
                    refresh(silent = false)
                    postMessage(successMsg)
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            diagnostics = client.getDiagnostics(),
                            snackbarMessage = err.message ?: "تعذر تحديث قائمة المواقع المحظورة"
                        )
                    }
                }
            )
        }
    }

    fun updateQos(config: QosConfig) {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            client.setQosConfig(config).fold(
                onSuccess = {
                    refresh(silent = false)
                    postMessage("تم تحديث إعدادات السرعة (QoS)")
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            diagnostics = client.getDiagnostics(),
                            snackbarMessage = err.message ?: "تعذر تحديث إعدادات QoS"
                        )
                    }
                }
            )
        }
    }

    fun rebootRouter() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            client.reboot().fold(
                onSuccess = {
                    val isDemo = _uiState.value.snapshot?.info?.isDemo == true
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            diagnostics = client.getDiagnostics(),
                            snackbarMessage = if (isDemo) {
                                "تمت محاكاة إعادة تشغيل الراوتر (Demo)"
                            } else {
                                "تم إرسال أمر إعادة التشغيل. سينقطع النت لمدة دقيقة تقريباً."
                            }
                        )
                    }
                    if (isDemo) refresh(silent = true)
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            diagnostics = client.getDiagnostics(),
                            snackbarMessage = err.message ?: "فشل إعادة تشغيل الراوتر"
                        )
                    }
                }
            )
        }
    }

    fun setWebViewVisible(visible: Boolean) {
        _uiState.update { it.copy(showWebView = visible) }
    }

    fun logout(clearSavedPassword: Boolean = false) {
        viewModelScope.launch {
            client.logout()
            if (clearSavedPassword) {
                prefs.clearCredentials()
            }
            _uiState.update {
                it.copy(
                    isConnected = false,
                    snapshot = null,
                    showWebView = false,
                    credentials = if (clearSavedPassword) it.credentials.copy(password = "") else it.credentials
                )
            }
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun postMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    private fun decorateWithLocalPrefs(snapshot: RouterSnapshot): RouterSnapshot {
        return snapshot.copy(
            devices = snapshot.devices.map { dev ->
                dev.copy(
                    customAlias = prefs.getDeviceAlias(dev.mac),
                    localQuotaAlertGb = prefs.getLocalQuotaAlertGb(dev.mac) ?: dev.localQuotaAlertGb
                )
            }
        )
    }

    override fun onCleared() {
        super.onCleared()
        // Best-effort session release not required on process death, explicit logout handles it cleanly.
    }
}
