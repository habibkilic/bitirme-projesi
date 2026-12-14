# Kestirimci Bakım & Durum İzleme - Android Mobil Uygulaması

Bu mobil uygulama; **ESP32 Edge Computing** donanımından gelen telemetri verilerini, dinamik $Z$-skorlarını ve kritik alarmları anlık olarak görselleştiren, aynı zamanda teknisyenin sahada cihazı uzaktan yeniden kalibre etmesini sağlayan modern bir **Android (Kotlin & Jetpack Compose)** uygulamasıdır.

---

## 🛠️ Kullanılan Teknolojiler ve Mimari

* **Dil:** Kotlin
* **Arayüz (UI):** Jetpack Compose (Material 3)
* **Mimari:** MVVM (Model - View - ViewModel) + StateFlow
* **Ağ & API:** Retrofit 2 + Gson + OkHttp
* **Görselleştirme:** Jetpack Compose Canvas (Donanım hızlandırmalı gerçek zamanlı çizgi grafik)

---

## 🚀 Android Studio'da Nasıl Çalıştırılır?

1. **Android Studio** programını açın.
2. **File -> Open...** seçeneğine tıklayın.
3. Bu klasörü seçin:  
   👉 `C:\Users\habib\OneDrive\Masaüstü\bitirme\android_app`
4. Android Studio projeyi açtığında Gradle bağımlılıklarını otomatik olarak senkronize edecektir (Sync Now).
5. Üst menüdeki yeşil **"Run" (▶)** butonuna basarak uygulamayı bir Android Emülatöründe veya USB ile bağlı telefonunuzda başlatın!

---

## 📱 Sunucuya (Node.js Backend) Bağlantı Ayarı

Uygulamanın sağ üst köşesinde yer alan **Ayarlar (⚙️)** butonuna basarak sunucu adresini seçebilirsiniz:

* **Android Emülatör Kullanıyorsanız:**  
  Varsayılan olarak `http://10.0.2.2:3000/` adresine bağlanır *(Android emülatörün bilgisayarınızdaki localhost'a erişim adresidir)*.
* **Gerçek Telefon (Fiziksel Cihaz) Kullanıyorsanız:**  
  Telefonunuz ve bilgisayarınız aynı Wi-Fi ağına bağlıyken ayarlar kutucuğuna bilgisayarınızın yerel IP adresini yazın:  
  👉 `http://10.70.56.198:3000/`

---

## 🎯 Uygulama Ekranı Özellikleri

1. **Sistem Durum Rozeti (Canlı Renk Değişimi):**
   * 🔵 **ÖĞRENME MODU:** Cihaz ilk 30 örneklemi toplarken mavi şerit yanar.
   * 🟢 **İZLEME MODU:** Ortam profili öğrenildiğinde yeşil şerit yanar.
   * 🔴 **KRİTİK ANOMALİ:** Eşik aşıldığında ve röle açıldığında kırmızı ikaz şeridi yanıp söner.

2. **Canlı Telemetri Kartları:**
   * **DS18B20 Sıcaklık (°C)** ve anlık $Z$-Skoru ($Z < 2$ Normal, $Z > 3$ Kritik).
   * **MPU-6050 Vektörel İvme ($m/s^2$)** ve anlık $Z$-Skoru.
   * **MAX4466 Akustik Ses (dB)** ve anlık $Z$-Skoru.

3. **Canlı Çizgi Grafiği:**
   * Zaman serisi olarak son ölçümlerin sıcaklık (mavi), titreşim (mor) ve ses (sarı) eğrilerini çizer.

4. **Uzaktan Aksiyon Butonları:**
   * **🔄 Kalibrasyon:** ESP32'ye uzaktan `RECALIBRATE` komutu yollar ve yeni ortam öğrenmesini başlatır.
   * **🛡️ Alarmı Sıfırla:** Arıza giderildikten sonra alarmı susturur.

5. **Geçmiş Alarm Listesi:**
   * Geçmişte hangi saatte, hangi parametrenin hangi eşiği aşarak arıza ürettiğini kartlar halinde listeler.
