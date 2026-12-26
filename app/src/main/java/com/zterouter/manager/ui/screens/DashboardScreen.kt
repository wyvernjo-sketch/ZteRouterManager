package com.zterouter.manager.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zterouter.manager.data.model.RouterSnapshot
import com.zterouter.manager.ui.components.ConfirmActionDialog
import com.zterouter.manager.ui.components.DemoBanner
import com.zterouter.manager.ui.components.GlassCard
import com.zterouter.manager.ui.components.SectionHeader
import com.zterouter.manager.ui.components.StatusPill
import com.zterouter.manager.ui.navigation.AppTab
import com.zterouter.manager.ui.theme.AppColors
import java.util.Locale

@Composable
fun DashboardScreen(
    snapshot: RouterSnapshot,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onNavigate: (AppTab) -> Unit,
    onToggleHideWifi: () -> Unit,
    onToggleFamilyDns: (Boolean) -> Unit,
    onReboot: () -> Unit,
    onOpenWebView: () -> Unit,
    onSwitchToReal: () -> Unit
) {
    var confirmReboot by remember { mutableStateOf(false) }

    val info = snapshot.info
    val onlineCount = snapshot.devices.count { it.isOnline }
    val blockedCount = snapshot.devices.count { it.isBlocked }
    val primaryWifi = snapshot.wifiBands.firstOrNull()
    val adultProtected = snapshot.dns.isAdultProtectionEnabled

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "لوحة التحكم",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = AppColors.TextPrimary
                )
                Text(
                    text = info.modelName,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.TextSecondary
                )
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(AppColors.SurfaceVariant)
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = AppColors.Emerald
                    )
                } else {
                    Icon(Icons.Rounded.Refresh, contentDescription = "تحديث", tint = AppColors.Emerald)
                }
            }
        }

        if (info.isDemo) {
            DemoBanner(onSwitchToReal = onSwitchToReal)
        }

        // Router Hero Status Card
        GlassCard(
            containerColor = AppColors.Surface,
            borderColor = AppColors.Emerald.copy(alpha = 0.35f)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(AppColors.EmeraldSoft, AppColors.CyanSoft)
                        )
                    )
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(AppColors.Background.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Router,
                            contentDescription = null,
                            tint = AppColors.Emerald,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        StatusPill(
                            text = if (info.isDemo) "تجريبي • متصل" else "متصل بالإنترنت",
                            color = AppColors.Emerald,
                            backgroundColor = AppColors.Background.copy(alpha = 0.65f)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "IP: ${info.wanIp}",
                            color = AppColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "مدة التشغيل: ${info.uptimeText}  •  ${info.firmwareVersion}",
                            color = AppColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SpeedStatBox(
                    modifier = Modifier.weight(1f),
                    label = "سرعة التحميل",
                    value = if (info.downloadSpeedMbps > 0) String.format(Locale.US, "%.1f Mbps", info.downloadSpeedMbps) else "—",
                    sub = info.snrDownDb?.let { "SNR: ${it} dB" } ?: "خط DSL / Fiber",
                    icon = Icons.Rounded.ArrowDownward,
                    accent = AppColors.Emerald
                )
                SpeedStatBox(
                    modifier = Modifier.weight(1f),
                    label = "سرعة الرفع",
                    value = if (info.uploadSpeedMbps > 0) String.format(Locale.US, "%.1f Mbps", info.uploadSpeedMbps) else "—",
                    sub = info.snrUpDb?.let { "SNR: ${it} dB" } ?: "خط DSL / Fiber",
                    icon = Icons.Rounded.ArrowUpward,
                    accent = AppColors.Cyan
                )
            }

            if (info.cpuUsagePercent > 0 || info.memoryUsagePercent > 0) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MiniMeter(
                        modifier = Modifier.weight(1f),
                        label = "المعالج (CPU)",
                        percent = info.cpuUsagePercent,
                        color = AppColors.Cyan
                    )
                    MiniMeter(
                        modifier = Modifier.weight(1f),
                        label = "الذاكرة (RAM)",
                        percent = info.memoryUsagePercent,
                        color = AppColors.Amber
                    )
                }
            }
        }

        // Quick Metrics Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricTile(
                modifier = Modifier.weight(1f),
                title = "متصل الآن",
                value = "$onlineCount",
                icon = Icons.Rounded.Devices,
                color = AppColors.Cyan,
                onClick = { onNavigate(AppTab.DEVICES) }
            )
            MetricTile(
                modifier = Modifier.weight(1f),
                title = "محظور",
                value = "$blockedCount",
                icon = Icons.Rounded.Block,
                color = AppColors.Danger,
                onClick = { onNavigate(AppTab.DEVICES) }
            )
            MetricTile(
                modifier = Modifier.weight(1f),
                title = "حجب الإباحي",
                value = if (adultProtected) "مفعّل" else "موقوف",
                icon = Icons.Rounded.Shield,
                color = if (adultProtected) AppColors.Emerald else AppColors.Amber,
                onClick = { onNavigate(AppTab.PROTECTION) }
            )
        }

        // Quick Actions
        SectionHeader(
            title = "إجراءات سريعة",
            subtitle = "تحكم بضغطة واحدة في أهم إعدادات الراوتر"
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickActionCard(
                modifier = Modifier.weight(1f),
                icon = if (primaryWifi?.hidden == true) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                title = if (primaryWifi?.hidden == true) "إظهار الشبكة" else "إخفاء الشبكة",
                subtitle = primaryWifi?.ssid ?: "الواي فاي الأساسي",
                accent = if (primaryWifi?.hidden == true) AppColors.Amber else AppColors.Cyan,
                onClick = onToggleHideWifi
            )
            QuickActionCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.Shield,
                title = if (adultProtected) "إيقاف Family DNS" else "حجب المواقع الإباحية",
                subtitle = if (adultProtected) snapshot.dns.activePreset?.titleAr ?: "مفعّل" else "تفعيل Cloudflare 1.1.1.3",
                accent = if (adultProtected) AppColors.Emerald else AppColors.Amber,
                onClick = { onToggleFamilyDns(!adultProtected) }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickActionCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.Key,
                title = "تغيير الباسوورد",
                subtitle = "إدارة الواي فاي وQR",
                accent = AppColors.Cyan,
                onClick = { onNavigate(AppTab.WIFI) }
            )
            QuickActionCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.RestartAlt,
                title = "إعادة تشغيل الراوتر",
                subtitle = "Reboot آمن بتأكيد",
                accent = AppColors.Danger,
                onClick = { confirmReboot = true }
            )
        }

        // Official web fallback card
        GlassCard(
            modifier = Modifier.clickable(onClick = onOpenWebView),
            containerColor = AppColors.SurfaceVariant.copy(alpha = 0.7f)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.OpenInBrowser,
                    contentDescription = null,
                    tint = AppColors.Cyan,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "فتح صفحة الراوتر الرسمية داخل التطبيق",
                        color = AppColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "لو موديلك فيه إعداد متقدم مش ظاهر هنا (مثل DSL أو VLAN)",
                        color = AppColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Wi-Fi quick summary
        if (primaryWifi != null) {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Wifi, contentDescription = null, tint = AppColors.Emerald)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "الشبكة الأساسية: ${primaryWifi.ssid}",
                            color = AppColors.TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "${if (primaryWifi.hidden) "مخفية" else "ظاهرة"}  •  القناة ${primaryWifi.channel}  •  ${primaryWifi.securityMode}",
                            color = AppColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }

    if (confirmReboot) {
        ConfirmActionDialog(
            title = "إعادة تشغيل الراوتر؟",
            message = "هينقطع الإنترنت عن كل الأجهزة في البيت لمدة دقيقة تقريباً لحد ما الراوتر يرجع يشتغل.",
            confirmLabel = "أعد التشغيل الآن",
            isDanger = true,
            onConfirm = {
                confirmReboot = false
                onReboot()
            },
            onDismiss = { confirmReboot = false }
        )
    }
}

