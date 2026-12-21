package com.habib.kestirimcibakim.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.habib.kestirimcibakim.R
import com.habib.kestirimcibakim.ui.theme.*
import com.habib.kestirimcibakim.ui.viewmodel.MainViewModel

@Composable
fun LoginScreen(
    viewModel: MainViewModel,
    onSaveServerUrl: (String) -> Unit = { viewModel.updateServerUrl(it) },
    onLoginSuccess: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    var username by remember { mutableStateOf("admin") }
    var password by remember { mutableStateOf("admin123") }
    var phone by remember { mutableStateOf("+90 555 123 4567") }
    var serverUrlText by remember(state.currentServerUrl) { mutableStateOf(state.currentServerUrl) }
    var isLoading by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Logo / Kalp Ritmi İkonu
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFF0E172A))
                    .border(1.5.dp, Color(0x6638BDF8), RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                    contentDescription = "Kestirimci Bakım Logosu",
                    modifier = Modifier.size(68.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Kestirimci Bakım Sistemi",
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = TextMain
            )

            Text(
                text = "Rol Tabanlı Giriş & Yetki Kontrolü",
                fontSize = 12.5.sp,
                color = TextMuted
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Form Kartı
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CardDark),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Hızlı Rol Seçimi (Hocanın yanında kolay test için)
                    Text(
                        text = "🎭 Hızlı Hesap Seçimi (Test / Demo):",
                        color = Color(0xFF38BDF8),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RoleDemoChip(
                            modifier = Modifier.weight(1f),
                            label = "👑 Yönetici",
                            sub = "Tam Yetki",
                            isSelected = username == "admin",
                            activeColor = AccentGreen,
                            onClick = {
                                username = "admin"
                                password = "admin123"
                                phone = "+90 555 123 4567"
                            }
                        )
                        RoleDemoChip(
                            modifier = Modifier.weight(1f),
                            label = "🎖️ Baş Usta",
                            sub = "Kalibrasyon",
                            isSelected = username == "ahmet_usta",
                            activeColor = AccentPurple,
                            onClick = {
                                username = "ahmet_usta"
                                password = "usta123"
                                phone = "+90 555 234 5678"
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RoleDemoChip(
                            modifier = Modifier.weight(1f),
                            label = "🔧 Usta",
                            sub = "Sadece İzler",
                            isSelected = username == "mehmet_usta",
                            activeColor = AccentAmber,
                            onClick = {
                                username = "mehmet_usta"
                                password = "usta123"
                                phone = "+90 555 345 6789"
                            }
                        )
                        RoleDemoChip(
                            modifier = Modifier.weight(1f),
                            label = "👷 Kalfa",
                            sub = "Sadece İzler",
                            isSelected = username == "ali_kalfa",
                            activeColor = Color(0xFF94A3B8),
                            onClick = {
                                username = "ali_kalfa"
                                password = "kalfa123"
                                phone = "+90 555 456 7890"
                            }
                        )
                    }

                    HorizontalDivider(color = Color(0x3394A3B8), thickness = 1.dp)

                    // Kullanıcı Adı
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Kullanıcı Adı") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = AccentBlue) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AccentBlue,
                            unfocusedBorderColor = CardBorder,
                            focusedTextColor = TextMain,
                            unfocusedTextColor = TextMain,
                            focusedLabelColor = AccentBlue,
                            unfocusedLabelColor = TextMuted
                        )
                    )

                    // Şifre
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Şifre") },
                        visualTransformation = PasswordVisualTransformation(),
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = AccentBlue) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AccentBlue,
                            unfocusedBorderColor = CardBorder,
                            focusedTextColor = TextMain,
                            unfocusedTextColor = TextMain,
                            focusedLabelColor = AccentBlue,
                            unfocusedLabelColor = TextMuted
                        )
                    )

                    // SMS Bildirim Numarası
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("SMS Bildirim Telefon No") },
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, tint = AccentGreen) },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AccentGreen,
                            unfocusedBorderColor = CardBorder,
                            focusedTextColor = TextMain,
                            unfocusedTextColor = TextMain,
                            focusedLabelColor = AccentGreen,
                            unfocusedLabelColor = TextMuted
                        )
                    )

                    // Sunucu Adresi (Wi-Fi / Hotspot IP)
                    OutlinedTextField(
                        value = serverUrlText,
                        onValueChange = { serverUrlText = it },
                        label = {
                            Text(
                                if (state.isServerConnected) "Sunucu Wi-Fi Adresi (🟢 Bağlı)"
                                else "Sunucu Wi-Fi Adresi (🔴 Bağlanıyor...)"
                            )
                        },
                        placeholder = { Text("http://192.168.x.x:3000/") },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Wifi,
                                contentDescription = null,
                                tint = if (state.isServerConnected) AccentGreen else AccentAmber
                            )
                        },
                        trailingIcon = {
                            TextButton(onClick = { onSaveServerUrl(serverUrlText) }) {
                                Text("Bağlan", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AccentBlue)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = if (state.isServerConnected) AccentGreen else AccentBlue,
                            unfocusedBorderColor = CardBorder,
                            focusedTextColor = TextMain,
                            unfocusedTextColor = TextMain,
                            focusedLabelColor = if (state.isServerConnected) AccentGreen else AccentAmber,
                            unfocusedLabelColor = TextMuted
                        )
                    )

                    // Bilgilendirme Rozeti
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x2638BDF8))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "ℹ️ Yetki Kuralı: Kalibrasyonu sadece Yönetici ve Baş Usta yapabilir. Usta ve Kalfa sadece sistemi izler. Anomali durumunda ise herkese SMS/bildirim gider.",
                            color = AccentBlue,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Giriş Butonu
                    Button(
                        onClick = {
                            if (username.isNotBlank() && password.isNotBlank()) {
                                if (serverUrlText.trim() != state.currentServerUrl) {
                                    onSaveServerUrl(serverUrlText)
                                }
                                isLoading = true
                                viewModel.login(username, password, phone) { success ->
                                    isLoading = false
                                    if (success) {
                                        onLoginSuccess()
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        enabled = !isLoading,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB))
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                        } else {
                            Text(
                                text = "Sisteme Giriş Yap",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoleDemoChip(
    modifier: Modifier = Modifier,
    label: String,
    sub: String,
    isSelected: Boolean,
    activeColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (isSelected) activeColor.copy(alpha = 0.2f) else Color(0xFF0F172A))
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) activeColor else CardBorder,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable { onClick() }
            .padding(vertical = 8.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) activeColor else TextMain
            )
            Text(
                text = sub,
                fontSize = 9.5.sp,
                color = if (isSelected) activeColor.copy(alpha = 0.8f) else TextMuted
            )
        }
    }
}
