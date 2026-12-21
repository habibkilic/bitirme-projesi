package com.habib.kestirimcibakim.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.habib.kestirimcibakim.data.model.AlarmItem
import com.habib.kestirimcibakim.data.model.UserItem
import com.habib.kestirimcibakim.ui.components.MetricCard
import com.habib.kestirimcibakim.ui.components.MiniTelemetryChart
import com.habib.kestirimcibakim.ui.theme.*
import com.habib.kestirimcibakim.ui.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel = viewModel(),
    onSaveServerUrl: (String) -> Unit = { viewModel.updateServerUrl(it) },
    onSendTestNotification: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showUserManagementDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.toastMessage) {
        state.toastMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearToast()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Kestirimci Bakım",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextMain
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Text(
                                text = state.userFullName ?: state.loggedInUser ?: "Kullanıcı",
                                fontSize = 11.sp,
                                color = TextMuted
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            RoleBadge(role = state.userRole, title = state.userRoleTitle)
                        }
                    }
                },
                actions = {
                    // Yönetici ise Personel Yönetim Butonu
                    if (state.canManageRoles) {
                        IconButton(onClick = {
                            viewModel.loadUsers()
                            showUserManagementDialog = true
                        }) {
                            Icon(
                                imageVector = Icons.Default.SupervisorAccount,
                                contentDescription = "Personel & Rol Yönetimi",
                                tint = AccentAmber
                            )
                        }
                    }

                    // Sunucu Bağlantı Rozeti
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (state.isServerConnected) Color(0x2622C55E) else Color(0x33EF4444))
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(
                                        if (state.isServerConnected) AccentGreen else AccentRed,
                                        CircleShape
                                    )
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            val isUsbMode = state.currentServerUrl.contains("localhost") || state.currentServerUrl.contains("127.0.0.1")
                            Text(
                                text = if (state.isServerConnected) (if (isUsbMode) "USB" else "Wi-Fi") else "Yok",
                                color = if (state.isServerConnected) AccentGreen else AccentRed,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    // ESP32 Akış Durum Rozeti
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (state.isDeviceStreaming) Color(0x2622C55E) else Color(0x26F59E0B))
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(
                                        if (state.isDeviceStreaming) AccentGreen else AccentAmber,
                                        CircleShape
                                    )
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (state.isDeviceStreaming) "ESP32" else "ESP32 Bekleniyor",
                                color = if (state.isDeviceStreaming) AccentGreen else AccentAmber,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    IconButton(onClick = {
                        onSendTestNotification()
                        Toast.makeText(context, "Test bildirimi iletildi!", Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = "Test Bildirimi",
                            tint = AccentBlue
                        )
                    }

                    IconButton(onClick = { showSettingsDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Ayarlar",
                            tint = TextMuted
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BgDark)
            )
        },
        containerColor = BgDark
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Sistem Durum Şeridi
            item {
                SystemStateBanner(systemState = state.systemState)
            }

            // 1.1 Yetki & Rol Bilgilendirme Şeridi
            item {
                RolePermissionCard(
                    role = state.userRole,
                    roleTitle = state.userRoleTitle,
                    canCalibrate = state.canCalibrate,
                    canManageRoles = state.canManageRoles
                )
            }

            // 1.2 Anomali 1 Dakika Geri Sayım & SMS Bildirim Şeridi
            if (state.anomalyActive) {
                item {
                    val rem = (60 - state.anomalyDurationSeconds).coerceAtLeast(0)
                    val isSmsSent = state.anomalySmsSent
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSmsSent) Color(0x33EF4444) else Color(0x26F59E0B))
                            .border(1.dp, if (isSmsSent) AccentRed else AccentAmber, RoundedCornerShape(12.dp))
                            .padding(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = if (isSmsSent) "📩" else "⏳", fontSize = 22.sp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (isSmsSent) "ACİL DURUM SMS'İ GÖNDERİLDİ!" else "Anomali Süresi: ${state.anomalyDurationSeconds} sn / 60 sn",
                                    color = if (isSmsSent) AccentRed else AccentAmber,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (isSmsSent)
                                        "Anomali 1 dakikadır kesintisiz devam ettiği için tüm personele ve kayıtlı telefonlara acil durum SMS'i başarıyla iletildi!"
                                    else
                                        "Anomali kesintisiz 1 dakika (kalan $rem sn) devam ederse kayıtlı telefonlara otomatik SMS gönderilecektir.",
                                    color = if (isSmsSent) Color(0xFFFCA5A5) else Color(0xFFFDE68A),
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }
                }
            }

            // 1.3 Sunucuya Bağlanamıyorsa
            if (!state.isServerConnected) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x33EF4444))
                            .border(1.dp, Color(0x80EF4444), RoundedCornerShape(12.dp))
                            .padding(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = "❌", fontSize = 20.sp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Sunucuya Bağlanılamıyor",
                                    color = AccentRed,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Bilgisayarın telefonunuzun Hotspot ağına bağlı olduğundan ve Ayarlar'daki Sunucu IP adresinin (${state.currentServerUrl}) doğru olduğundan emin olun.",
                                    color = Color(0xFFFCA5A5),
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }
                }
            }
            // 1.4 Sunucu Bağlı ama ESP32 Akışı Yoksa
            else if (!state.isDeviceStreaming) {
                item {
                    val ago = state.lastSeenSecondsAgo?.let { "$it sn önce" } ?: "henüz sinyal yok"
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x26F59E0B))
                            .border(1.dp, Color(0x66F59E0B), RoundedCornerShape(12.dp))
                            .padding(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = "📡", fontSize = 20.sp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Telefon Sunucuya Bağlı - ESP32 Cihazı Bekleniyor",
                                    color = AccentAmber,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Telefonunuz sunucuya bağlı. Canlı veri görmek için ESP32 cihazının enerjisinin ve Wi-Fi bağlantısının açık olduğundan emin olun. Aşağıda son kaydedilen veriler gösterilmektedir ($ago).",
                                    color = Color(0xFFFDE68A),
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }
                }
            }

            // 2. Metrik Kartları
            item {
                val cur = state.latestTelemetry
                val base = state.baseline
                val isFrozen = !state.isDeviceStreaming
                val isCalib = state.systemState == "CALIBRATING"

                val tempVal = cur?.effectiveTemp ?: 0f
                val vibVal = cur?.effectiveVib ?: 0f
                val soundVal = cur?.effectiveSound ?: 0f

                val tempRangeTxt = if (base?.lowerTemp != null && base.upperTemp != null)
                    String.format("%.1f – %.1f °C", base.lowerTemp, base.upperTemp) else null
                val vibRangeTxt = if (base?.lowerVib != null && base.upperVib != null)
                    String.format("%.2f – %.2f m/s²", base.lowerVib, base.upperVib) else null
                val soundRangeTxt = if (base?.lowerSound != null && base.upperSound != null)
                    String.format("%.1f – %.1f dB", base.lowerSound, base.upperSound) else null

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetricCard(
                        modifier = Modifier.fillMaxWidth(),
                        title = "DS18B20 Sıcaklık",
                        icon = "🌡️",
                        value = String.format("%.1f °C", tempVal),
                        valueColor = AccentBlue,
                        zScore = cur?.zTemp,
                        isFrozen = isFrozen,
                        normalRangeText = tempRangeTxt,
                        isCalibrating = isCalib,
                        isRangeExceeded = base?.upperTemp != null && tempVal > base.upperTemp
                    )

                    MetricCard(
                        modifier = Modifier.fillMaxWidth(),
                        title = "MPU-6050 Vektörel İvme",
                        icon = "📳",
                        value = String.format("%.2f m/s²", vibVal),
                        valueColor = AccentPurple,
                        zScore = cur?.zVib,
                        isFrozen = isFrozen,
                        normalRangeText = vibRangeTxt,
                        isCalibrating = isCalib,
                        isRangeExceeded = base?.upperVib != null && vibVal > base.upperVib
                    )

                    MetricCard(
                        modifier = Modifier.fillMaxWidth(),
                        title = "MAX4466 Akustik Ses",
                        icon = "🔊",
                        value = String.format("%.1f dB", soundVal),
                        valueColor = AccentAmber,
                        zScore = cur?.zSound,
                        isFrozen = isFrozen,
                        normalRangeText = soundRangeTxt,
                        isCalibrating = isCalib,
                        isRangeExceeded = base?.upperSound != null && soundVal > base.upperSound
                    )
                }
            }

            // 3. Canlı Grafik
            item {
                MiniTelemetryChart(
                    modifier = Modifier.fillMaxWidth(),
                    history = state.historyList,
                    baseline = state.baseline,
                    isCalibrating = state.systemState == "CALIBRATING"
                )
            }

            // 4. Aksiyon Butonları (Rol Tabanlı Yetki Korumalı)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (state.canCalibrate) {
                            // Yetkili: Yönetici veya Baş Usta
                            Button(
                                onClick = { viewModel.recalibrate() },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = "Kalibrasyon", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = { viewModel.resetAlarm() },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF334155)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = "Alarmı Sıfırla", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            // Yetkisiz: Usta veya Kalfa (Kilitli görünüm & Yetkisiz uyarısı)
                            Button(
                                onClick = { viewModel.recalibrate() },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF1E293B),
                                    contentColor = TextMuted
                                ),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF334155)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(15.dp), tint = TextMuted)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = "Kalibrasyon 🔒", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = TextMuted)
                            }

                            Button(
                                onClick = { viewModel.resetAlarm() },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF1E293B),
                                    contentColor = TextMuted
                                ),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF334155)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(15.dp), tint = TextMuted)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = "Alarmı Sıfırla 🔒", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = TextMuted)
                            }
                        }
                    }

                    if (!state.canCalibrate) {
                        Text(
                            text = "🔒 Kalibrasyon ve sıfırlama yalnızca Yönetici ve Baş Usta tarafından yapılabilir.",
                            color = TextMuted,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }

            // 5. Alarm Kayıtları Başlığı
            item {
                Text(
                    text = "Geçmiş Anomali / Alarm Olayları",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextMain
                )
            }

            // 6. Alarm Kayıtları Listesi
            if (state.alarmList.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CardDark, RoundedCornerShape(12.dp))
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = "Kayıtlı anomali bulunmuyor.", color = TextMuted, fontSize = 13.sp)
                    }
                }
            } else {
                items(state.alarmList) { alarm ->
                    AlarmCard(alarm = alarm)
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showSettingsDialog) {
        SettingsDialog(
            currentUrl = state.currentServerUrl,
            username = state.loggedInUser,
            fullName = state.userFullName,
            role = state.userRole,
            roleTitle = state.userRoleTitle,
            canManageRoles = state.canManageRoles,
            phone = state.userPhone,
            onDismiss = { showSettingsDialog = false },
            onSave = { newUrl ->
                onSaveServerUrl(newUrl)
                showSettingsDialog = false
            },
            onOpenUserManagement = {
                showSettingsDialog = false
                viewModel.loadUsers()
                showUserManagementDialog = true
            },
            onLogout = {
                viewModel.logout()
                showSettingsDialog = false
            },
            onSendTestNotification = onSendTestNotification
        )
    }

    if (showUserManagementDialog && state.canManageRoles) {
        UserManagementDialog(
            users = state.usersList,
            currentLoggedInUser = state.loggedInUser,
            onDismiss = { showUserManagementDialog = false },
            onAddUser = { uname, pass, fname, phone, role ->
                viewModel.addUser(uname, pass, fname, phone, role) { /* done */ }
            },
            onChangeRole = { userId, newRole ->
                viewModel.changeUserRole(userId, newRole)
            },
            onDeleteUser = { userId, fullName ->
                viewModel.deleteUser(userId, fullName)
            }
        )
    }
}

