package com.habib.kestirimcibakim.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.habib.kestirimcibakim.data.api.ApiClient
import com.habib.kestirimcibakim.data.model.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class MainUiState(
    val latestTelemetry: TelemetryData? = null,
    val baseline: BaselineProfile? = null,
    val historyList: List<TelemetryData> = emptyList(),
    val alarmList: List<AlarmItem> = emptyList(),
    val systemState: String = "BEKLENİYOR",
    val isMqttConnected: Boolean = false,
    val isServerConnected: Boolean = false,
    val isDeviceStreaming: Boolean = false,
    val lastSeenSecondsAgo: Int? = null,
    val anomalyActive: Boolean = false,
    val anomalyDurationSeconds: Int = 0,
    val anomalySmsSent: Boolean = false,
    val anomalyParam: String? = null,
    val isLoggedIn: Boolean = false,
    val loggedInUser: String? = null,
    val userFullName: String? = null,
    val userRole: String = "kalfa",
    val userRoleTitle: String = "Kalfa",
    val canCalibrate: Boolean = false,
    val canManageRoles: Boolean = false,
    val userPhone: String? = null,
    val usersList: List<UserItem> = emptyList(),
    val contactsList: List<ContactItem> = emptyList(),
    val currentServerUrl: String = "http://10.70.56.142:3000/",
    val toastMessage: String? = null
)

class MainViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        startPolling()
    }

    private fun startPolling() {
        viewModelScope.launch {
            while (isActive) {
                fetchData()
                delay(500) // 500 ms'de bir akıcı canlı grafik güncellemesi
            }
        }
    }

    private suspend fun fetchData() {
        val api = ApiClient.getService(_uiState.value.currentServerUrl)
        try {
            val statusRes = api.getStatus()
            val historyRes = api.getTelemetryHistory(limit = 40)
            val alarmsRes = api.getAlarms(limit = 10)

            _uiState.update { current ->
                current.copy(
                    isServerConnected = true,
                    isMqttConnected = statusRes.mqttConnected,
                    isDeviceStreaming = statusRes.deviceStreaming,
                    lastSeenSecondsAgo = statusRes.lastSeenSecondsAgo,
                    anomalyActive = statusRes.anomalyActive,
                    anomalyDurationSeconds = statusRes.anomalyDurationSeconds,
                    anomalySmsSent = statusRes.anomalySmsSent,
                    anomalyParam = statusRes.anomalyParam,
                    latestTelemetry = statusRes.latestData ?: current.latestTelemetry,
                    baseline = statusRes.baseline ?: current.baseline,
                    systemState = statusRes.latestData?.state ?: current.systemState,
                    historyList = if (historyRes.isNotEmpty()) historyRes else current.historyList,
                    alarmList = alarmsRes
                )
            }
        } catch (e: Exception) {
            _uiState.update { current ->
                current.copy(
                    isServerConnected = false,
                    isMqttConnected = false,
                    isDeviceStreaming = false
                )
            }
        }
    }

    fun login(username: String, pass: String, phone: String, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            try {
                val api = ApiClient.getService(_uiState.value.currentServerUrl)
                val res = api.login(
                    LoginRequest(
                        username = username,
                        password = pass,
                        phone = phone.ifBlank { null }
                    )
                )
                if (res.success) {
                    val role = res.user?.role ?: "kalfa"
                    val canCalib = res.user?.canCalibrate ?: (role == "yonetici" || role == "basusta")
                    val canManage = res.user?.canManageRoles ?: (role == "yonetici")
                    val roleTitle = res.user?.roleTitle ?: formatRoleTitle(role)

                    _uiState.update {
                        it.copy(
                            isLoggedIn = true,
                            loggedInUser = res.user?.username ?: username,
                            userFullName = res.user?.fullName ?: username,
                            userRole = role,
                            userRoleTitle = roleTitle,
                            canCalibrate = canCalib,
                            canManageRoles = canManage,
                            userPhone = res.user?.phone ?: phone
                        )
                    }
                    showToast("Giriş başarılı. Hoş geldiniz, ${res.user?.fullName ?: username} ($roleTitle)!")
                    loadContacts()
                    if (canManage) {
                        loadUsers()
                    }
                    onComplete(true)
                } else {
                    showToast(res.message)
                    onComplete(false)
                }
            } catch (e: Exception) {
                // Çevrimdışı / doğrudan giriş desteği
                val offlineRole = when (username.lowercase()) {
                    "admin" -> "yonetici"
                    "ahmet_usta" -> "basusta"
                    "mehmet_usta" -> "usta"
                    else -> "kalfa"
                }
                val canCalib = (offlineRole == "yonetici" || offlineRole == "basusta")
                val canManage = (offlineRole == "yonetici")
                val roleTitle = formatRoleTitle(offlineRole)

                _uiState.update {
                    it.copy(
                        isLoggedIn = true,
                        loggedInUser = username,
                        userFullName = username,
                        userRole = offlineRole,
                        userRoleTitle = roleTitle,
                        canCalibrate = canCalib,
                        canManageRoles = canManage,
                        userPhone = phone
                    )
                }
                showToast("Giriş yapıldı: $username ($roleTitle)")
                onComplete(true)
            }
        }
    }

    private fun formatRoleTitle(role: String): String {
        return when (role) {
            "yonetici" -> "En Üst Düzey Yönetici"
            "basusta" -> "Baş Usta"
            "usta" -> "Usta"
            "kalfa" -> "Kalfa"
            else -> role
        }
    }

    fun logout() {
        _uiState.update {
            it.copy(
                isLoggedIn = false,
                loggedInUser = null,
                userFullName = null,
                userRole = "kalfa",
                userRoleTitle = "Kalfa",
                canCalibrate = false,
                canManageRoles = false,
                usersList = emptyList()
            )
        }
        showToast("Oturum kapatıldı.")
    }

    fun loadContacts() {
        viewModelScope.launch {
            try {
                val api = ApiClient.getService(_uiState.value.currentServerUrl)
                val list = api.getContacts()
                _uiState.update { it.copy(contactsList = list) }
            } catch (e: Exception) {
                // ignore
            }
        }
    }

    fun loadUsers() {
        viewModelScope.launch {
            try {
                val api = ApiClient.getService(_uiState.value.currentServerUrl)
                val list = api.getUsers()
                _uiState.update { it.copy(usersList = list) }
            } catch (e: Exception) {
                // ignore
            }
        }
    }

    fun addUser(username: String, pass: String, fullName: String, phone: String, role: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            try {
                val api = ApiClient.getService(_uiState.value.currentServerUrl)
                val res = api.createUser(
                    role = _uiState.value.userRole,
                    req = CreateUserRequest(username, pass, fullName, phone, role)
                )
                if (res.success) {
                    showToast(res.message)
                    loadUsers()
                    loadContacts()
                    onDone(true)
                } else {
                    showToast("Hata: " + res.message)
                    onDone(false)
                }
            } catch (e: Exception) {
                showToast("Hata: " + e.localizedMessage)
                onDone(false)
            }
        }
    }

    fun changeUserRole(userId: Int, newRole: String) {
        viewModelScope.launch {
            try {
                val api = ApiClient.getService(_uiState.value.currentServerUrl)
                val res = api.updateUserRole(
                    role = _uiState.value.userRole,
                    id = userId,
                    req = UpdateRoleRequest(newRole)
                )
                if (res.success) {
                    showToast(res.message)
                    loadUsers()
                } else {
                    showToast("Hata: " + res.message)
                }
            } catch (e: Exception) {
                showToast("Hata: " + e.localizedMessage)
            }
        }
    }

    fun deleteUser(userId: Int, fullName: String) {
        viewModelScope.launch {
            try {
                val api = ApiClient.getService(_uiState.value.currentServerUrl)
                val res = api.deleteUser(
                    role = _uiState.value.userRole,
                    id = userId
                )
                if (res.success) {
                    showToast(res.message)
                    loadUsers()
                    loadContacts()
                } else {
                    showToast("Hata: " + res.message)
                }
            } catch (e: Exception) {
                showToast("Hata: " + e.localizedMessage)
            }
        }
    }

    fun recalibrate() {
        if (!_uiState.value.canCalibrate) {
            showToast("⛔ Yetkisiz İşlem: Kalibrasyonu sadece En Üst Düzey Yönetici ve Baş Usta yapabilir!")
            return
        }

        viewModelScope.launch {
            try {
                val api = ApiClient.getService(_uiState.value.currentServerUrl)
                val res = api.recalibrate(role = _uiState.value.userRole)
                if (res.success) {
                    showToast("Kalibrasyon komutu ESP32'ye iletildi!")
                } else {
                    showToast(res.message)
                }
            } catch (e: Exception) {
                showToast("Sunucuya erişilemedi: " + e.localizedMessage)
            }
        }
    }

    fun resetAlarm() {
        if (!_uiState.value.canCalibrate) {
            showToast("⛔ Yetkisiz İşlem: Alarmı sadece En Üst Düzey Yönetici ve Baş Usta sıfırlayabilir!")
            return
        }

        viewModelScope.launch {
            try {
                val api = ApiClient.getService(_uiState.value.currentServerUrl)
                val res = api.resetAlarm(role = _uiState.value.userRole)
                if (res.success) {
                    showToast("Alarm sıfırlama komutu gönderildi!")
                } else {
                    showToast(res.message)
                }
            } catch (e: Exception) {
                showToast("Sunucuya erişilemedi: " + e.localizedMessage)
            }
        }
    }

    fun normalizeServerUrl(raw: String): String {
        var u = raw.trim()
        if (u.isEmpty()) return "http://10.70.56.142:3000/"
        if (!u.startsWith("http://") && !u.startsWith("https://")) {
            u = "http://$u"
        }
        val withoutProto = u.substringAfter("://").trimEnd('/')
        if (!withoutProto.contains(":")) {
            u = u.trimEnd('/') + ":3000/"
        } else if (!u.endsWith("/")) {
            u = "$u/"
        }
        return u
    }

    fun initSavedServerUrl(savedUrl: String?) {
        if (!savedUrl.isNullOrBlank()) {
            val clean = normalizeServerUrl(savedUrl)
            _uiState.update { it.copy(currentServerUrl = clean) }
            ApiClient.getService(clean)
        }
    }

    fun updateServerUrl(url: String, silent: Boolean = false): String {
        val clean = normalizeServerUrl(url)
        _uiState.update { it.copy(currentServerUrl = clean) }
        ApiClient.getService(clean)
        if (!silent) {
            showToast("Sunucu adresi güncellendi: $clean")
        }
        return clean
    }

    fun showToast(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }
}
