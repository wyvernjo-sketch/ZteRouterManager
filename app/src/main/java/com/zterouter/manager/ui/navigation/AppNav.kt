package com.zterouter.manager.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zterouter.manager.ui.RouterViewModel
import com.zterouter.manager.ui.screens.DashboardScreen
import com.zterouter.manager.ui.screens.DevicesScreen
import com.zterouter.manager.ui.screens.LoginScreen
import com.zterouter.manager.ui.screens.ProtectionScreen
import com.zterouter.manager.ui.screens.RouterWebViewScreen
import com.zterouter.manager.ui.screens.WifiScreen
import com.zterouter.manager.ui.theme.AppColors

enum class AppTab(val labelAr: String, val icon: ImageVector) {
    HOME("الرئيسية", Icons.Rounded.Dashboard),
    DEVICES("الأجهزة", Icons.Rounded.Devices),
    WIFI("الواي فاي", Icons.Rounded.Wifi),
    PROTECTION("الحماية", Icons.Rounded.Shield)
}

@Composable
fun RouterManagerApp(viewModel: RouterViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by remember { mutableStateOf(AppTab.HOME) }

    LaunchedEffect(state.snackbarMessage) {
        state.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    if (state.showWebView) {
        RouterWebViewScreen(
            url = state.routerBaseUrl,
            onClose = { viewModel.setWebViewVisible(false) }
        )
        return
    }

    if (!state.isConnected || state.snapshot == null) {
        Scaffold(
            containerColor = AppColors.Background,
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = AppColors.SurfaceElevated,
                        contentColor = AppColors.TextPrimary
                    )
                }
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                LoginScreen(
                    state = state,
                    onCredentialsChange = { h, u, p, pr ->
                        viewModel.updateCredentials(h, u, p, pr)
                    },
                    onRememberChange = viewModel::updateRememberPassword,
                    onConnect = { viewModel.connect(forceDemo = false) },
                    onStartDemo = { viewModel.connect(forceDemo = true) },
                    onOpenWebView = { viewModel.setWebViewVisible(true) }
                )
            }
        }
        return
    }

    val snapshot = state.snapshot!!

    Scaffold(
        containerColor = AppColors.Background,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = AppColors.SurfaceElevated,
                    contentColor = AppColors.TextPrimary
                )
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = AppColors.Surface,
                tonalElevation = 0.dp
            ) {
                AppTab.entries.forEach { tab ->
                    val selected = currentTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { currentTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.labelAr) },
                        label = {
                            Text(
                                text = tab.labelAr,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AppColors.Emerald,
                            selectedTextColor = AppColors.Emerald,
                            unselectedIconColor = AppColors.TextMuted,
                            unselectedTextColor = AppColors.TextMuted,
                            indicatorColor = AppColors.EmeraldSoft
                        )
                    )
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (currentTab) {
                AppTab.HOME -> DashboardScreen(
                    snapshot = snapshot,
                    isRefreshing = state.isRefreshing,
                    onRefresh = { viewModel.refresh() },
                    onNavigate = { currentTab = it },
                    onToggleHideWifi = viewModel::togglePrimaryWifiHidden,
                    onToggleFamilyDns = { enabled ->
                        if (enabled) {
                            viewModel.applyDnsPreset(com.zterouter.manager.data.model.DnsPreset.CLOUDFLARE_FAMILY)
                        } else {
                            viewModel.applyDnsPreset(com.zterouter.manager.data.model.DnsPreset.ISP_DEFAULT)
                        }
                    },
                    onReboot = viewModel::rebootRouter,
                    onOpenWebView = { viewModel.setWebViewVisible(true) },
                    onSwitchToReal = { viewModel.logout(clearSavedPassword = false) }
                )

                AppTab.DEVICES -> DevicesScreen(
                    snapshot = snapshot,
                    isRefreshing = state.isRefreshing,
                    onRefresh = { viewModel.refresh() },
                    onToggleBlock = viewModel::toggleDeviceBlocked,
                    onManualBlock = viewModel::blockManualMac,
                    onSaveDeviceDetails = viewModel::saveDeviceDetails,
                    onSwitchToReal = { viewModel.logout(clearSavedPassword = false) }
                )

                AppTab.WIFI -> WifiScreen(
                    snapshot = snapshot,
                    isRefreshing = state.isRefreshing,
                    onSaveBand = viewModel::updateWifiBand,
                    onCopyMessage = viewModel::postMessage,
                    onSwitchToReal = { viewModel.logout(clearSavedPassword = false) }
                )

                AppTab.PROTECTION -> ProtectionScreen(
                    snapshot = snapshot,
                    diagnostics = state.diagnostics,
                    isRefreshing = state.isRefreshing,
                    onApplyDnsPreset = viewModel::applyDnsPreset,
                    onApplyCustomDns = viewModel::applyDnsConfig,
                    onAddDomain = viewModel::addBlockedDomain,
                    onRemoveDomain = viewModel::removeBlockedDomain,
                    onUpdateQos = viewModel::updateQos,
                    onReboot = viewModel::rebootRouter,
                    onOpenWebView = { viewModel.setWebViewVisible(true) },
                    onLogout = { clear -> viewModel.logout(clearSavedPassword = clear) },
                    onCopyMessage = viewModel::postMessage
                )
            }
        }
    }
}
