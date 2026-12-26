package com.zterouter.manager.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zterouter.manager.data.model.ConnectedDevice
import com.zterouter.manager.data.model.ConnectionType
import com.zterouter.manager.data.model.RouterSnapshot
import com.zterouter.manager.ui.components.DemoBanner
import com.zterouter.manager.ui.components.GlassCard
import com.zterouter.manager.ui.components.StatusPill
import com.zterouter.manager.ui.components.deviceKindIcon
import com.zterouter.manager.ui.theme.AppColors
import java.util.Locale
import kotlin.math.roundToInt

private enum class DeviceFilter(val labelAr: String) {
    ALL("الكل"),
    ONLINE("متصل"),
    BLOCKED("محظور"),
    WIFI("واي فاي"),
    LAN("كابل LAN")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevicesScreen(
    snapshot: RouterSnapshot,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onToggleBlock: (ConnectedDevice) -> Unit,
    onManualBlock: (mac: String, label: String) -> Unit,
    onSaveDeviceDetails: (ConnectedDevice, String, Int?, Int?, Double?) -> Unit,
    onSwitchToReal: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(DeviceFilter.ALL) }
    var editingDevice by remember { mutableStateOf<ConnectedDevice?>(null) }
    var showAddMacDialog by remember { mutableStateOf(false) }

    val filteredDevices = remember(snapshot.devices, searchQuery, filter) {
        snapshot.devices.filter { dev ->
            val matchesFilter = when (filter) {
                DeviceFilter.ALL -> true
                DeviceFilter.ONLINE -> dev.isOnline && !dev.isBlocked
                DeviceFilter.BLOCKED -> dev.isBlocked
                DeviceFilter.WIFI -> dev.connectionType == ConnectionType.WIFI_2G || dev.connectionType == ConnectionType.WIFI_5G
                DeviceFilter.LAN -> dev.connectionType == ConnectionType.LAN
            }
            val q = searchQuery.trim()
            val matchesSearch = q.isEmpty() ||
                dev.displayName.contains(q, true) ||
                dev.mac.contains(q, true) ||
                dev.ip.contains(q, true)
            matchesFilter && matchesSearch
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddMacDialog = true },
                containerColor = AppColors.Emerald,
                contentColor = Color(0xFF042F22)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "حظر MAC يدوياً")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "الأجهزة المتصلة",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = AppColors.TextPrimary
                    )
                    Text(
                        text = "${snapshot.devices.count { it.isOnline }} متصل • ${snapshot.devices.count { it.isBlocked }} محظور",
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
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = AppColors.Emerald)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "تحديث", tint = AppColors.Emerald)
                    }
                }
            }

            if (snapshot.info.isDemo) {
                Spacer(Modifier.height(10.dp))
                DemoBanner(onSwitchToReal = onSwitchToReal)
            }

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("ابحث بالاسم أو IP أو MAC...", color = AppColors.TextMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = AppColors.TextSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AppColors.Emerald,
                    unfocusedBorderColor = AppColors.Border,
                    focusedTextColor = AppColors.TextPrimary,
                    unfocusedTextColor = AppColors.TextPrimary,
                    focusedContainerColor = AppColors.Surface,
                    unfocusedContainerColor = AppColors.Surface
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DeviceFilter.entries.forEach { item ->
                    val selected = filter == item
                    FilterChip(
                        selected = selected,
                        onClick = { filter = item },
                        label = { Text(item.labelAr, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AppColors.EmeraldSoft,
                            selectedLabelColor = AppColors.Emerald,
                            containerColor = AppColors.Surface,
                            labelColor = AppColors.TextSecondary
                        )
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            if (filteredDevices.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "لا توجد أجهزة مطابقة للفلتر الحالي",
                        color = AppColors.TextSecondary
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredDevices, key = { it.id }) { device ->
                        DeviceCard(
                            device = device,
                            onToggleBlock = { onToggleBlock(device) },
                            onEditLimits = { editingDevice = device }
                        )
                    }
                    item { Spacer(Modifier.height(72.dp)) }
                }
            }
        }
    }

    editingDevice?.let { device ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { editingDevice = null },
            sheetState = sheetState,
            containerColor = AppColors.SurfaceElevated
        ) {
            DeviceLimitSheetContent(
                device = device,
                supportsPerDeviceSpeed = snapshot.capabilities.supportsPerDeviceSpeedLimit,
                onSave = { alias, downMbps, upMbps, quotaGb ->
                    editingDevice = null
                    onSaveDeviceDetails(device, alias, downMbps, upMbps, quotaGb)
                },
                onClose = { editingDevice = null }
            )
        }
    }

    if (showAddMacDialog) {
        ManualBlockDialog(
            onConfirm = { mac, label ->
                showAddMacDialog = false
                onManualBlock(mac, label)
            },
            onDismiss = { showAddMacDialog = false }
        )
    }
}

