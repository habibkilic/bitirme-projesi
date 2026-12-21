package com.habib.kestirimcibakim

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.habib.kestirimcibakim.ui.screens.LoginScreen
import com.habib.kestirimcibakim.ui.screens.MainScreen
import com.habib.kestirimcibakim.ui.theme.KestirimciBakimTheme
import com.habib.kestirimcibakim.ui.viewmodel.MainViewModel
import com.habib.kestirimcibakim.util.NotificationHelper

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Bildirim kanalını uygulama açılır açılmaz hazırla
        NotificationHelper.createNotificationChannel(this)

        setContent {
            KestirimciBakimTheme {
                val viewModel: MainViewModel = viewModel()
                val state by viewModel.uiState.collectAsState()
                val prefs = remember { getSharedPreferences("kestirimci_prefs", MODE_PRIVATE) }

                LaunchedEffect(Unit) {
                    viewModel.initSavedServerUrl(prefs.getString("server_url", null))
                }

                val saveServerUrl: (String) -> Unit = { rawUrl ->
                    val clean = viewModel.updateServerUrl(rawUrl)
                    prefs.edit().putString("server_url", clean).apply()
                }

                // Android 13+ (API 33+) Bildirim ve SMS İzin İsteme Launcher'ı
                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { _ -> }

                LaunchedEffect(Unit) {
                    val permissionsToRequest = mutableListOf<String>()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                            permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                    if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
                        permissionsToRequest.add(Manifest.permission.SEND_SMS)
                    }

                    if (permissionsToRequest.isNotEmpty()) {
                        permissionLauncher.launch(permissionsToRequest.toTypedArray())
                    }
                }

                // 1 Dakika Kesintisiz Anomali & SMS Bildirim Takibi
                var hasNotifiedForCurrentAnomaly by remember { mutableStateOf(false) }

                LaunchedEffect(state.anomalyActive, state.anomalySmsSent, state.anomalyDurationSeconds) {
                    if (state.anomalyActive) {
                        if ((state.anomalySmsSent || state.anomalyDurationSeconds >= 60) && !hasNotifiedForCurrentAnomaly) {
                            hasNotifiedForCurrentAnomaly = true

                            // 1. Telefona sesli ve titreşimli üst bildirim fırlat
                            NotificationHelper.showAnomalyAlertNotification(
                                context = this@MainActivity,
                                param = state.anomalyParam ?: "KRİTİK ANOMALİ",
                                durationSeconds = state.anomalyDurationSeconds.coerceAtLeast(60),
                                userPhone = state.userPhone
                            )

                            // 2. İzin varsa doğrudan SMS gönder
                            val smsText = "🚨 [ACİL UYARI] ESP32 cihazında '${state.anomalyParam ?: "KRİTİK"}' anomalisi 1 dakikadır devam ediyor! Koruma rölesi devrede."
                            NotificationHelper.sendDirectSmsIfPermitted(
                                context = this@MainActivity,
                                phoneNumber = state.userPhone,
                                message = smsText
                            )
                        }
                    } else {
                        // Anomali sona erdiğinde sıfırla, böylece bir sonraki anomalide tekrar bildirim düşsün
                        hasNotifiedForCurrentAnomaly = false
                    }
                }

                if (state.isLoggedIn) {
                    MainScreen(
                        viewModel = viewModel,
                        onSaveServerUrl = saveServerUrl,
                        onSendTestNotification = {
                            NotificationHelper.showTestNotification(this@MainActivity)
                        }
                    )
                } else {
                    LoginScreen(
                        viewModel = viewModel,
                        onSaveServerUrl = saveServerUrl,
                        onLoginSuccess = {
                            // state.isLoggedIn otomatik olarak güncellenir
                        }
                    )
                }
            }
        }
    }
}
