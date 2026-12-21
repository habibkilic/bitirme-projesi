package com.habib.kestirimcibakim.data.model

import com.google.gson.annotations.SerializedName

data class BaselineProfile(
    @SerializedName("mean_temp") val meanTemp: Float? = null,
    @SerializedName("lower_temp") val lowerTemp: Float? = null,
    @SerializedName("upper_temp") val upperTemp: Float? = null,
    @SerializedName("mean_vib") val meanVib: Float? = null,
    @SerializedName("lower_vib") val lowerVib: Float? = null,
    @SerializedName("upper_vib") val upperVib: Float? = null,
    @SerializedName("mean_sound") val meanSound: Float? = null,
    @SerializedName("lower_sound") val lowerSound: Float? = null,
    @SerializedName("upper_sound") val upperSound: Float? = null,
    @SerializedName("source") val source: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null
)

data class StatusResponse(
    @SerializedName("status") val status: String,
    @SerializedName("mqtt_connected") val mqttConnected: Boolean,
    @SerializedName("device_streaming") val deviceStreaming: Boolean = false,
    @SerializedName("last_seen_seconds_ago") val lastSeenSecondsAgo: Int? = null,
    @SerializedName("anomaly_active") val anomalyActive: Boolean = false,
    @SerializedName("anomaly_duration_seconds") val anomalyDurationSeconds: Int = 0,
    @SerializedName("anomaly_sms_sent") val anomalySmsSent: Boolean = false,
    @SerializedName("anomaly_param") val anomalyParam: String? = null,
    @SerializedName("latest_data") val latestData: TelemetryData?,
    @SerializedName("baseline") val baseline: BaselineProfile? = null,
    @SerializedName("server_time") val serverTime: String?
)

data class LoginRequest(
    val username: String,
    val password: String,
    val phone: String? = null
)

data class LoginResponse(
    val success: Boolean,
    val message: String,
    val user: UserInfo?
)

data class UserInfo(
    val id: Int? = null,
    val username: String,
    val role: String?,
    @SerializedName("role_title") val roleTitle: String? = null,
    @SerializedName("full_name") val fullName: String? = null,
    val phone: String? = null,
    @SerializedName("can_calibrate") val canCalibrate: Boolean = false,
    @SerializedName("can_manage_roles") val canManageRoles: Boolean = false
)

data class UserItem(
    val id: Int,
    val username: String,
    @SerializedName("full_name") val fullName: String,
    @SerializedName("phone_number") val phoneNumber: String,
    val role: String,
    @SerializedName("role_title") val roleTitle: String,
    @SerializedName("can_calibrate") val canCalibrate: Boolean = false,
    @SerializedName("can_manage_roles") val canManageRoles: Boolean = false
)

data class CreateUserRequest(
    val username: String,
    val password: String,
    @SerializedName("full_name") val fullName: String,
    @SerializedName("phone_number") val phoneNumber: String,
    val role: String
)

data class UpdateRoleRequest(
    val role: String
)

data class ContactItem(
    val id: Int,
    val name: String,
    @SerializedName("phone_number") val phoneNumber: String,
    @SerializedName("created_at") val createdAt: String
)

data class SmsLogItem(
    val id: Int,
    @SerializedName("phone_number") val phoneNumber: String,
    val message: String,
    val status: String,
    @SerializedName("created_at") val createdAt: String
)

data class TelemetryData(
    @SerializedName("id") val id: Int? = null,
    @SerializedName("device") val device: String? = null,
    @SerializedName("state") val state: String? = null,
    @SerializedName("temp") val tempRaw: Float? = null,
    @SerializedName("temperature") val tempDb: Float? = null,
    @SerializedName("vib") val vibRaw: Float? = null,
    @SerializedName("vibration") val vibDb: Float? = null,
    @SerializedName("sound") val sound: Float? = null,
    @SerializedName("z_temp") val zTemp: Float? = null,
    @SerializedName("z_vib") val zVib: Float? = null,
    @SerializedName("z_sound") val zSound: Float? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null
) {
    val effectiveTemp: Float get() = tempRaw ?: tempDb ?: 0f
    val effectiveVib: Float get() = vibRaw ?: vibDb ?: 0f
    val effectiveSound: Float get() = sound ?: 0f
}

data class AlarmItem(
    @SerializedName("id") val id: Int,
    @SerializedName("device") val device: String,
    @SerializedName("type") val type: String,
    @SerializedName("param") val param: String,
    @SerializedName("current_val") val currentVal: Float,
    @SerializedName("baseline_mean") val baselineMean: Float,
    @SerializedName("safe_threshold") val safeThreshold: Float,
    @SerializedName("z_score") val zScore: Float,
    @SerializedName("relay_cut") val relayCut: Int,
    @SerializedName("created_at") val createdAt: String
)

data class CommandResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("message") val message: String,
    @SerializedName("command") val command: String?
)
