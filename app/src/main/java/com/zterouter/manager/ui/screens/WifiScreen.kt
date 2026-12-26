package com.zterouter.manager.ui.screens

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.zterouter.manager.data.model.RouterSnapshot
import com.zterouter.manager.data.model.WifiBandConfig
import com.zterouter.manager.ui.components.ConfirmActionDialog
import com.zterouter.manager.ui.components.DemoBanner
import com.zterouter.manager.ui.components.GlassCard
import com.zterouter.manager.ui.theme.AppColors
import com.zterouter.manager.util.NetworkUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WifiScreen(
    snapshot: RouterSnapshot,
    isRefreshing: Boolean,
    onSaveBand: (WifiBandConfig) -> Unit,
    onCopyMessage: (String) -> Unit,
    onSwitchToReal: () -> Unit
) {
    val bands = snapshot.wifiBands
    val clipboard = LocalClipboardManager.current

    if (bands.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassCard {
                Text(
                    text = "لم نتمكن من قراءة إعدادات الواي فاي من هذا الموديل",
                    color = AppColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "اضغط على 'تحديث' من الرئيسية أو افتح صفحة الراوتر الرسمية داخل التطبيق.",
                    color = AppColors.TextSecondary,
                    fontSize = 13.sp
                )
            }
        }
        return
    }

    var selectedIdx by remember { mutableIntStateOf(0) }
    val safeIdx = selectedIdx.coerceIn(0, bands.lastIndex)
    val band = bands[safeIdx]

    var enabled by remember(band.id, band.enabled) { mutableStateOf(band.enabled) }
    var ssid by remember(band.id, band.ssid) { mutableStateOf(band.ssid) }
    var password by remember(band.id, band.password) { mutableStateOf(band.password) }
    var hidden by remember(band.id, band.hidden) { mutableStateOf(band.hidden) }
    var channel by remember(band.id, band.channel) { mutableStateOf(band.channel) }
    var security by remember(band.id, band.securityMode) { mutableStateOf(band.securityMode) }
    var passwordVisible by remember { mutableStateOf(false) }
    var channelExpanded by remember { mutableStateOf(false) }
    var securityExpanded by remember { mutableStateOf(false) }
    var confirmSave by remember { mutableStateOf(false) }
    var showQrDialog by remember { mutableStateOf(false) }

    LaunchedEffect(bands) {
        if (selectedIdx > bands.lastIndex) selectedIdx = 0
    }

    val score = NetworkUtils.passwordStrengthScore(password)
    val strengthColor = when (score) {
        0, 1 -> AppColors.Danger
        2 -> AppColors.Amber
        else -> AppColors.Emerald
    }

    val channelOptions = if (band.bandLabel.contains("5")) {
        listOf("Auto", "36", "40", "44", "48", "149", "153", "157", "161")
    } else {
        listOf("Auto", "1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11")
    }
    val securityOptions = listOf("WPA2-PSK", "WPA/WPA2-PSK", "WPA3-SAE")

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
            text = "إعدادات الواي فاي",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = AppColors.TextPrimary
        )

        if (snapshot.info.isDemo) {
            DemoBanner(onSwitchToReal = onSwitchToReal)
        }

        // Band selector chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            bands.forEachIndexed { idx, item ->
                val selected = idx == safeIdx
                FilterChip(
                    selected = selected,
                    onClick = { selectedIdx = idx },
                    leadingIcon = { Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(item.bandLabel, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AppColors.EmeraldSoft,
                        selectedLabelColor = AppColors.Emerald,
                        selectedLeadingIconColor = AppColors.Emerald,
                        containerColor = AppColors.Surface,
                        labelColor = AppColors.TextSecondary
                    )
                )
            }
        }

        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "تشغيل شبكة ${band.bandLabel}",
                        color = AppColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = if (enabled) "الشبكة تعمل حالياً" else "الشبكة مطفأة",
                        color = AppColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = { enabled = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = AppColors.Emerald)
                )
            }

            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = ssid,
                onValueChange = { ssid = it },
                label = { Text("اسم الشبكة (SSID)") },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("باسوورد الواي فاي") },
                trailingIcon = {
                    Row {
                        IconButton(onClick = {
                            clipboard.setText(AnnotatedString(password))
                            onCopyMessage("تم نسخ باسوورد الواي فاي")
                        }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "نسخ", tint = AppColors.Cyan, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "إظهار",
                                tint = AppColors.TextSecondary
                            )
                        }
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "قوة الباسوورد: ${NetworkUtils.passwordStrengthLabelAr(score)}",
                    color = strengthColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(onClick = {
                    password = NetworkUtils.generateStrongPassword(14)
                    passwordVisible = true
                }) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = AppColors.Cyan)
                    Spacer(Modifier.width(4.dp))
                    Text("توليد قوي", color = AppColors.Cyan, fontSize = 12.sp)
                }
            }

            LinearProgressIndicator(
                progress = { score / 4f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = strengthColor,
                trackColor = AppColors.SurfaceVariant
            )

            Spacer(Modifier.height(14.dp))

            // Hide SSID row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (hidden) AppColors.AmberSoft else AppColors.SurfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "إخفاء الشبكة (Hide SSID)",
                        color = AppColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = if (hidden) "الشبكة مخفية ولن تظهر في البحث" else "الشبكة ظاهرة لكل الأجهزة القريبة",
                        color = AppColors.TextSecondary,
                        fontSize = 11.sp
                    )
                }
                Switch(
                    checked = hidden,
                    onCheckedChange = { hidden = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = AppColors.Amber)
                )
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(
                    expanded = securityExpanded,
                    onExpandedChange = { securityExpanded = !securityExpanded },
                    modifier = Modifier.weight(1f)
                ) {
                    OutlinedTextField(
                        value = security,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("التشفير") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(securityExpanded) },
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = securityExpanded,
                        onDismissRequest = { securityExpanded = false }
                    ) {
                        securityOptions.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(opt) },
                                onClick = {
                                    security = opt
                                    securityExpanded = false
                                }
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = channelExpanded,
                    onExpandedChange = { channelExpanded = !channelExpanded },
                    modifier = Modifier.weight(0.8f)
                ) {
                    OutlinedTextField(
                        value = channel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("القناة") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(channelExpanded) },
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = channelExpanded,
                        onDismissRequest = { channelExpanded = false }
                    ) {
                        channelOptions.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(opt) },
                                onClick = {
                                    channel = opt
                                    channelExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { showQrDialog = true },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AppColors.Cyan)
                ) {
                    Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("QR للشبكة", fontWeight = FontWeight.SemiBold)
                }

                Button(
                    onClick = { confirmSave = true },
                    enabled = !isRefreshing && ssid.isNotBlank() && password.length >= 8,
                    modifier = Modifier.weight(1.2f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppColors.Emerald,
                        contentColor = Color(0xFF042F22)
                    )
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("حفظ التعديلات", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (confirmSave) {
        ConfirmActionDialog(
            title = "تطبيق إعدادات ${band.bandLabel}؟",
            message = "لو غيرت الاسم أو الباسوورد أو أخفيت الشبكة، الأجهزة المتصلة هتحتاج تعيد الاتصال بالبيانات الجديدة.",
            confirmLabel = "تطبيق وحفظ",
            onConfirm = {
                confirmSave = false
                onSaveBand(
                    band.copy(
                        enabled = enabled,
                        ssid = ssid.trim(),
                        password = password,
                        hidden = hidden,
                        securityMode = security,
                        channel = channel
                    )
                )
            },
            onDismiss = { confirmSave = false }
        )
    }

    if (showQrDialog) {
        WifiQrDialog(
            ssid = ssid,
            password = password,
            hidden = hidden,
            security = security,
            onDismiss = { showQrDialog = false }
        )
    }
}

@Composable
private fun WifiQrDialog(
    ssid: String,
    password: String,
    hidden: Boolean,
    security: String,
    onDismiss: () -> Unit
) {
    val qrBitmap = remember(ssid, password, hidden, security) {
        generateQrBitmap(NetworkUtils.buildWifiQrPayload(ssid, password, hidden, security), 512)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.SurfaceElevated,
        title = {
            Text("مشاركة الواي فاي بـ QR", color = AppColors.TextPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (qrBitmap != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White)
                            .padding(12.dp)
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "Wi-Fi QR Code",
                            modifier = Modifier.size(200.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(ssid, color = AppColors.TextPrimary, fontWeight = FontWeight.Bold)
                Text(
                    text = if (hidden) "شبكة مخفية (سيعمل المسح من الكاميرا/إعدادات الواي فاي)" else "امسح الكود من أي موبايل للاتصال فوراً",
                    color = AppColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق", color = AppColors.Emerald, fontWeight = FontWeight.Bold)
            }
        }
    )
}

private fun generateQrBitmap(content: String, sizePx: Int): Bitmap? {
    return runCatching {
        val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        for (x in 0 until sizePx) {
            for (y in 0 until sizePx) {
                bmp.setPixel(x, y, if (bitMatrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE)
            }
        }
        bmp
    }.getOrNull()
}
