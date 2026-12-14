package com.habib.kestirimcibakim.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.telephony.SmsManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.habib.kestirimcibakim.MainActivity

object NotificationHelper {

    private const val TAG = "NotificationHelper"
    const val CHANNEL_ID = "kestirimci_bakim_alarms"
    const val CHANNEL_NAME = "Kestirimci Bakım Acil Alarmlar"
    const val NOTIFICATION_ID_ANOMALY = 1001
    const val NOTIFICATION_ID_SMS = 1002
    const val NOTIFICATION_ID_TEST = 1003

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val audioAttributes = AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .build()

            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "1 Dakika Kesintisiz Anomali ve Acil Durum SMS Uyarı Bildirimleri"
                enableLights(true)
                lightColor = android.graphics.Color.RED
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 200, 500, 200, 500)
                setSound(soundUri, audioAttributes)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }

            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            notificationManager?.createNotificationChannel(channel)
            Log.d(TAG, "Notification kanalı oluşturuldu: $CHANNEL_ID")
        }
    }

    /**
     * 1 Dakika kesintisiz anomali aşıldığında telefonun üst çubuğuna düşen
     * yüksek öncelikli Heads-Up / Alarm bildirimi.
     */
    fun showAnomalyAlertNotification(
        context: Context,
        param: String,
        durationSeconds: Int,
        userPhone: String?
    ) {
        createNotificationChannel(context)

        // Bildirime tıklandığında uygulamayı ön plana getirecek Intent
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val phoneInfo = if (!userPhone.isNullOrBlank()) " ($userPhone)" else ""

        val title = "🚨 ACİL ALARM: 1 DAKİKA ANOMALİ LİMİTİ AŞILDI!"
        val message = "ESP32 cihazında '$param' anomalisi $durationSeconds saniyedir devam ediyor. Kayıtlı telefona$phoneInfo SMS gönderildi."

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setSound(soundUri)
            .setVibrate(longArrayOf(0, 600, 250, 600, 250, 600))
            .setContentIntent(pendingIntent)

        // Titreşimi ayrıca donanımdan da tetikle
        triggerVibration(context)

        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            ) {
                NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_ANOMALY, builder.build())
                Log.d(TAG, "Anomali bildirimi başarıyla gönderildi: $title")
            } else {
                Log.w(TAG, "POST_NOTIFICATIONS izni verilmediği için bildirim gösterilemedi!")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Bildirim gösterilirken hata: ${e.message}")
        }
    }

    /**
     * Kullanıcının test edebilmesi için anında bir bildirim fırlatır.
     */
    fun showTestNotification(context: Context) {
        createNotificationChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            1,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "🔔 TEST: Bildirim Sistemi Çalışıyor!"
        val message = "Kestirimci Bakım Sistemi bildirimleri ve titreşim başarıyla etkinleştirildi."

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setVibrate(longArrayOf(0, 300, 150, 300))
            .setContentIntent(pendingIntent)

        triggerVibration(context)

        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            ) {
                NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_TEST, builder.build())
            }
        } catch (e: Exception) {
            Log.e(TAG, "Test bildirimi hatası: ${e.message}")
        }
    }

    /**
     * Eğer telefonda SMS gönderme izni varsa doğrudan cihaza SMS atar.
     */
    fun sendDirectSmsIfPermitted(context: Context, phoneNumber: String?, message: String) {
        if (phoneNumber.isNullOrBlank()) return

        if (ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED) {
            try {
                val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getSystemService(SmsManager::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    SmsManager.getDefault()
                }

                smsManager.sendTextMessage(phoneNumber, null, message, null, null)
                Log.d(TAG, "Doğrudan cihaz üzerinden SMS iletildi: $phoneNumber")
            } catch (e: Exception) {
                Log.e(TAG, "Cihaz üzerinden SMS gönderme hatası: ${e.message}")
            }
        } else {
            Log.d(TAG, "SEND_SMS izni verilmediği için cihaz SMS'i atlanarak sistem bildirimi kullanıldı.")
        }
    }

    /**
     * Titreşim donanımını tetikler
     */
    fun triggerVibration(context: Context) {
        try {
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (vibrator != null && vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(
                        VibrationEffect.createWaveform(
                            longArrayOf(0, 500, 200, 500),
                            -1
                        )
                    )
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(longArrayOf(0, 500, 200, 500), -1)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Titreşim hatası: ${e.message}")
        }
    }
}