@Composable
fun RoleBadge(role: String, title: String) {
    val (bgColor, textColor, icon) = when (role.lowercase()) {
        "yonetici" -> Triple(Color(0x33F59E0B), AccentAmber, "👑")
        "basusta" -> Triple(Color(0x3338BDF8), AccentBlue, "🎖️")
        "usta" -> Triple(Color(0x33A855F7), AccentPurple, "🔧")
        else -> Triple(Color(0x3394A3B8), TextMuted, "👷")
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .border(0.5.dp, textColor.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = "$icon $title",
            color = textColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun RolePermissionCard(
    role: String,
    roleTitle: String,
    canCalibrate: Boolean,
    canManageRoles: Boolean
) {
    val isRestricted = !canCalibrate
    val borderCol = if (isRestricted) Color(0x4DF59E0B) else Color(0x4D38BDF8)
    val bgCol = if (isRestricted) Color(0x1AF59E0B) else Color(0x1A38BDF8)
    val titleCol = if (isRestricted) AccentAmber else AccentBlue

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bgCol)
            .border(1.dp, borderCol, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = if (isRestricted) "🔒" else "🛡️", fontSize = 20.sp)
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Yetki Seviyesi: $roleTitle",
                        color = titleCol,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isRestricted) "(Yalnızca İzleme)" else "(Tam Kontrol)",
                        color = if (isRestricted) TextMuted else AccentGreen,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (isRestricted)
                        "Kalibrasyon ve alarm sıfırlama yalnızca Yönetici ve Baş Usta yetkisindedir. Anomali ve SMS uyarıları tüm personele kesintisiz iletilir."
                    else
                        "Sistem kalibrasyonu ve alarm sıfırlama yetkisine sahipsiniz. Kritik durumlarda müdahale edebilirsiniz.",
                    color = Color(0xFFCBD5E1),
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
        }
    }
}

