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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zterouter.manager.data.model.DiagnosticEntry
import com.zterouter.manager.data.model.DnsConfig
import com.zterouter.manager.data.model.DnsPreset
import com.zterouter.manager.data.model.QosConfig
import com.zterouter.manager.data.model.RouterSnapshot
import com.zterouter.manager.ui.components.ConfirmActionDialog
import com.zterouter.manager.ui.components.GlassCard
import com.zterouter.manager.ui.components.SectionHeader
import com.zterouter.manager.ui.components.StatusPill
import com.zterouter.manager.ui.theme.AppColors
import kotlin.math.roundToInt

@Composable
fun ProtectionScreen(
    snapshot: RouterSnapshot,
    diagnostics: List<DiagnosticEntry>,
    isRefreshing: Boolean,
    onApplyDnsPreset: (DnsPreset) -> Unit,
    onApplyCustomDns: (DnsConfig) -> Unit,
    onAddDomain: (String) -> Unit,
    onRemoveDomain: (String) -> Unit,
    onUpdateQos: (QosConfig) -> Unit,
    onReboot: () -> Unit,
    onOpenWebView: () -> Unit,
    onLogout: (clearSavedPassword: Boolean) -> Unit,
    onCopyMessage: (String) -> Unit
) {
    var domainInput by remember { mutableStateOf("") }
    var customPrimary by remember(snapshot.dns.primaryDns) { mutableStateOf(snapshot.dns.primaryDns) }
    var customSecondary by remember(snapshot.dns.secondaryDns) { mutableStateOf(snapshot.dns.secondaryDns) }
    var qosEnabled by remember(snapshot.qos.enabled) { mutableStateOf(snapshot.qos.enabled) }
    var qosDown by remember(snapshot.qos.globalDownloadLimitMbps) {
        mutableFloatStateOf((snapshot.qos.globalDownloadLimitMbps ?: 30).toFloat())
    }
    var qosUp by remember(snapshot.qos.globalUploadLimitMbps) {
        mutableFloatStateOf((snapshot.qos.globalUploadLimitMbps ?: 4).toFloat())
    }
    var showDiagnostics by remember { mutableStateOf(false) }
    var confirmReboot by remember { mutableStateOf(false) }
    var confirmLogout by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = AppColors.Emerald,
        unfocusedBorderColor = AppColors.Border,
        focusedTextColor = AppColors.TextPrimary,
        unfocusedTextColor = AppColors.TextPrimary,
        focusedContainerColor = AppColors.SurfaceVariant,
        unfocusedContainerColor = AppColors.SurfaceVariant
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "الحماية والتحكم المتقدم",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = AppColors.TextPrimary
        )

        // Adult content protection via Family DNS
        GlassCard(
            borderColor = if (snapshot.dns.isAdultProtectionEnabled) AppColors.Emerald.copy(alpha = 0.45f) else AppColors.Border
        ) {
            SectionHeader(
                title = "حجب المواقع الإباحية (Family DNS)",
                subtitle = "يطبق على كل أجهزة البيت تلقائياً بدون برامج إضافية",
                trailing = {
                    StatusPill(
                        text = if (snapshot.dns.isAdultProtectionEnabled) "محمي" else "مفتوح",
                        color = if (snapshot.dns.isAdultProtectionEnabled) AppColors.Emerald else AppColors.Amber,
                        backgroundColor = if (snapshot.dns.isAdultProtectionEnabled) AppColors.EmeraldSoft else AppColors.AmberSoft
                    )
                }
            )
            Spacer(Modifier.height(12.dp))

            DnsPreset.entries.forEach { preset ->
                val active = snapshot.dns.activePreset == preset
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) AppColors.EmeraldSoft else AppColors.SurfaceVariant)
                        .clickable(enabled = !isRefreshing) { onApplyDnsPreset(preset) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (preset.blocksAdultContent) Icons.Rounded.Shield else Icons.Rounded.Dns,
                        contentDescription = null,
                        tint = if (active) AppColors.Emerald else AppColors.Cyan,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = preset.titleAr,
                            color = AppColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = preset.subtitleAr,
                            color = AppColors.TextSecondary,
                            fontSize = 11.sp
                        )
                        if (preset.primary.isNotBlank()) {
                            Text(
                                text = "${preset.primary}  /  ${preset.secondary}",
                                color = AppColors.TextMuted,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                    if (active) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = "مفعّل", tint = AppColors.Emerald)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = AppColors.Border)
            Spacer(Modifier.height(10.dp))

            Text("DNS مخصص (Custom)", color = AppColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = customPrimary,
                    onValueChange = { customPrimary = it },
                    label = { Text("Primary") },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = customSecondary,
                    onValueChange = { customSecondary = it },
                    label = { Text("Secondary") },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { onApplyCustomDns(DnsConfig(customPrimary.trim(), customSecondary.trim(), true)) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AppColors.Cyan)
            ) {
                Text("تطبيق DNS المخصص", fontWeight = FontWeight.SemiBold)
            }
        }

        // URL / Domain Blocklist
        GlassCard {
            SectionHeader(
                title = "حظر مواقع محددة (URL Filter)",
                subtitle = "أضف أي موقع لمنع فتحه على الشبكة"
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = domainInput,
                    onValueChange = { domainInput = it },
                    placeholder = { Text("مثال: tiktok.com", color = AppColors.TextMuted) },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        onAddDomain(domainInput)
                        domainInput = ""
                    },
                    enabled = domainInput.isNotBlank() && !isRefreshing,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Emerald, contentColor = Color(0xFF042F22))
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "إضافة")
                }
            }
            Spacer(Modifier.height(10.dp))
            if (snapshot.blockedDomains.isEmpty()) {
                Text("لا توجد مواقع محظورة يدوياً حالياً.", color = AppColors.TextMuted, fontSize = 12.sp)
            } else {
                snapshot.blockedDomains.forEach { domain ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(AppColors.SurfaceVariant)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(domain, color = AppColors.TextPrimary, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                        IconButton(onClick = { onRemoveDomain(domain) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "حذف", tint = AppColors.Danger, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Global Speed Control / QoS
        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Speed, contentDescription = null, tint = AppColors.Cyan)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("إدارة السرعة العامة (QoS)", color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("تحديد سقف سرعة للشبكة بالكامل", color = AppColors.TextSecondary, fontSize = 11.sp)
                    }
                }
                Switch(
                    checked = qosEnabled,
                    onCheckedChange = { qosEnabled = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = AppColors.Emerald)
                )
            }

            if (qosEnabled) {
                Spacer(Modifier.height(10.dp))
                Text("سقف التحميل: ${qosDown.roundToInt()} Mbps", color = AppColors.TextPrimary, fontSize = 12.sp)
                Slider(
                    value = qosDown,
                    onValueChange = { qosDown = it },
                    valueRange = 2f..100f,
                    colors = SliderDefaults.colors(thumbColor = AppColors.Emerald, activeTrackColor = AppColors.Emerald)
                )
                Text("سقف الرفع: ${qosUp.roundToInt()} Mbps", color = AppColors.TextPrimary, fontSize = 12.sp)
                Slider(
                    value = qosUp,
                    onValueChange = { qosUp = it },
                    valueRange = 1f..30f,
                    colors = SliderDefaults.colors(thumbColor = AppColors.Cyan, activeTrackColor = AppColors.Cyan)
                )
            }

            Spacer(Modifier.height(6.dp))
            Button(
                onClick = {
                    onUpdateQos(
                        QosConfig(
                            enabled = qosEnabled,
                            globalDownloadLimitMbps = qosDown.roundToInt(),
                            globalUploadLimitMbps = qosUp.roundToInt()
                        )
                    )
                },
                enabled = !isRefreshing,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Cyan, contentColor = Color(0xFF06253A))
            ) {
                Text("حفظ إعدادات QoS", fontWeight = FontWeight.Bold)
            }
        }

        // Honest note about per-device GB quotas
        GlassCard(containerColor = AppColors.AmberSoft, borderColor = AppColors.Amber.copy(alpha = 0.4f)) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = AppColors.Amber, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = "عن تحديد حجم التحميل (الجيجات / Quota) لكل جهاز",
                        color = Color(0xFFFDE68A),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = snapshot.capabilities.noteAr + "\nلعمل كوتا تلقائية بالـ GB لكل جهاز (مثلاً 10 جيجا فقط)، ستحتاج راوتر يدعم OpenWrt أو MikroTik أو جهاز وسيط مثل Raspberry Pi.",
                        color = Color(0xFFFEF3C7),
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        }

        // Router Tools & Account
        GlassCard {
            SectionHeader(title = "أدوات الراوتر والحساب")
            Spacer(Modifier.height(10.dp))

            ToolRow(Icons.Rounded.OpenInBrowser, "فتح صفحة الراوتر الرسمية (WebView)", AppColors.Cyan, onOpenWebView)
            HorizontalDivider(color = AppColors.Border, modifier = Modifier.padding(vertical = 4.dp))
            ToolRow(Icons.Rounded.BugReport, "فحص التوافق وسجل التشخيص", AppColors.Amber) { showDiagnostics = true }
            HorizontalDivider(color = AppColors.Border, modifier = Modifier.padding(vertical = 4.dp))
            ToolRow(Icons.Rounded.RestartAlt, "إعادة تشغيل الراوتر (Reboot)", AppColors.Danger) { confirmReboot = true }
            HorizontalDivider(color = AppColors.Border, modifier = Modifier.padding(vertical = 4.dp))
            ToolRow(Icons.AutoMirrored.Rounded.Logout, "تسجيل الخروج / تغيير الراوتر", AppColors.TextSecondary) { confirmLogout = true }
        }
    }

    if (showDiagnostics) {
        DiagnosticsDialog(
            entries = diagnostics,
            modelName = snapshot.info.modelName,
            onCopy = { _ ->
                onCopyMessage("تم نسخ سجل التشخيص")
            },
            onDismiss = { showDiagnostics = false }
        )
    }

    if (confirmReboot) {
        ConfirmActionDialog(
            title = "إعادة تشغيل الراوتر؟",
            message = "سيتم إعادة تشغيل الراوتر وانقطاع الإنترنت لمدة دقيقة تقريباً.",
            confirmLabel = "إعادة التشغيل",
            isDanger = true,
            onConfirm = {
                confirmReboot = false
                onReboot()
            },
            onDismiss = { confirmReboot = false }
        )
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            containerColor = AppColors.SurfaceElevated,
            title = { Text("تسجيل الخروج", color = AppColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("تحب تمسح كلمة المرور المحفوظة على الهاتف كمان ولا تحتفظ بيها؟", color = AppColors.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmLogout = false
                        onLogout(false)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Emerald, contentColor = Color(0xFF042F22))
                ) {
                    Text("خروج مع الاحتفاظ")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    confirmLogout = false
                    onLogout(true)
                }) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = AppColors.Danger, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("خروج ومسح البيانات", color = AppColors.Danger)
                }
            }
        )
    }
}

