# ESP32 Akıllı Kestirimci Bakım ve Anomali Tespit Sistemi - Wokwi Simülasyonu

Bu klasör, bitirme projeniz için tasarlanan **ESP32 DevKit V1**, sensörler ve aktüatörlerin tam donanım simülasyonunu içerir. Hiçbir fiziksel parça satın almadan veya beklemeden devreyi birebir çalıştırabilir, anomali senaryolarını test edebilir ve canlı MQTT paketlerini izleyebilirsiniz.

---

## 🚀 1 Dakikada Tarayıcıda Nasıl Çalıştırılır?

1. Web tarayıcınızda [https://wokwi.com/projects/new/esp32](https://wokwi.com/projects/new/esp32) adresine gidin.
2. Açılan projede sol taraftaki sekmeleri sırasıyla güncelleyin:
   * **`sketch.ino`** sekmesini açın ve buradaki `sketch.ino` dosyasının tüm içeriğini yapıştırın.
   * **`diagram.json`** sekmesini açın ve buradaki `diagram.json` içeriğini yapıştırın. *(Sensörler, LED'ler, buzzer ve röle devresi otomatik olarak ekrana yerleşecektir)*.
   * **`libraries.txt`** sekmesine (veya sol paneldeki `Library Manager` bölümüne) `libraries.txt` dosyasındaki kütüphane isimlerini ekleyin:
     ```
     Adafruit MPU6050
     Adafruit BusIO
     Adafruit Unified Sensor
     OneWire
     DallasTemperature
     PubSubClient
     ArduinoJson
     ```
3. Üstteki yeşil **"Start the simulation" (▶)** butonuna basın!

---

## 🎯 Canlı Test ve Anomali Senaryoları

Simülasyon başladığında aşağıdaki adımları gözlemleyebilirsiniz:

### 1. Dinamik Öğrenme / Kalibrasyon Modu (İlk ~10 Saniye)
* **Görsel:** Mavi LED yanar.
* **İşlem:** ESP32, ortamın başlangıç sıcaklığını, dip ses seviyesini ve ivme gürültüsünü 50 örneklem boyunca dinler.
* **Çıktı:** Seri ekranda (Serial Monitor) o ortama özgü referans model basılır:
  * *Ortalama ($\mu$), Standart Sapma ($\sigma$) ve Üst Eşikler ($Eşik_{üst} = \mu + 3\sigma$)*.

### 2. Canlı İzleme Modu (Normal Çalışma)
* **Görsel:** Mavi LED söner, Yeşil LED yanar.
* **İşlem:** ESP32 her 200 ms'de bir sensörleri okur ve anlık Z-Skorunu hesaplar.
* **MQTT:** Her 3 saniyede bir `bitirme/proje/telemetri` konusuna JSON formatında canlı veriler gönderilir.

### 3. Masada Yapay Anomali Oluşturma (Jüri / Test Senaryosu)
* **Akustik Anomali (Rulman Dağılması Sesi):**
  * Ekranda yer alan potansiyometreyi (Ses Sensörü) aniden sağa çevirin (örn. 85 dB'e çıkarın).
  * 3 saniye boyunca yüksek tuttuğunuzda:
    * Yeşil LED söner, **Kırmızı LED** yanar.
    * **Aktif Buzzer** sesli ikaz üretir.
    * **Röle Modülü** tık sesiyle tetiklenir (makineyi durdurma simülasyonu).
    * `bitirme/proje/alarm` konusuna anında kritik alarm JSON paketi basılır!
* **Termal Anomali (Aşırı Isınma):**
  * DS18B20 sıcaklık sensörünün üzerine tıklayın ve sıcaklık sürgüsünü 25°C'den 50°C'ye çekin. Sistem derhal termal alarm üretir.
* **Geçici Gürültü Süzgeci Testi (Kapı Çarpması):**
  * Potansiyometreyi çok kısa bir an (1 saniyeden az) sağa çekip hemen geri indirin.
  * Seri monitörde: `[GÜRÜLTÜ FİLTRESİ] Geçici anlık sapma süzüldü` mesajını göreceksiniz. Sistem gereksiz alarm üretmez!

---

## 📡 Canlı MQTT Mesajlarını Bilgisayardan / Telefondan Görme

Wokwi içindeki sanal ESP32, gerçek internete bağlıdır. Gönderdiği paketleri anlık izlemek için:

1. Tarayıcınızda ücretsiz [HiveMQ Web Client](http://www.hivemq.com/demos/websocket-client/) sayfasını açın.
2. **"Connect"** butonuna basın.
3. **"Subscriptions"** bölümünden **"Add New Topic Subscription"** butonuna tıklayın ve konu olarak:
   * `bitirme/proje/#` yazıp **"Subscribe"** deyin.
4. Wokwi simülasyonu çalışırken telemetri ve alarm paketlerinin web sayfanıza JSON olarak aktığını göreceksiniz!

### 📱 Simülatöre Uzaktan Komut Gönderme:
HiveMQ web arayüzündeki **"Publish"** bölümünden:
* Topic: `bitirme/proje/komut`
* Message: `{"action": "RECALIBRATE"}`
yazıp **"Publish"** butonuna bastığınızda, Wokwi'deki ESP32 anında komutu alır, buzzer bip sesi verir ve Mavi LED'i yakarak yeni ortam için kalibrasyonu sıfırdan başlatır!
