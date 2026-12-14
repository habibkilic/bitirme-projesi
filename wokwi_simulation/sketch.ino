/*
  ==============================================================================
  Bitirme Projesi: Kenar Bilişim Tabanlı Dinamik Ortam Profili Öğrenen ve
                   İstatistiksel Anomali Tespiti Yapan Akıllı Kestirimci Bakım Sistemi
  Geliştirici: Habib
  Simülasyon Ortamı: Wokwi ESP32
  ==============================================================================
*/

#include <WiFi.h>
#include <PubSubClient.h>
#include <Wire.h>
#include <Adafruit_MPU6050.h>
#include <Adafruit_Sensor.h>
#include <OneWire.h>
#include <DallasTemperature.h>
#include <ArduinoJson.h>
#include <math.h>

// -----------------------------------------------------------------------------
// PİN TANIMLAMALARI (Wokwi İle %100 Uyumlu)
// -----------------------------------------------------------------------------
#define PIN_ONEWIRE     4   // DS18B20 Dijital Sıcaklık (One-Wire)
#define PIN_MIC_ANALOG  34  // MAX4466 Analog Ses (Potansiyometre Simülasyonu)
#define PIN_LED_BLUE    2   // Mavi LED: Kalibrasyon / Öğrenme Modu (GPIO 2 / D2)
#define PIN_LED_GREEN   5   // Yeşil LED: Normal İzleme Modu (GPIO 5 / D5)
#define PIN_LED_RED     19  // Kırmızı LED: Anomali / Alarm Modu (GPIO 19 / D19)
#define PIN_BUZZER      18  // Aktif Buzzer Sesli Uyarıcı (GPIO 18 / D18)
#define PIN_RELAY       23  // 5V Röle Modülü (GPIO 23 / D23)

// -----------------------------------------------------------------------------
// AĞ VE MQTT AYARLARI
// -----------------------------------------------------------------------------
const char* WIFI_SSID     = "Wokwi-GUEST";       // Wokwi Sanal Wi-Fi
const char* WIFI_PASS     = "";                  // Şifresiz
const char* MQTT_BROKER   = "broker.hivemq.com"; // Halka açık ücretsiz broker
const int   MQTT_PORT     = 1883;

// MQTT Konuları (Topics)
const char* TOPIC_TELEMETRY = "bitirme/proje/telemetri";
const char* TOPIC_ALARM     = "bitirme/proje/alarm";
const char* TOPIC_COMMAND   = "bitirme/proje/komut";

WiFiClient espClient;
PubSubClient mqttClient(espClient);

// -----------------------------------------------------------------------------
// SENSÖR NESNELERİ
// -----------------------------------------------------------------------------
Adafruit_MPU6050 mpu;
OneWire oneWire(PIN_ONEWIRE);
DallasTemperature tempSensor(&oneWire);

// -----------------------------------------------------------------------------
// DURUM MAKİNESİ (STATE MACHINE)
// -----------------------------------------------------------------------------
enum SystemState {
  STATE_CALIBRATING,  // Dinamik öğrenme / referans taban çıkarma modu
  STATE_MONITORING,   // Canlı izleme ve Z-skoru anomali testi modu
  STATE_ANOMALY       // Doğrulanmış anomali ve acil durum koruma modu
};

SystemState currentState = STATE_CALIBRATING;

// -----------------------------------------------------------------------------
// MATEMATİKSEL MODEL VE İSTATİSTİKSEL VERİ YAPILARI
// -----------------------------------------------------------------------------
struct SensorReading {
  float temperature; // Santigrat derece (°C)
  float vibration;   // 3 eksenli vektörel toplam ivme (m/s²)
  float sound;       // Eşdeğer ses gücü (dB)
};

struct BaselineModel {
  float mean_temp;
  float std_temp;
  float upper_temp;
  float lower_temp;

  float mean_vib;
  float std_vib;
  float upper_vib;

  float mean_sound;
  float std_sound;
  float upper_sound;
};

BaselineModel baseline;

// Hızlı ve akıcı simülasyon için 30 örneklem (~5 saniyede biter)
const int CALIB_SAMPLES = 30;
float temp_buffer[CALIB_SAMPLES];
float vib_buffer[CALIB_SAMPLES];
float sound_buffer[CALIB_SAMPLES];
int calib_index = 0;

// Kayan pencere / Yanlış alarm filtresi (Sliding window counter)
int consecutive_anomalies = 0;
const int ANOMALY_CONFIRM_THRESHOLD = 3; // Art arda 3 kez aşılırsa gerçek anomali

