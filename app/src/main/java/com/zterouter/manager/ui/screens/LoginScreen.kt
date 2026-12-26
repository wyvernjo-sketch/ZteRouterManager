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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zterouter.manager.data.model.FirmwareProfile
import com.zterouter.manager.ui.RouterUiState
import com.zterouter.manager.ui.components.GlassCard
import com.zterouter.manager.ui.theme.AppColors

@Composable
fun LoginScreen(
    state: RouterUiState,
    onCredentialsChange: (String, String, String, FirmwareProfile) -> Unit,
    onRememberChange: (Boolean) -> Unit,
    onConnect: () -> Unit,
    onStartDemo: () -> Unit,
    onOpenWebView: () -> Unit
) {
    val creds = state.credentials
    var passwordVisible by remember { mutableStateOf(false) }

    val selectableProfiles = listOf(
        FirmwareProfile.AUTO,
        FirmwareProfile.ZTE_LUA,
        FirmwareProfile.ZTE_GCH
    )

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = AppColors.Emerald,
        unfocusedBorderColor = AppColors.Border,
        focusedTextColor = AppColors.TextPrimary,
        unfocusedTextColor = AppColors.TextPrimary,
        focusedLabelColor = AppColors.Emerald,
        unfocusedLabelColor = AppColors.TextSecondary,
        cursorColor = AppColors.Emerald,
        focusedContainerColor = AppColors.SurfaceVariant,
        unfocusedContainerColor = AppColors.SurfaceVariant
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(AppColors.Emerald.copy(alpha = 0.25f), AppColors.Cyan.copy(alpha = 0.25f))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Router,
                contentDescription = null,
                tint = AppColors.Emerald,
                modifier = Modifier.size(38.dp)
            )
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = "تحكم كامل في راوتر البيت",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = AppColors.TextPrimary
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "مخصص لراوترات ZTE (مثل H188A / H168N / H108N)",
            style = MaterialTheme.typography.bodyMedium,
            color = AppColors.TextSecondary
        )

        Spacer(Modifier.height(24.dp))

        GlassCard {
            Text(
                text = "بيانات الدخول للراوتر",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = AppColors.TextPrimary
            )
            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = creds.host,
                onValueChange = { onCredentialsChange(it, creds.username, creds.password, creds.profile) },
                label = { Text("عنوان الراوتر (IP)") },
                leadingIcon = { Icon(Icons.Rounded.Router, contentDescription = null, tint = AppColors.Cyan) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = creds.username,
                onValueChange = { onCredentialsChange(creds.host, it, creds.password, creds.profile) },
                label = { Text("اسم المستخدم") },
                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, tint = AppColors.Cyan) },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = creds.password,
                onValueChange = { onCredentialsChange(creds.host, creds.username, it, creds.profile) },
                label = { Text("كلمة المرور (Admin Password)") },
                leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = AppColors.Cyan) },
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "إظهار/إخفاء",
                            tint = AppColors.TextSecondary
                        )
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
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onRememberChange(!state.rememberPassword) }
            ) {
                Checkbox(
                    checked = state.rememberPassword,
                    onCheckedChange = onRememberChange,
                    colors = CheckboxDefaults.colors(checkedColor = AppColors.Emerald)
                )
                Text(
                    text = "حفظ بيانات الدخول مشفّرة على الهاتف (Android Keystore)",
                    color = AppColors.TextSecondary,
                    fontSize = 13.sp
                )
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = "نوع سوفتوير ZTE",
                color = AppColors.TextPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(6.dp))

            selectableProfiles.forEach { profile ->
                val selected = creds.profile == profile || (creds.profile == FirmwareProfile.DEMO && profile == FirmwareProfile.AUTO)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) AppColors.EmeraldSoft else Color.Transparent)
                        .clickable { onCredentialsChange(creds.host, creds.username, creds.password, profile) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = selected,
                        onClick = { onCredentialsChange(creds.host, creds.username, creds.password, profile) },
                        colors = RadioButtonDefaults.colors(selectedColor = AppColors.Emerald)
                    )
                    Column {
                        Text(
                            text = profile.labelAr,
                            color = AppColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = profile.descriptionAr,
                            color = AppColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            if (!state.errorMessage.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(AppColors.DangerSoft)
                        .padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = AppColors.Danger,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = state.errorMessage,
                        color = Color(0xFFFCA5A5),
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = onConnect,
                enabled = !state.isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AppColors.Emerald,
                    contentColor = Color(0xFF042F22)
                )
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                        color = Color(0xFF042F22)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("جاري الاتصال...", fontWeight = FontWeight.Bold)
                } else {
                    Text("دخول للراوتر", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        OutlinedButton(
            onClick = onStartDemo,
            enabled = !state.isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = AppColors.Amber)
        ) {
            Icon(Icons.Rounded.Science, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("تجربة الوضع التجريبي (Demo Mode)", fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(8.dp))

        TextButton(onClick = onOpenWebView) {
            Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp), tint = AppColors.Cyan)
            Spacer(Modifier.width(6.dp))
            Text("فتح صفحة الراوتر الرسمية مباشرة", color = AppColors.Cyan, fontSize = 13.sp)
        }

        Spacer(Modifier.height(12.dp))

        GlassCard(
            containerColor = AppColors.SurfaceVariant.copy(alpha = 0.6f),
            borderColor = AppColors.Border
        ) {
            Text(
                text = "نصيحة قبل الاتصال:",
                color = AppColors.Cyan,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "• تأكد إنك متصل بواي فاي البيت (وليس باقة الموبايل).\n• اقفل صفحة الراوتر من المتصفح لأن راوترات ZTE بتسمح بجلسة تحكم واحدة في نفس الوقت.\n• الباسوورد الافتراضي موجود على الاستيكر في ظهر الراوتر.",
                color = AppColors.TextSecondary,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
        }
    }
}