@Composable
fun SystemStateBanner(systemState: String) {
    val (bgColor, textColor, text) = when (systemState) {
        "CALIBRATING" -> Triple(
            Color(0x2638BDF8),
            AccentBlue,
            "🔄 ÖĞRENME MODU: Ortamın referans taban profili dinleniyor..."
        )
        "ANOMALY" -> Triple(
            Color(0x33EF4444),
            AccentRed,
            "🚨 KRİTİK ANOMALİ! Öğrenilen tolerans eşiği aşıldı, röle açıldı!"
        )
        else -> Triple(
            Color(0x2622C55E),
            AccentGreen,
            "✅ İZLEME MODU: Ortam dinamik eşik sınırları içinde güvenli."
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.dp, textColor.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun AlarmCard(alarm: AlarmItem) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(CardDark, RoundedCornerShape(12.dp))
            .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = alarm.param,
                    color = AccentRed,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = alarm.createdAt.substringAfter("T", alarm.createdAt).take(8),
                    color = TextMuted,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Ölçülen: ${alarm.currentVal} (Eşik: ${alarm.safeThreshold})",
                color = TextMain,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Z-Skoru: ${alarm.zScore}  |  Röle Kesici: Aktif",
                color = TextMuted,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
fun SettingsDialog(
    currentUrl: String,
    username: String?,
    fullName: String?,
    role: String,
    roleTitle: String,
    canManageRoles: Boolean,
    phone: String?,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onOpenUserManagement: () -> Unit,
    onLogout: () -> Unit,
    onSendTestNotification: () -> Unit = {}
) {
    var urlText by remember { mutableStateOf(currentUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Sistem & Kullanıcı Ayarları", color = TextMain) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Kullanıcı ve Rol Bilgisi
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF1E293B))
                        .padding(10.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "👤 ${fullName ?: username ?: "admin"}",
                                color = AccentBlue,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            RoleBadge(role = role, title = roleTitle)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "📱 SMS No: ${phone ?: "Kayıtlı numara yok"}",
                            color = AccentGreen,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "(Anomalilerde tüm personele SMS gider)",
                            color = TextMuted,
                            fontSize = 10.sp
                        )
                    }
                }

                // Eğer Yönetici ise Rol Yönetim Paneli Butonu
                if (canManageRoles) {
                    Button(
                        onClick = onOpenUserManagement,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.SupervisorAccount, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("👑 Personel & Rol Yönetim Paneli", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Text(
                    text = "Backend Servis Adresi:",
                    fontSize = 13.sp,
                    color = TextMuted
                )
                OutlinedTextField(
                    value = urlText,
                    onValueChange = { urlText = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { urlText = "http://localhost:3000/" }) {
                        Text(text = "🔌 USB", fontSize = 11.sp)
                    }
                    TextButton(onClick = { urlText = "http://10.70.56.142:3000/" }) {
                        Text(text = "📶 Wi-Fi", fontSize = 11.sp)
                    }
                    TextButton(onClick = { urlText = "http://10.0.2.2:3000/" }) {
                        Text(text = "💻 Emülatör", fontSize = 11.sp)
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Test Bildirimi Gönder Butonu
                Button(
                    onClick = onSendTestNotification,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("🔔 Telefona Test Bildirimi Gönder", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                // Çıkış Yap Butonu
                Button(
                    onClick = onLogout,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Oturumu Kapat (Çıkış Yap)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(urlText) }) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Kapat")
            }
        },
        containerColor = CardDark
    )
}

@Composable
fun UserManagementDialog(
    users: List<UserItem>,
    currentLoggedInUser: String?,
    onDismiss: () -> Unit,
    onAddUser: (username: String, pass: String, fullName: String, phone: String, role: String) -> Unit,
    onChangeRole: (userId: Int, newRole: String) -> Unit,
    onDeleteUser: (userId: Int, fullName: String) -> Unit
) {
    var showAddForm by remember { mutableStateOf(false) }
    var newUsername by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var newFullName by remember { mutableStateOf("") }
    var newPhone by remember { mutableStateOf("+90 ") }
    var newRole by remember { mutableStateOf("usta") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f)
                .clip(RoundedCornerShape(16.dp)),
            color = CardDark,
            border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Başlık
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "👑 Personel & Rol Yönetimi",
                            color = TextMain,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Yalnızca En Üst Düzey Yönetici yetkisindedir",
                            color = AccentAmber,
                            fontSize = 11.sp
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Kapat", tint = TextMuted)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Yeni Personel Ekle Butonu / Accordion
                Button(
                    onClick = { showAddForm = !showAddForm },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (showAddForm) Color(0xFF334155) else Color(0xFF2563EB)
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = if (showAddForm) Icons.Default.Close else Icons.Default.PersonAdd,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (showAddForm) "Formu Gizle" else "➕ Yeni Personel Ekle",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Yeni Personel Ekleme Formu
                if (showAddForm) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Yeni Personel Kaydı",
                                color = AccentBlue,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )

                            OutlinedTextField(
                                value = newFullName,
                                onValueChange = { newFullName = it },
                                label = { Text("Ad Soyad", fontSize = 12.sp) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = newUsername,
                                    onValueChange = { newUsername = it },
                                    label = { Text("Kullanıcı Adı", fontSize = 12.sp) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = newPassword,
                                    onValueChange = { newPassword = it },
                                    label = { Text("Şifre", fontSize = 12.sp) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            OutlinedTextField(
                                value = newPhone,
                                onValueChange = { newPhone = it },
                                label = { Text("Telefon (+90 5xx ...)", fontSize = 12.sp) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Text(text = "Atanacak Rol:", fontSize = 12.sp, color = TextMuted)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "basusta" to "🎖️ Baş Usta",
                                    "usta" to "🔧 Usta",
                                    "kalfa" to "👷 Kalfa",
                                    "yonetici" to "👑 Yönetici"
                                ).forEach { (rKey, rLabel) ->
                                    val isSel = newRole == rKey
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isSel) Color(0xFF2563EB) else Color(0xFF334155))
                                            .clickable { newRole = rKey }
                                            .padding(vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = rLabel,
                                            fontSize = 9.5.sp,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSel) Color.White else TextMuted
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    if (newUsername.isNotBlank() && newPassword.isNotBlank() && newFullName.isNotBlank()) {
                                        onAddUser(newUsername, newPassword, newFullName, newPhone, newRole)
                                        newUsername = ""
                                        newPassword = ""
                                        newFullName = ""
                                        newPhone = "+90 "
                                        showAddForm = false
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AccentGreen),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Kaydet ve Sisteme Ekle", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Kayıtlı Personel Listesi (${users.size}):",
                    color = TextMain,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Kullanıcı Listesi
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(users) { user ->
                        UserRowCard(
                            user = user,
                            isSelf = user.username == currentLoggedInUser,
                            onChangeRole = { newRole -> onChangeRole(user.id, newRole) },
                            onDelete = { onDeleteUser(user.id, user.fullName) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF334155)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Paneli Kapat")
                }
            }
        }
    }
}

@Composable
fun UserRowCard(
    user: UserItem,
    isSelf: Boolean,
    onChangeRole: (String) -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = user.fullName,
                            color = TextMain,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (isSelf) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "(Siz)",
                                color = AccentBlue,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = "@${user.username}  |  ${user.phoneNumber.ifBlank { "Telefon yok" }}",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }

                if (!isSelf) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Sil",
                            tint = AccentRed,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Rol Değiştirme Butonları
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    "yonetici" to "👑 Yönetici",
                    "basusta" to "🎖️ Baş Usta",
                    "usta" to "🔧 Usta",
                    "kalfa" to "👷 Kalfa"
                ).forEach { (rKey, rLabel) ->
                    val isCur = user.role == rKey
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (isCur) {
                                    when (rKey) {
                                        "yonetici" -> AccentAmber
                                        "basusta" -> AccentBlue
                                        "usta" -> AccentPurple
                                        else -> Color(0xFF64748B)
                                    }
                                } else Color(0xFF0F172A)
                            )
                            .border(
                                0.5.dp,
                                if (isCur) Color.White.copy(alpha = 0.6f) else Color(0xFF334155),
                                RoundedCornerShape(6.dp)
                            )
                            .clickable(enabled = !isSelf || rKey == "yonetici") {
                                if (!isCur) onChangeRole(rKey)
                            }
                            .padding(vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = rLabel,
                            fontSize = 9.sp,
                            fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal,
                            color = if (isCur) Color.White else TextMuted
                        )
                    }
                }
            }
        }
    }
}