// Zamanlayıcılar (Non-blocking timers)
unsigned long lastSampleTime = 0;
const unsigned long SAMPLE_INTERVAL = 150; // 150 ms hızlı döngü

unsigned long lastMqttPubTime = 0;
const unsigned long MQTT_PUB_INTERVAL = 1000; // 1 saniyede bir canlı telemetri

// -----------------------------------------------------------------------------
// SENSÖR OKUMA
// -----------------------------------------------------------------------------
SensorReading readSensors() {
  SensorReading sr;

  // 1. Sıcaklık Oku (DS18B20 Hızlı Asenkron Okuma)
  tempSensor.requestTemperatures();
  float t = tempSensor.getTempCByIndex(0);
  if (t == DEVICE_DISCONNECTED_C || t < -50 || t > 125) {
    sr.temperature = 25.0;
  } else {
    sr.temperature = t;
  }

  // 2. Titreşim Oku (MPU-6050 3 Eksen İvme)
  sensors_event_t a, g, temp;
  if (mpu.getEvent(&a, &g, &temp)) {
    sr.vibration = sqrt(a.acceleration.x * a.acceleration.x +
                        a.acceleration.y * a.acceleration.y +
                        a.acceleration.z * a.acceleration.z);
  } else {
    sr.vibration = 9.81;
  }
  // Sanal ortamda çalışan motorun mikro titreşimlerini simüle et (+/- 0.05 m/s²)
  sr.vibration += ((float)random(-5, 6)) / 100.0f;

  // 3. Ses Oku (Potansiyometre / MAX4466 Analog ADC: 0 - 4095)
  int raw_adc = analogRead(PIN_MIC_ANALOG);
  sr.sound = map(raw_adc, 0, 4095, 35, 95);

  return sr;
}

// -----------------------------------------------------------------------------
// DİNAMİK PROFİL HESAPLAMA (ORTALAMA & STANDART SAPMA)
// -----------------------------------------------------------------------------
void computeBaselineStatistics() {
  float sum_t = 0, sum_v = 0, sum_s = 0;
  for (int i = 0; i < CALIB_SAMPLES; i++) {
    sum_t += temp_buffer[i];
    sum_v += vib_buffer[i];
    sum_s += sound_buffer[i];
  }

  baseline.mean_temp  = sum_t / CALIB_SAMPLES;
  baseline.mean_vib   = sum_v / CALIB_SAMPLES;
  baseline.mean_sound = sum_s / CALIB_SAMPLES;

  float var_t = 0, var_v = 0, var_s = 0;
  for (int i = 0; i < CALIB_SAMPLES; i++) {
    var_t += pow(temp_buffer[i] - baseline.mean_temp, 2);
    var_v += pow(vib_buffer[i] - baseline.mean_vib, 2);
    var_s += pow(sound_buffer[i] - baseline.mean_sound, 2);
  }

  // Standart sapmalar (Sıfıra bölünmeyi önlemek için taban sınırları)
  baseline.std_temp  = max(sqrt(var_t / CALIB_SAMPLES), 0.20f);
  baseline.std_vib   = max(sqrt(var_v / CALIB_SAMPLES), 0.15f);
  baseline.std_sound = max(sqrt(var_s / CALIB_SAMPLES), 1.00f);

  // Dinamik Eşikler: Ortalama + 3 * Standart Sapma (%99.7 Güven Aralığı)
  baseline.upper_temp  = baseline.mean_temp  + (3.0 * baseline.std_temp);
  baseline.lower_temp  = baseline.mean_temp  - (3.0 * baseline.std_temp);
  baseline.upper_vib   = baseline.mean_vib   + (3.0 * baseline.std_vib);
  baseline.upper_sound = baseline.mean_sound + (3.0 * baseline.std_sound);

  Serial.println("\n========================================================");
  Serial.println(">>> [KALİBRASYON TAMAMLANDI] ÖĞRENİLEN DİNAMİK PROFİL <<<");
  Serial.printf("Sıcaklık: Ort=%.2f °C, Std=%.2f -> Üst Eşik=%.2f °C\n",
                baseline.mean_temp, baseline.std_temp, baseline.upper_temp);
  Serial.printf("Titreşim: Ort=%.2f m/s², Std=%.2f -> Üst Eşik=%.2f m/s²\n",
                baseline.mean_vib, baseline.std_vib, baseline.upper_vib);
  Serial.printf("Ses Gücü: Ort=%.1f dB, Std=%.1f -> Üst Eşik=%.1f dB\n",
                baseline.mean_sound, baseline.std_sound, baseline.upper_sound);
  Serial.println("========================================================\n");
}

