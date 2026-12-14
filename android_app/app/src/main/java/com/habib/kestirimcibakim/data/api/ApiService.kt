package com.habib.kestirimcibakim.data.api

import com.habib.kestirimcibakim.data.model.AlarmItem
import com.habib.kestirimcibakim.data.model.CommandResponse
import com.habib.kestirimcibakim.data.model.StatusResponse
import com.habib.kestirimcibakim.data.model.TelemetryData
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface ApiService {
    @GET("api/status")
    suspend fun getStatus(): StatusResponse

    @GET("api/telemetry/latest")
    suspend fun getLatestTelemetry(): TelemetryData

    @GET("api/telemetry/history")
    suspend fun getTelemetryHistory(@Query("limit") limit: Int = 30): List<TelemetryData>

    @GET("api/alarms")
    suspend fun getAlarms(@Query("limit") limit: Int = 20): List<AlarmItem>

    @POST("api/command/recalibrate")
    suspend fun recalibrate(@retrofit2.http.Header("x-user-role") role: String? = null): CommandResponse

    @POST("api/command/reset")
    suspend fun resetAlarm(@retrofit2.http.Header("x-user-role") role: String? = null): CommandResponse

    @POST("api/auth/login")
    suspend fun login(@retrofit2.http.Body req: com.habib.kestirimcibakim.data.model.LoginRequest): com.habib.kestirimcibakim.data.model.LoginResponse

    @GET("api/users")
    suspend fun getUsers(): List<com.habib.kestirimcibakim.data.model.UserItem>

    @POST("api/users")
    suspend fun createUser(
        @retrofit2.http.Header("x-user-role") role: String,
        @retrofit2.http.Body req: com.habib.kestirimcibakim.data.model.CreateUserRequest
    ): CommandResponse

    @retrofit2.http.PUT("api/users/{id}/role")
    suspend fun updateUserRole(
        @retrofit2.http.Header("x-user-role") role: String,
        @retrofit2.http.Path("id") id: Int,
        @retrofit2.http.Body req: com.habib.kestirimcibakim.data.model.UpdateRoleRequest
    ): CommandResponse

    @retrofit2.http.DELETE("api/users/{id}")
    suspend fun deleteUser(
        @retrofit2.http.Header("x-user-role") role: String,
        @retrofit2.http.Path("id") id: Int
    ): CommandResponse

    @GET("api/contacts")
    suspend fun getContacts(): List<com.habib.kestirimcibakim.data.model.ContactItem>

    @GET("api/sms/logs")
    suspend fun getSmsLogs(@Query("limit") limit: Int = 10): List<com.habib.kestirimcibakim.data.model.SmsLogItem>
}

object ApiClient {
    // USB kablosu ile "adb reverse tcp:3000 tcp:3000" yapıldığında telefon localhost:3000 üzerinden doğrudan PC'ye bağlanır
    private var currentBaseUrl = "http://localhost:3000/"
    private var service: ApiService? = null

    fun getService(baseUrl: String? = null): ApiService {
        val targetUrl = if (!baseUrl.isNullOrBlank()) {
            if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        } else {
            currentBaseUrl
        }

        if (service == null || targetUrl != currentBaseUrl) {
            currentBaseUrl = targetUrl

            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BODY
            }

            val client = OkHttpClient.Builder()
                .addInterceptor(logging)
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(5, TimeUnit.SECONDS)
                .build()

            val retrofit = Retrofit.Builder()
                .baseUrl(currentBaseUrl)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()

            service = retrofit.create(ApiService::class.java)
        }
        return service!!
    }

    fun getCurrentUrl(): String = currentBaseUrl
}