@Composable
private fun DeviceCard(
    device: ConnectedDevice,
    onToggleBlock: () -> Unit,
    onEditLimits: () -> Unit
) {
    val accent = when {
        device.isBlocked -> AppColors.Danger
        device.isOnline -> AppColors.Emerald
        else -> AppColors.TextMuted
    }

    GlassCard(
        borderColor = if (device.isBlocked) AppColors.Danger.copy(alpha = 0.45f) else AppColors.Border
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = deviceKindIcon(device.kind),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.displayName,
                    color = AppColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(
                    text = "${device.ip}  •  ${device.connectionType.labelAr}",
                    color = AppColors.TextSecondary,
                    fontSize = 12.sp
                )
                Text(
                    text = device.mac,
                    color = AppColors.TextMuted,
                    fontSize = 11.sp
                )
            }
            StatusPill(
                text = when {
                    device.isBlocked -> "محظور"
                    device.isOnline -> "متصل"
                    else -> "أوفلاين"
                },
                color = accent,
                backgroundColor = accent.copy(alpha = 0.14f)
            )
        }

        if (device.downloadLimitMbps != null || device.localQuotaAlertGb != null || device.currentRateMbps > 0.0) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(AppColors.SurfaceVariant)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (device.currentRateMbps > 0.0 && !device.isBlocked) {
                    Text(
                        text = String.format(Locale.US, "السحب: %.1f Mbps", device.currentRateMbps),
                        color = AppColors.Cyan,
                        fontSize = 11.sp
                    )
                }
                device.downloadLimitMbps?.let { lim ->
                    Text(
                        text = "حد السرعة: $lim Mbps",
                        color = AppColors.Amber,
                        fontSize = 11.sp
                    )
                }
                device.localQuotaAlertGb?.let { q ->
                    Text(
                        text = String.format(Locale.US, "تنبيه: %.0f GB", q),
                        color = AppColors.TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onToggleBlock,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (device.isBlocked) AppColors.EmeraldSoft else AppColors.DangerSoft,
                    contentColor = if (device.isBlocked) AppColors.Emerald else AppColors.Danger
                )
            ) {
                Icon(
                    imageVector = if (device.isBlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (device.isBlocked) "تشغيل النت" else "قطع النت",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }

            OutlinedButton(
                onClick = onEditLimits,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AppColors.Cyan)
            ) {
                Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("السرعة والاسم", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun DeviceLimitSheetContent(
    device: ConnectedDevice,
    supportsPerDeviceSpeed: Boolean,
    onSave: (String, Int?, Int?, Double?) -> Unit,
    onClose: () -> Unit
) {
    var alias by remember { mutableStateOf(device.customAlias ?: device.name) }
    var downSlider by remember { mutableFloatStateOf((device.downloadLimitMbps ?: 0).toFloat()) }
    var upSlider by remember { mutableFloatStateOf((device.uploadLimitMbps ?: 0).toFloat()) }
    var quotaText by remember { mutableStateOf(device.localQuotaAlertGb?.roundToInt()?.toString().orEmpty()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "إعدادات الجهاز",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = AppColors.TextPrimary
        )
        Text(text = "${device.mac} • ${device.ip}", color = AppColors.TextSecondary, fontSize = 12.sp)

        OutlinedTextField(
            value = alias,
            onValueChange = { alias = it },
            label = { Text("اسم مميز للجهاز (مثال: موبايل أخويا)") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Column {
            val downVal = downSlider.roundToInt()
            Text(
                text = "حد سرعة التحميل: ${if (downVal == 0) "مفتوحة (بدون حد)" else "$downVal Mbps"}",
                color = AppColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Slider(
                value = downSlider,
                onValueChange = { downSlider = it },
                valueRange = 0f..50f,
                steps = 49,
                colors = SliderDefaults.colors(thumbColor = AppColors.Emerald, activeTrackColor = AppColors.Emerald)
            )
        }

        Column {
            val upVal = upSlider.roundToInt()
            Text(
                text = "حد سرعة الرفع: ${if (upVal == 0) "مفتوحة (بدون حد)" else "$upVal Mbps"}",
                color = AppColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Slider(
                value = upSlider,
                onValueChange = { upSlider = it },
                valueRange = 0f..20f,
                steps = 19,
                colors = SliderDefaults.colors(thumbColor = AppColors.Cyan, activeTrackColor = AppColors.Cyan)
            )
        }

        if (!supportsPerDeviceSpeed) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(AppColors.AmberSoft)
                    .padding(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = AppColors.Amber, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "ملاحظة: راوترات ZTE العادية مش كلها بتسمح بتحديد سرعة لكل IP عبر الـ API. لو الموديل بتاعك مفيش فيه الخيار ده هيوصلك إشعار واضح وتقدر تفتح إعدادات QoS من صفحة الراوتر.",
                    color = Color(0xFFFDE68A),
                    fontSize = 11.sp
                )
            }
        }

        OutlinedTextField(
            value = quotaText,
            onValueChange = { quotaText = it.filter { c -> c.isDigit() } },
            label = { Text("هدف تنبيه الاستهلاك الشهري (GB - محلي فقط)") },
            supportingText = {
                Text("القطع التلقائي بالـ GB يحتاج راوتر OpenWrt أو MikroTik لأن راوتر ZTE العادي لا يحتفظ بكوتا لكل جهاز.", fontSize = 11.sp)
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(onClick = onClose, modifier = Modifier.weight(1f)) {
                Text("إلغاء", color = AppColors.TextSecondary)
            }
            Button(
                onClick = {
                    val d = downSlider.roundToInt().takeIf { it > 0 }
                    val u = upSlider.roundToInt().takeIf { it > 0 }
                    val q = quotaText.toDoubleOrNull()?.takeIf { it > 0.0 }
                    onSave(alias, d, u, q)
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AppColors.Emerald,
                    contentColor = Color(0xFF042F22)
                )
            ) {
                Text("حفظ", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ManualBlockDialog(
    onConfirm: (mac: String, label: String) -> Unit,
    onDismiss: () -> Unit
) {
    var mac by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.SurfaceElevated,
        title = { Text("حظر جهاز بـ MAC Address", color = AppColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = mac,
                    onValueChange = { mac = it },
                    label = { Text("MAC Address") },
                    placeholder = { Text("AA:BB:CC:DD:EE:FF") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("اسم الجهاز (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(mac, label) },
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Danger, contentColor = Color.White)
            ) {
                Text("حظر الآن", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = AppColors.TextSecondary)
            }
        }
    )
}