// -----------------------------------------------------------------------------
// AKTÜATÖR VE GÖSTERGE KONTROLLERİ
// -----------------------------------------------------------------------------
void setLeds(bool blue, bool green, bool red) {
  digitalWrite(PIN_LED_BLUE,  blue  ? HIGH : LOW);
  digitalWrite(PIN_LED_GREEN, green ? HIGH : LOW);
  digitalWrite(PIN_LED_RED,   red   ? HIGH : LOW);
}

void triggerAlarmActuators(bool active) {
  if (active) {
    digitalWrite(PIN_RELAY, HIGH);  // Röleyi aç (makineyi durdurma simülasyonu)
    digitalWrite(PIN_BUZZER, HIGH); // Buzzer öt
  } else {
    digitalWrite(PIN_RELAY, LOW);
    digitalWrite(PIN_BUZZER, LOW);
  }
}

// -----------------------------------------------------------------------------
// MQTT VE WI-FI YÖNETİMİ
// -----------------------------------------------------------------------------
void connectWiFi() {
  if (WiFi.status() == WL_CONNECTED) return;
  Serial.print("Wi-Fi baglantisi kuruluyor (");
  Serial.print(WIFI_SSID);
  Serial.print(")...");
  WiFi.begin(WIFI_SSID, WIFI_PASS);
  int retry = 0;
  while (WiFi.status() != WL_CONNECTED && retry < 20) {
    delay(200);
    Serial.print(".");
    retry++;
  }
  if (WiFi.status() == WL_CONNECTED) {
    Serial.println(" BAGLANDI! IP: " + WiFi.localIP().toString());
  } else {
    Serial.println(" Baglanti henuz kurulamadi, arka planda deneniyor.");
  }
}

void mqttCallback(char* topic, byte* payload, unsigned int length) {
  String message = "";
  for (unsigned int i = 0; i < length; i++) {
    message += (char)payload[i];
  }
  Serial.printf("[MQTT ALINDI] Konu: %s | Mesaj: %s\n", topic, message.c_str());

  if (message.indexOf("RECALIBRATE") >= 0) {
    Serial.println(">>> [UZAKTAN KOMUT] Yeni ortam kalibrasyonu baslatiliyor...");
    calib_index = 0;
    consecutive_anomalies = 0;
    currentState = STATE_CALIBRATING;
    setLeds(true, false, false);
    triggerAlarmActuators(false);
  } else if (message.indexOf("RESET") >= 0) {
    Serial.println(">>> [UZAKTAN KOMUT] Alarm sifirlandi, izleme moduna donuluyor.");
    consecutive_anomalies = 0;
    currentState = STATE_MONITORING;
    setLeds(false, true, false);
    triggerAlarmActuators(false);
  }
}

void connectMQTT() {
  if (WiFi.status() != WL_CONNECTED) return;
  if (!mqttClient.connected()) {
    Serial.print("MQTT Broker'a baglaniliyor...");
    String clientId = "ESP32_Edge_" + String(random(0xffff), HEX);
    if (mqttClient.connect(clientId.c_str())) {
      Serial.println(" BAGLANDI! (" + clientId + ")");
      mqttClient.subscribe(TOPIC_COMMAND);
      Serial.printf("Komut konusuna abone olundu: %s\n", TOPIC_COMMAND);
    } else {
      Serial.printf(" Hata (%d). 3 sn sonra tekrar denenecek.\n", mqttClient.state());
    }
  }
}

void publishTelemetry(const SensorReading& sr, float z_t, float z_v, float z_s) {
  if (!mqttClient.connected()) return;

  StaticJsonDocument<256> doc;
  doc["device"]   = "ESP32_Edge_01";
  if (currentState == STATE_CALIBRATING) {
    doc["state"] = "CALIBRATING";
  } else if (currentState == STATE_ANOMALY) {
    doc["state"] = "ANOMALY";
  } else {
    doc["state"] = "MONITORING";
  }
  doc["temp"]     = serialized(String(sr.temperature, 2));
  doc["vib"]      = serialized(String(sr.vibration, 2));
  doc["sound"]    = serialized(String(sr.sound, 1));
  doc["z_temp"]   = serialized(String(z_t, 2));
  doc["z_vib"]    = serialized(String(z_v, 2));
  doc["z_sound"]  = serialized(String(z_s, 2));

  char buffer[256];
  serializeJson(doc, buffer);
  mqttClient.publish(TOPIC_TELEMETRY, buffer);
  Serial.printf("[TELEMETRI YAYINLANDI] %s\n", buffer);
}