@Composable
private fun SpeedStatBox(
    modifier: Modifier,
    label: String,
    value: String,
    sub: String,
    icon: ImageVector,
    accent: Color
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(AppColors.SurfaceVariant)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(label, color = AppColors.TextSecondary, fontSize = 12.sp)
        }
        Spacer(Modifier.height(6.dp))
        Text(value, color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(sub, color = AppColors.TextMuted, fontSize = 11.sp)
    }
}

@Composable
private fun MiniMeter(
    modifier: Modifier,
    label: String,
    percent: Int,
    color: Color
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = AppColors.TextSecondary, fontSize = 11.sp)
            Text("$percent%", color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { (percent.coerceIn(0, 100)) / 100f },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = color,
            trackColor = AppColors.SurfaceVariant
        )
    }
}

@Composable
private fun MetricTile(
    modifier: Modifier,
    title: String,
    value: String,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = modifier.clickable(onClick = onClick),
        containerColor = AppColors.Surface
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(8.dp))
        Text(value, color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(title, color = AppColors.TextSecondary, fontSize = 11.sp)
    }
}

@Composable
private fun QuickActionCard(
    modifier: Modifier,
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = modifier.clickable(onClick = onClick),
        containerColor = AppColors.Surface
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(title, color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, color = AppColors.TextSecondary, fontSize = 11.sp, maxLines = 1)
    }
}