@Composable
private fun ToolRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(label, color = AppColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun DiagnosticsDialog(
    entries: List<DiagnosticEntry>,
    modelName: String,
    onCopy: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val rawText = remember(entries) {
        buildString {
            appendLine("Model: $modelName")
            entries.forEach { e ->
                appendLine("[${e.timestamp}] ${e.method} ${e.path} -> ${e.statusCode ?: "-"} (${e.summary})")
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.SurfaceElevated,
        title = { Text("سجل التشخيص (بدون كلمات سر)", color = AppColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (entries.isEmpty()) {
                    Text("لا توجد طلبات مسجلة بعد.", color = AppColors.TextSecondary)
                } else {
                    entries.reversed().forEach { e ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(AppColors.Surface)
                                .padding(8.dp)
                        ) {
                            Text(
                                text = "${e.timestamp} • ${e.method} (${e.statusCode ?: "ERR"})",
                                color = if (e.statusCode == 200) AppColors.Emerald else AppColors.Amber,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(e.path, color = AppColors.TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                            Text(e.summary, color = AppColors.TextPrimary, fontSize = 11.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                clipboard.setText(AnnotatedString(rawText))
                onCopy(rawText)
            }) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = AppColors.Cyan, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("نسخ السجل", color = AppColors.Cyan)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق", color = AppColors.TextSecondary)
            }
        }
    )
}