void publishAlarm(const char* reason, float curVal, float meanVal, float threshold, float zScore) {
  if (!mqttClient.connected()) return;

  StaticJsonDocument<300> doc;
  doc["device"]     = "ESP32_Edge_01";
  doc["type"]       = "CRITICAL_ANOMALY";
  doc["param"]      = reason;
  doc["current_val"]= serialized(String(curVal, 2));
  doc["baseline_mean"] = serialized(String(meanVal, 2));
  doc["safe_threshold"]= serialized(String(threshold, 2));
  doc["z_score"]    = serialized(String(zScore, 2));
  doc["relay_cut"]  = true;

  char buffer[300];
  serializeJson(doc, buffer);
  mqttClient.publish(TOPIC_ALARM, buffer);
  Serial.printf("\n🚨🚨🚨 [ALARM YAYINLANDI] %s 🚨🚨🚨\n\n", buffer);
}

// -----------------------------------------------------------------------------
// SETUP
// -----------------------------------------------------------------------------
void setup() {
  Serial.begin(115200);
  delay(300);
  Serial.println("\n========================================================");
  Serial.println(">>> AKILLI KESTİRİMCİ BAKIM VE ANOMALİ TESPİT SİSTEMİ <<<");
  Serial.println("========================================================");

  pinMode(PIN_LED_BLUE,  OUTPUT);
  pinMode(PIN_LED_GREEN, OUTPUT);
  pinMode(PIN_LED_RED,   OUTPUT);
  pinMode(PIN_BUZZER,    OUTPUT);
  pinMode(PIN_RELAY,     OUTPUT);
  pinMode(PIN_MIC_ANALOG, INPUT);

  // Başlangıçta Mavi LED Açık (Kalibrasyon)
  setLeds(true, false, false);
  triggerAlarmActuators(false);

  // MPU6050
  Wire.begin(21, 22);
  if (mpu.begin()) {
    Serial.println("MPU-6050 Titresim Sensoru Hazir.");
    mpu.setAccelerometerRange(MPU6050_RANGE_8_G);
  } else {
    Serial.println("UYARI: MPU-6050 baslatilamadi!");
  }

  // DS18B20 Hızlı 9-Bit Çözünürlük (Gecikmesiz okuma)
  tempSensor.begin();
  tempSensor.setResolution(9);
  tempSensor.setWaitForConversion(false);
  Serial.println("DS18B20 Sicaklik Sensoru Hazir (Hizli Mod).");

  // Wi-Fi & MQTT
  connectWiFi();
  mqttClient.setServer(MQTT_BROKER, MQTT_PORT);
  mqttClient.setCallback(mqttCallback);

  Serial.println("\n>>> [ADIM 1] DİNAMİK ORTAM ÖĞRENME MODU (MAVİ LED) <<<");
  Serial.println("Ortam profili cikariliyor (~5 saniye)...");
}

// -----------------------------------------------------------------------------
// LOOP
// -----------------------------------------------------------------------------
void loop() {
  if (WiFi.status() == WL_CONNECTED) {
    if (!mqttClient.connected()) {
      static unsigned long lastMqttRetry = 0;
      if (millis() - lastMqttRetry > 5000) {
        lastMqttRetry = millis();
        connectMQTT();
      }
    } else {
      mqttClient.loop();
    }
  }

  unsigned long currentMillis = millis();

  if (currentMillis - lastSampleTime >= SAMPLE_INTERVAL) {
    lastSampleTime = currentMillis;
    SensorReading sr = readSensors();

    // 1. DURUM: KALİBRASYON (ÖĞRENME)
    if (currentState == STATE_CALIBRATING) {
      setLeds(true, false, false); // Mavi LED

      temp_buffer[calib_index]  = sr.temperature;
      vib_buffer[calib_index]   = sr.vibration;
      sound_buffer[calib_index] = sr.sound;
      calib_index++;

      if (calib_index % 5 == 0) {
        Serial.printf("[ÖĞRENİYOR] %d/%d orneklem (T: %.1f°C, Vib: %.2f, Ses: %.1fdB)\n",
                      calib_index, CALIB_SAMPLES, sr.temperature, sr.vibration, sr.sound);
      }

      if (calib_index >= CALIB_SAMPLES) {
        computeBaselineStatistics();
        currentState = STATE_MONITORING;
        consecutive_anomalies = 0;
        setLeds(false, true, false); // YEŞİL LED AÇIK!
        Serial.println(">>> [ADIM 2] İZLEME MODUNA GEÇİLDİ (YEŞİL LED YANDI) <<<");
      }

      // Kalibrasyon sırasında da canlı telemetri yayınla (Z-skorları 0)
      if (currentMillis - lastMqttPubTime >= MQTT_PUB_INTERVAL) {
        lastMqttPubTime = currentMillis;
        publishTelemetry(sr, 0.0f, 0.0f, 0.0f);
      }
    }

    // 2. DURUM: CANLI İZLEME & Z-SKORU TESTİ
    else if (currentState == STATE_MONITORING) {
      setLeds(false, true, false); // Yeşil LED Açık

      float z_temp  = fabs(sr.temperature - baseline.mean_temp) / baseline.std_temp;
      float z_vib   = fabs(sr.vibration - baseline.mean_vib)     / baseline.std_vib;
      float z_sound = fabs(sr.sound - baseline.mean_sound)       / baseline.std_sound;

      bool temp_anomaly  = (z_temp > 3.0 && sr.temperature > baseline.upper_temp);
      bool vib_anomaly   = (z_vib > 3.0 && sr.vibration > baseline.upper_vib);
      bool sound_anomaly = (z_sound > 3.0 && sr.sound > baseline.upper_sound);

      if (temp_anomaly || vib_anomaly || sound_anomaly) {
        consecutive_anomalies++;
        Serial.printf("⚠️ [ANOMALİ ADAYI] Sayaç: %d/%d (Z_T: %.1f, Z_V: %.1f, Z_S: %.1f)\n",
                      consecutive_anomalies, ANOMALY_CONFIRM_THRESHOLD, z_temp, z_vib, z_sound);

        if (consecutive_anomalies >= ANOMALY_CONFIRM_THRESHOLD) {
          currentState = STATE_ANOMALY;
          setLeds(false, false, true); // KIRMIZI LED AÇIK!
          triggerAlarmActuators(true);

          const char* reason = "BİLİNMEYEN";
          float curVal = 0, meanVal = 0, upperLimit = 0, zScore = 0;

          if (vib_anomaly) {
            reason = "MEKANIK_TITRESIM_DIZILIMI";
            curVal = sr.vibration; meanVal = baseline.mean_vib; upperLimit = baseline.upper_vib; zScore = z_vib;
          } else if (sound_anomaly) {
            reason = "AKUSTIK_RULMAN_SESI";
            curVal = sr.sound; meanVal = baseline.mean_sound; upperLimit = baseline.upper_sound; zScore = z_sound;
          } else if (temp_anomaly) {
            reason = "TERMAL_ASIRI_ISINMA";
            curVal = sr.temperature; meanVal = baseline.mean_temp; upperLimit = baseline.upper_temp; zScore = z_temp;
          }

          publishAlarm(reason, curVal, meanVal, upperLimit, zScore);
        }
      } else {
        if (consecutive_anomalies > 0) {
          Serial.println("🛡️ [GÜRÜLTÜ FİLTRESİ] Anlık tekil sapma süzüldü (Kapı çarpması vb.)");
        }
        consecutive_anomalies = 0;
      }

      // Periyodik Canlı Telemetri
      if (currentMillis - lastMqttPubTime >= MQTT_PUB_INTERVAL) {
        lastMqttPubTime = currentMillis;
        publishTelemetry(sr, z_temp, z_vib, z_sound);
      }
    }

    // 3. DURUM: ALARM (KRİTİK ANOMALİ / KIRMIZI LED)
    else if (currentState == STATE_ANOMALY) {
      setLeds(false, false, true); // Kırmızı LED
      triggerAlarmActuators(true);

      float z_temp  = fabs(sr.temperature - baseline.mean_temp) / baseline.std_temp;
      float z_vib   = fabs(sr.vibration - baseline.mean_vib)     / baseline.std_vib;
      float z_sound = fabs(sr.sound - baseline.mean_sound)       / baseline.std_sound;

      // Alarm modundayken de telemetri yayınlamaya devam et!
      if (currentMillis - lastMqttPubTime >= MQTT_PUB_INTERVAL) {
        lastMqttPubTime = currentMillis;
        publishTelemetry(sr, z_temp, z_vib, z_sound);
      }

      if (z_temp <= 2.5 && z_vib <= 2.5 && z_sound <= 2.5) {
        consecutive_anomalies = 0;
        currentState = STATE_MONITORING;
        setLeds(false, true, false); // Yeşil LED'e dön
        triggerAlarmActuators(false);
        Serial.println("✅ [ALARM SONLANDI] Parametreler güvenli bölgeye döndü.");
      }
    }
  }
}
